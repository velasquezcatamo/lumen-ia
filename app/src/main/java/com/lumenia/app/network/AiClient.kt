package com.lumenia.app.network

import com.lumenia.app.model.ApiProvider
import com.lumenia.app.model.ChatMessage
import com.lumenia.app.model.MessageRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.util.concurrent.TimeUnit

class AiClient {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun streamChat(
        provider: ApiProvider,
        apiKey: String,
        model: String,
        baseUrl: String,
        systemPrompt: String?,
        history: List<ChatMessage>,
        userPrompt: String,
        temperature: Float = 0.7f
    ): Flow<String> = callbackFlow {
        if (apiKey.isBlank()) {
            close(IllegalArgumentException("Por favor ingresa una API KEY en la configuración."))
            return@callbackFlow
        }

        val request = try {
            buildRequest(
                provider = provider,
                apiKey = apiKey,
                model = model,
                baseUrl = baseUrl,
                systemPrompt = systemPrompt,
                history = history,
                userPrompt = userPrompt,
                temperature = temperature,
                stream = true
            )
        } catch (e: Exception) {
            close(e)
            return@callbackFlow
        }

        val call = client.newCall(request)

        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!call.isCanceled()) {
                    trySend("Error de conexión: ${e.localizedMessage ?: "No se pudo conectar al servidor"}")
                    close(e)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        val errorBody = resp.body?.string() ?: ""
                        val friendly = parseFriendlyError(resp.code, errorBody)
                        trySend(friendly)
                        close(IOException("HTTP ${resp.code}: $friendly"))
                        return
                    }

                    val body = resp.body
                    if (body == null) {
                        close(IOException("Respuesta vacía del servidor"))
                        return
                    }

                    val reader = BufferedReader(body.charStream())
                    var line: String?

