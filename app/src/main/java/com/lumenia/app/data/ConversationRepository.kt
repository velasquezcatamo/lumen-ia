package com.lumenia.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.lumenia.app.model.ApiProvider
import com.lumenia.app.model.ChatMessage
import com.lumenia.app.model.Conversation
import com.lumenia.app.model.ConversationSummary
import com.lumenia.app.model.MessageRole

class DatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE conversations (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                system_prompt TEXT,
                provider TEXT NOT NULL,
                model TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            );
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE messages (
                id TEXT PRIMARY KEY,
                conversation_id TEXT NOT NULL,
                role TEXT NOT NULL,
                content TEXT NOT NULL,
                timestamp INTEGER NOT NULL,
                FOREIGN KEY (conversation_id) REFERENCES conversations(id) ON DELETE CASCADE
            );
            """.trimIndent()
        )

        db.execSQL("CREATE INDEX idx_messages_conv ON messages(conversation_id);")
        db.execSQL("CREATE INDEX idx_conversations_updated ON conversations(updated_at DESC);")
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS messages;")
        db.execSQL("DROP TABLE IF EXISTS conversations;")
        onCreate(db)
    }

    companion object {
        private const val DATABASE_NAME = "lumen_ia.db"
        private const val DATABASE_VERSION = 1
    }
}

class ConversationRepository(context: Context) {
    private val dbHelper = DatabaseHelper(context.applicationContext)

    fun createConversation(conversation: Conversation): Conversation {
        val db = dbHelper.writableDatabase
        val cv = ContentValues().apply {
            put("id", conversation.id)
            put("title", conversation.title)
            put("system_prompt", conversation.systemPrompt)
            put("provider", conversation.provider.name)
            put("model", conversation.model)
            put("created_at", conversation.createdAt)
            put("updated_at", conversation.updatedAt)
        }
        db.insertWithOnConflict("conversations", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        return conversation
    }

    fun getConversation(conversationId: String): Conversation? {
        val db = dbHelper.readableDatabase
        val cursor = db.query(
            "conversations",
            arrayOf("id", "title", "system_prompt", "provider", "model", "created_at", "updated_at"),
            "id = ?",
            arrayOf(conversationId),
            null,
            null,
            null
        )
        return cursor.use {
            if (it.moveToFirst()) {
                Conversation(
                    id = it.getString(0),
                    title = it.getString(1),
                    systemPrompt = it.getString(2),
                    provider = ApiProvider.fromString(it.getString(3)),
                    model = it.getString(4),
                    createdAt = it.getLong(5),
                    updatedAt = it.getLong(6)
                )
            } else {
                null
            }
        }
    }

    fun getAllSummaries(): List<ConversationSummary> {
        val db = dbHelper.readableDatabase
        val query = """
            SELECT 
                c.id, 
                c.title, 
                c.provider, 
                c.model, 
                c.updated_at,
                (SELECT content FROM messages WHERE conversation_id = c.id ORDER BY timestamp DESC LIMIT 1) AS last_content,
                (SELECT COUNT(*) FROM messages WHERE conversation_id = c.id) AS msg_count
            FROM conversations c
            ORDER BY c.updated_at DESC
        """.trimIndent()

        val summaries = mutableListOf<ConversationSummary>()
        db.rawQuery(query, null).use { cursor ->
            while (cursor.moveToNext()) {
                summaries.add(
                    ConversationSummary(
                        id = cursor.getString(0),
                        title = cursor.getString(1),
                        provider = ApiProvider.fromString(cursor.getString(2)),
                        model = cursor.getString(3),
                        updatedAt = cursor.getLong(4),
                        lastMessagePreview = cursor.getString(5),
                        messageCount = cursor.getInt(6)
                    )
                )
            }
        }
        return summaries
    }

    fun getMessages(conversationId: String): List<ChatMessage> {
        val db = dbHelper.readableDatabase
        val cursor = db.query(
            "messages",
            arrayOf("id", "conversation_id", "role", "content", "timestamp"),
            "conversation_id = ?",
            arrayOf(conversationId),
            null,
            null,
            "timestamp ASC"
        )
        val messages = mutableListOf<ChatMessage>()
        cursor.use {
            while (it.moveToNext()) {
                messages.add(
                    ChatMessage(
                        id = it.getString(0),
                        conversationId = it.getString(1),
                        role = MessageRole.fromString(it.getString(2)),
                        content = it.getString(3),
                        timestamp = it.getLong(4),
                        isStreaming = false
                    )
                )
            }
        }
        return messages
    }

    fun saveMessage(message: ChatMessage) {
        val db = dbHelper.writableDatabase
        val cv = ContentValues().apply {
            put("id", message.id)
            put("conversation_id", message.conversationId)
            put("role", message.role.roleName)
            put("content", message.content)
            put("timestamp", message.timestamp)
        }
        db.insertWithOnConflict("messages", null, cv, SQLiteDatabase.CONFLICT_REPLACE)

        // Update conversation's updatedAt timestamp
        val updateConv = ContentValues().apply {
            put("updated_at", message.timestamp)
        }
        db.update("conversations", updateConv, "id = ?", arrayOf(message.conversationId))
    }

    fun updateMessageContent(messageId: String, content: String) {
        val db = dbHelper.writableDatabase
        val cv = ContentValues().apply {
            put("content", content)
        }
        db.update("messages", cv, "id = ?", arrayOf(messageId))
    }

    fun updateConversationTitle(conversationId: String, title: String) {
        val db = dbHelper.writableDatabase
        val cv = ContentValues().apply {
            put("title", title)
        }
        db.update("conversations", cv, "id = ?", arrayOf(conversationId))
    }

    fun deleteConversation(conversationId: String): Boolean {
        val db = dbHelper.writableDatabase
        db.delete("messages", "conversation_id = ?", arrayOf(conversationId))
        val rows = db.delete("conversations", "id = ?", arrayOf(conversationId))
        return rows > 0
    }

    fun deleteAllConversations() {
        val db = dbHelper.writableDatabase
        db.delete("messages", null, null)
        db.delete("conversations", null, null)
    }
}
