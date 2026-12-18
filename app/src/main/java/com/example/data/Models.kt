package com.example.data

data class User(
    val uid: String = "",
    val name: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val phone: String = "",
    val email: String = "",
    val photoURL: String = "",
    val userId: String = "", // 12-digit numeric ID
    val status: String = "active", // active, disabled, blocked
    val showOnline: Boolean = true,
    val showLastSeen: Boolean = true,
    val online: Boolean = false,
    val lastSeen: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val isAdmin: Boolean = false
)

data class Contact(
    val contactUid: String = "",
    val name: String = "",
    val phone: String = "",
    val isRegistered: Boolean = true
)

data class Chat(
    val chatId: String = "",
    val participants: List<String> = emptyList(),
    val lastMessage: String = "",
    val lastMessageAt: Long = 0L,
    val unreadCounts: Map<String, Int> = emptyMap()
)

data class Message(
    val messageId: String = "",
    val senderId: String = "",
    val text: String = "",
    val createdAt: Long = 0L,
    val status: String = "sending" // sending, sent, delivered, read
)

data class NumberRequest(
    val requestId: String = "",
    val uid: String = "",
    val name: String = "",
    val oldPhone: String = "",
    val newPhone: String = "",
    val status: String = "pending", // pending, approved, rejected
    val createdAt: Long = 0L
)

data class AppConfig(
    val appName: String = "ChatApp",
    val primaryColor: String = "#25D366",
    val accentColor: String = "#128C7E",
    val theme: String = "dark", // dark, light, system
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "App is under maintenance. Please check back later.",
    val registrationOpen: Boolean = true
)

data class AppNotification(
    val notificationId: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = "normal", // alert, update, normal
    val createdAt: Long = 0L
)
