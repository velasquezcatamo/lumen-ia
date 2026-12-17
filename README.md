# ⚡ Lumen IA - Cliente Inteligente para Android

Una aplicación Android moderna, ligera y de alto rendimiento diseñada con **Jetpack Compose** y **Material 3**. Permite conectar tu propia API KEY de inteligencia artificial, configurar un System Prompt personalizado, conversar con streaming de texto en tiempo real y gestionar tu historial de consultas de manera limpia y privada.

---

## ✨ Características Principales

- 🔑 **Soporte Multi-Proveedor de IA**:
  - **Google Gemini** (Gemini 1.5 Flash, Gemini 1.5 Pro, Gemini 2.0 Flash) *(Nivel gratuito generoso en AI Studio)*.
  - **OpenAI** (GPT-4o-mini, GPT-4o, GPT-3.5-Turbo).
  - **Groq** (Llama 3.3 70B, Llama 3.1 8B, Mixtral) *(Velocidad extrema de respuesta)*.
  - **Anthropic Claude** (Claude 3.5 Haiku, Claude 3.5 Sonnet).
  - **Custom / OpenRouter** (Compatible con cualquier endpoint OpenAI-compatible o servidores locales como Ollama/vLLM).
- 🧠 **System Prompt Configurable**:
  - Define la personalidad, rol o instrucciones maestras para la IA.
  - Botones de acceso rápido predefinidos: *Conciso*, *Programador Senior*, *Amable & General*, *Traductor*.
- ⚡ **Streaming en Tiempo Real (SSE)**:
  - Observa cómo la IA escribe palabra por palabra al instante.
  - Botón interactivo para **detener** la respuesta en cualquier momento.
- 🕒 **Historial y Recientes**:
  - Almacenamiento local ultrarrápido con SQLite nativo (privacidad total: nada pasa por servidores intermediarios).
  - Buscador de conversaciones anteriores.
  - Eliminación individual de conversaciones o botón para **Vaciar todo el historial**.
- 📝 **Renderizador Markdown y Bloques de Código**:
  - Formato con negritas, listas y bloques de código con botón para **Copiar código** en un toque.
- 🚀 **Compilación Automática con GitHub Actions**:
  - Flujo de integración continua listo. Al subir el código a GitHub, se compila automáticamente el archivo `.apk` instalable y queda disponible para su descarga en la pestaña de **Actions**.

---

## 🛠️ Tecnologías y Arquitectura

- **Lenguaje**: Kotlin 2.0
- **UI Toolkit**: Jetpack Compose con Material 3
- **Conexión de Red**: OkHttp 4 con Server-Sent Events (SSE) y Coroutines Flow
- **Base de Datos**: SQLite nativo (`SQLiteOpenHelper`) — Cero overhead de KSP/Room, compilación relámpago
- **Inyección de Dependencias**: Arquitectura limpia basada en `ViewModel` y repositorios
- **CI/CD**: GitHub Actions con JDK 17 y Gradle 8.11

---

## 📱 Cómo Subir a GitHub y Descargar tu APK

### 1. Inicializar Git y subir a tu repositorio
Abre una terminal en la carpeta del proyecto (`lumen-ia`):

```bash
git init
git add .
git commit -m "feat: Versión inicial de Lumen IA"
git branch -M main
git remote add origin https://github.com/TU-USUARIO/lumen-ia.git
git push -u origin main
```

### 2. Descargar el APK desde GitHub Actions
1. Ve a tu repositorio en GitHub y haz clic en la pestaña **Actions**.
2. Verás ejecutándose el flujo **"Compilar APK Android (Lumen IA)"**.
3. Una vez terminado (unos 2 a 3 minutos), haz clic en la ejecución.
4. En la sección **Artifacts** (al final de la página), descarga el archivo **`LumenIA-Android-APK`**.
5. Descomprímelo y pásalo a tu celular Android para instalarlo directamente.

---

## 🔑 Dónde obtener las API Keys

- **Google Gemini (Gratis)**: [Google AI Studio](https://aistudio.google.com/app/apikey)
- **Groq (Nivel gratuito ultra rápido)**: [Groq Console](https://console.groq.com/keys)
- **OpenAI**: [OpenAI Platform](https://platform.openai.com/api-keys)
- **Anthropic Claude**: [Anthropic Console](https://console.anthropic.com/settings/keys)
- **OpenRouter**: [OpenRouter Keys](https://openrouter.ai/keys)

---

## 🔒 Privacidad y Seguridad

Tu clave de API se almacena de forma estrictamente local en el dispositivo Android mediante `SharedPreferences` privadas de la aplicación. Las peticiones viajan con cifrado TLS (HTTPS) directamente desde tu teléfono al servidor de IA elegido, sin servidores terceros ni recolección de datos.
