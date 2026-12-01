package com.example.model

enum class MessageSender {
    USER,
    BOT,
    SYSTEM
}

data class ChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val sender: MessageSender,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val matchedProduct: Product? = null,
    val matchedSize: ProductSize? = null,
    val isSpoken: Boolean = false
)