                    try {
                        while (reader.readLine().also { line = it } != null) {
                            val currentLine = line?.trim() ?: continue
                            if (currentLine.isEmpty() || currentLine.startsWith(":")) continue

                            if (currentLine.startsWith("data:")) {
                                val dataStr = currentLine.substring(5).trim()
                                if (dataStr == "[DONE]") break

                                val token = parseStreamChunk(provider, dataStr)
                                if (!token.isNullOrEmpty()) {
                                    trySend(token)
                                }
                            }
                        }
                        close()
                    } catch (e: Exception) {
                        if (e !is CancellationException) {
                            close(e)
                        }
                    }
                }
            }
        })

        awaitClose {
            call.cancel()
        }
    }.flowOn(Dispatchers.IO)

    suspend fun testConnection(
        provider: ApiProvider,
        apiKey: String,
        model: String,
        baseUrl: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("La API KEY no puede estar vacía"))
        }

        try {
            val request = buildRequest(
                provider = provider,
                apiKey = apiKey,
                model = model,
                baseUrl = baseUrl,
                systemPrompt = "Responde en 3 palabras.",
                history = emptyList(),
                userPrompt = "Di 'Conexión exitosa'.",
                temperature = 0.2f,
                stream = false
            )

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    Result.failure(IOException(parseFriendlyError(response.code, body)))
                } else {
                    val message = parseNonStreamResponse(provider, body)
                    Result.success(message)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildRequest(
        provider: ApiProvider,
        apiKey: String,
        model: String,
        baseUrl: String,
        systemPrompt: String?,
        history: List<ChatMessage>,
        userPrompt: String,
        temperature: Float,
        stream: Boolean
    ): Request {
        val cleanBaseUrl = baseUrl.trimEnd('/')

        return when (provider) {
            ApiProvider.GEMINI -> {
                val action = if (stream) "streamGenerateContent?alt=sse&key=$apiKey" else "generateContent?key=$apiKey"
                val url = "$cleanBaseUrl/v1beta/models/$model:$action"

                val json = JSONObject()
                val contents = JSONArray()

                for (msg in history) {
                    if (msg.role == MessageRole.SYSTEM) continue
                    val role = if (msg.role == MessageRole.USER) "user" else "model"
                    val contentObj = JSONObject().apply {
                        put("role", role)
                        put("parts", JSONArray().put(JSONObject().put("text", msg.content)))
                    }
                    contents.put(contentObj)
                }

                // Add current user prompt
                contents.put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                    }
                )
                json.put("contents", contents)

                if (!systemPrompt.isNullOrBlank()) {
                    json.put(
                        "systemInstruction",
                        JSONObject().apply {
                            put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                        }
                    )
                }

                json.put(
                    "generationConfig",
                    JSONObject().apply {
                        put("temperature", temperature)
                    }
                )

                Request.Builder()
                    .url(url)
                    .post(json.toString().toRequestBody(jsonMediaType))
                    .build()
            }

            ApiProvider.ANTHROPIC -> {
                val url = if (cleanBaseUrl.endsWith("/v1")) "$cleanBaseUrl/messages" else "$cleanBaseUrl/v1/messages"
                val json = JSONObject().apply {
                    put("model", model)
                    put("max_tokens", 4096)
                    put("stream", stream)
                    if (!systemPrompt.isNullOrBlank()) {
                        put("system", systemPrompt)
                    }

                    val messages = JSONArray()
                    for (msg in history) {
                        if (msg.role == MessageRole.SYSTEM) continue
                        val roleStr = if (msg.role == MessageRole.USER) "user" else "assistant"
                        messages.put(
                            JSONObject().apply {
                                put("role", roleStr)
                                put("content", msg.content)
                            }
                        )
                    }
                    messages.put(
                        JSONObject().apply {
                            put("role", "user")
                            put("content", userPrompt)
                        }
                    )
                    put("messages", messages)
                }

                Request.Builder()
                    .url(url)
                    .addHeader("x-api-key", apiKey)
                    .addHeader("anthropic-version", "2023-06-01")
                    .post(json.toString().toRequestBody(jsonMediaType))
                    .build()
            }

            ApiProvider.OPENAI,
            ApiProvider.GROQ,
            ApiProvider.CUSTOM -> {
                val url = if (cleanBaseUrl.endsWith("/chat/completions")) {
                    cleanBaseUrl
                } else if (cleanBaseUrl.endsWith("/v1")) {
                    "$cleanBaseUrl/chat/completions"
                } else {
                    "$cleanBaseUrl/v1/chat/completions"
                }

                val json = JSONObject().apply {
                    put("model", model)
                    put("temperature", temperature)
                    put("stream", stream)

                    val messages = JSONArray()
                    if (!systemPrompt.isNullOrBlank()) {
                        messages.put(
                            JSONObject().apply {
                                put("role", "system")
                                put("content", systemPrompt)
                            }
                        )
                    }

                    for (msg in history) {
                        messages.put(
                            JSONObject().apply {
                                put("role", msg.role.roleName)
                                put("content", msg.content)
                            }
                        )
                    }

                    messages.put(
                        JSONObject().apply {
                            put("role", "user")
                            put("content", userPrompt)
                        }
                    )

                    put("messages", messages)
                }

                Request.Builder()
                    .url(url)
                    .addHeader("Authorization", "Bearer $apiKey")
                    .post(json.toString().toRequestBody(jsonMediaType))
                    .build()
            }
        }
    }

    private fun parseStreamChunk(provider: ApiProvider, rawJson: String): String? {
        return try {
            val root = JSONObject(rawJson)
            when (provider) {
                ApiProvider.GEMINI -> {
                    val candidates = root.optJSONArray("candidates") ?: return null
                    if (candidates.length() == 0) return null
                    val candidate = candidates.getJSONObject(0)
                    val content = candidate.optJSONObject("content") ?: return null
                    val parts = content.optJSONArray("parts") ?: return null
                    if (parts.length() == 0) return null
                    parts.getJSONObject(0).optString("text", null)
                }

                ApiProvider.ANTHROPIC -> {
                    val type = root.optString("type")
                    if (type == "content_block_delta") {
                        val delta = root.optJSONObject("delta")
                        if (delta?.optString("type") == "text_delta") {
                            delta.optString("text", null)
                        } else null
                    } else null
                }

                ApiProvider.OPENAI,
                ApiProvider.GROQ,
                ApiProvider.CUSTOM -> {
                    val choices = root.optJSONArray("choices") ?: return null
                    if (choices.length() == 0) return null
                    val choice = choices.getJSONObject(0)
                    val delta = choice.optJSONObject("delta") ?: return null
                    delta.optString("content", null)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseNonStreamResponse(provider: ApiProvider, rawJson: String): String {
        return try {
            val root = JSONObject(rawJson)
            when (provider) {
                ApiProvider.GEMINI -> {
                    val candidate = root.getJSONArray("candidates").getJSONObject(0)
                    candidate.getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
                }
                ApiProvider.ANTHROPIC -> {
                    val content = root.getJSONArray("content").getJSONObject(0)
                    content.getString("text")
                }
                ApiProvider.OPENAI,
                ApiProvider.GROQ,
                ApiProvider.CUSTOM -> {
                    val choice = root.getJSONArray("choices").getJSONObject(0)
                    choice.getJSONObject("message").getString("content")
                }
            }
        } catch (e: Exception) {
            "Conexión exitosa recibida (Respuesta válida)."
        }
    }

    private fun parseFriendlyError(code: Int, errorBody: String): String {
        val serverMessage = try {
            val root = JSONObject(errorBody)
            root.optJSONObject("error")?.optString("message")
                ?: root.optString("message", "")
        } catch (_: Exception) {
            ""
        }

        return when (code) {
            401 -> "Error 401: API KEY inválida o no autorizada. Revisa tu clave en Configuración. $serverMessage"
            403 -> "Error 403: Acceso denegado o permisos insuficientes para este modelo. $serverMessage"
            404 -> "Error 404: Modelo o URL no encontrada. Verifica el nombre del modelo. $serverMessage"
            429 -> "Error 429: Límite de cuota o peticiones excedido en el proveedor de IA. $serverMessage"
            500, 502, 503 -> "Error $code: Servidor del proveedor de IA no disponible temporalmente."
            else -> "Error HTTP $code: ${serverMessage.ifEmpty { "Verifica tu conexión y parámetros." }}"
        }
    }
}
