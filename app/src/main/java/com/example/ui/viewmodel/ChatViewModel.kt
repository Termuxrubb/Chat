package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    var firebaseUser by mutableStateOf(auth.currentUser)
        private set

    var currentUser by mutableStateOf<User?>(null)
        private set

    var appConfig by mutableStateOf(AppConfig())
        private set

    var contacts by mutableStateOf<List<Contact>>(emptyList())
        private set

    var chats by mutableStateOf<List<Chat>>(emptyList())
        private set

    var messages by mutableStateOf<List<Message>>(emptyList())
        private set

    var notifications by mutableStateOf<List<AppNotification>>(emptyList())
        private set

    var pendingNumberRequests by mutableStateOf<List<NumberRequest>>(emptyList())
        private set

    var allUsers by mutableStateOf<List<User>>(emptyList())
        private set

    var isSetupComplete by mutableStateOf(false)
        private set

    var isLoading by mutableStateOf(false)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    init {
        listenToConfig()
        listenToNotifications()
        if (auth.currentUser != null) {
            loadUserData(auth.currentUser!!.uid)
        }
    }

    fun updateFirebaseUser(user: com.google.firebase.auth.FirebaseUser?) {
        firebaseUser = user
        if (user != null) {
            loadUserData(user.uid)
        } else {
            currentUser = null
            isSetupComplete = false
        }
    }

    fun loadUserData(uid: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val doc = db.collection("users").document(uid).get().await()
                if (doc.exists()) {
                    val user = doc.toObject(User::class.java)
                    currentUser = user
                    isSetupComplete = user != null && user.username.isNotBlank() && user.phone.isNotBlank()
                    if (isSetupComplete) {
                        updatePresence(true)
                        listenToContacts(uid)
                        listenToChats(uid)
                        checkNumberRequests(uid)
                        if (user?.isAdmin == true || user?.email == "admin@chat.com") {
                            loadAdminData()
                        }
                    }
                } else {
                    currentUser = null
                    isSetupComplete = false
                }
            } catch (e: Exception) {
                Log.e("ChatViewModel", "Error loading user data", e)
            }
        }
    }

    private fun listenToConfig() {
        db.collection("config").document("app").addSnapshotListener { snapshot, _ ->
            if (snapshot != null && snapshot.exists()) {
                val cfg = snapshot.toObject(AppConfig::class.java)
                if (cfg != null) appConfig = cfg
            }
        }
    }

    private fun listenToNotifications() {
        db.collection("notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    notifications = snapshot.documents.mapNotNull { it.toObject(AppNotification::class.java) }
                }
            }
    }

    private fun listenToContacts(uid: String) {
        db.collection("users").document(uid).collection("contacts")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    contacts = snapshot.documents.mapNotNull { it.toObject(Contact::class.java) }
                }
            }
    }

    private fun listenToChats(uid: String) {
        db.collection("chats")
            .whereArrayContains("participants", uid)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    chats = snapshot.documents.mapNotNull { it.toObject(Chat::class.java) }
                        .sortedByDescending { it.lastMessageAt }
                }
            }
    }

    private fun checkNumberRequests(uid: String) {
        db.collection("numberRequests")
            .whereEqualTo("uid", uid)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val reqs = snapshot.documents.mapNotNull { it.toObject(NumberRequest::class.java) }
                    for (req in reqs) {
                        if (req.status == "approved" && currentUser != null && currentUser!!.phone != req.newPhone) {
                            // Update phone
                            val newPhone = req.newPhone
                            viewModelScope.launch(Dispatchers.IO) {
                                db.collection("users").document(uid).update("phone", newPhone).await()
                                // Update phone index
                                db.collection("phones").document(newPhone).set(mapOf("uid" to uid)).await()
                                loadUserData(uid)
                            }
                        }
                    }
                }
            }
    }

    fun updatePresence(isOnline: Boolean) {
        val uid = firebaseUser?.uid ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                db.collection("users").document(uid).update(
                    mapOf(
                        "online" to isOnline,
                        "lastSeen" to System.currentTimeMillis()
                    )
                ).await()
            } catch (e: Exception) {
                Log.e("ChatViewModel", "Error updating presence", e)
            }
        }
    }

    suspend fun checkUsernameAvailable(username: String): Boolean {
        val lower = username.lowercase().trim()
        val doc = db.collection("usernames").document(lower).get().await()
        return !doc.exists()
    }

    fun completeSetup(name: String, username: String, phone: String, onResult: (Boolean, String?) -> Unit) {
        val user = firebaseUser ?: return onResult(false, "Not authenticated")
        val uid = user.uid
        val lowerUsername = username.lowercase().trim()
        val formattedPhone = "+91$phone"

        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Check username uniqueness
                val unameDoc = db.collection("usernames").document(lowerUsername).get().await()
                if (unameDoc.exists() && unameDoc.getString("uid") != uid) {
                    onResult(false, "Username already taken")
                    return@launch
                }

                // Check phone uniqueness
                val phoneDoc = db.collection("phones").document(formattedPhone).get().await()
                if (phoneDoc.exists() && phoneDoc.getString("uid") != uid) {
                    onResult(false, "Phone number already registered")
                    return@launch
                }

                val userIdNumeric = (100000000000L..999999999999L).random().toString()
                val isAdminEmail = user.email == "admin@chat.com"

                val newUser = User(
                    uid = uid,
                    name = name.trim(),
                    username = username.trim(),
                    usernameLower = lowerUsername,
                    phone = formattedPhone,
                    email = user.email ?: "",
                    photoURL = user.photoUrl?.toString() ?: "",
                    userId = userIdNumeric,
                    status = "active",
                    showOnline = true,
                    showLastSeen = true,
                    online = true,
                    lastSeen = System.currentTimeMillis(),
                    createdAt = System.currentTimeMillis(),
                    isAdmin = isAdminEmail
                )

                db.collection("users").document(uid).set(newUser).await()
                db.collection("usernames").document(lowerUsername).set(mapOf("uid" to uid)).await()
                db.collection("phones").document(formattedPhone).set(mapOf("uid" to uid)).await()

                currentUser = newUser
                isSetupComplete = true
                listenToContacts(uid)
                listenToChats(uid)
                onResult(true, null)
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "Setup failed")
            }
        }
    }

    fun addContact(name: String, phoneInput: String, onResult: (Boolean, String?) -> Unit) {
        val uid = firebaseUser?.uid ?: return onResult(false, "Not authenticated")
        val formattedPhone = "+91$phoneInput"

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val phoneDoc = db.collection("phones").document(formattedPhone).get().await()
                var contactUid = ""
                var isRegistered = false

                if (phoneDoc.exists()) {
                    contactUid = phoneDoc.getString("uid") ?: ""
                    isRegistered = true
                } else {
                    contactUid = formattedPhone // fallback id if not registered
                }

                val contact = Contact(
                    contactUid = contactUid,
                    name = name.trim(),
                    phone = formattedPhone,
                    isRegistered = isRegistered
                )

                db.collection("users").document(uid).collection("contacts")
                    .document(contactUid).set(contact).await()

                onResult(true, null)
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "Failed to add contact")
            }
        }
    }

    fun openChat(otherUid: String, onChatReady: (String) -> Unit) {
        val uid = firebaseUser?.uid ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val chatId = if (uid < otherUid) "${uid}_${otherUid}" else "${otherUid}_${uid}"
                val chatDoc = db.collection("chats").document(chatId).get().await()

                if (!chatDoc.exists()) {
                    val newChat = Chat(
                        chatId = chatId,
                        participants = listOf(uid, otherUid),
                        lastMessage = "",
                        lastMessageAt = System.currentTimeMillis(),
                        unreadCounts = mapOf(uid to 0, otherUid to 0)
                    )
                    db.collection("chats").document(chatId).set(newChat).await()
                }

                _activeChatId.value = chatId
                listenToMessages(chatId)
                onChatReady(chatId)
            } catch (e: Exception) {
                Log.e("ChatViewModel", "Error opening chat", e)
            }
        }
    }

    private fun listenToMessages(chatId: String) {
        db.collection("chats").document(chatId).collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val msgs = snapshot.documents.mapNotNull { it.toObject(Message::class.java) }
                    messages = msgs

                    // Mark received messages as delivered / read
                    val uid = firebaseUser?.uid
                    if (uid != null) {
                        for (doc in snapshot.documents) {
                            val msg = doc.toObject(Message::class.java)
                            if (msg != null && msg.senderId != uid && msg.status == "sent") {
                                doc.reference.update("status", "delivered")
                            }
                        }
                    }
                }
            }
    }

    fun markChatAsRead(chatId: String) {
        val uid = firebaseUser?.uid ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                db.collection("chats").document(chatId)
                    .update("unreadCounts.$uid", 0)
                    .await()

                // Mark messages as read
                val msgDocs = db.collection("chats").document(chatId).collection("messages")
                    .whereNotEqualTo("senderId", uid)
                    .get().await()

                for (doc in msgDocs.documents) {
                    if (doc.getString("status") != "read") {
                        doc.reference.update("status", "read")
                    }
                }
            } catch (e: Exception) {
                Log.e("ChatViewModel", "Error marking chat as read", e)
            }
        }
    }

    fun sendMessage(chatId: String, text: String, recipientUid: String) {
        val uid = firebaseUser?.uid ?: return
        if (text.isBlank()) return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val messageId = UUID.randomUUID().toString()
                val message = Message(
                    messageId = messageId,
                    senderId = uid,
                    text = text.trim(),
                    createdAt = System.currentTimeMillis(),
                    status = "sent"
                )

                db.collection("chats").document(chatId).collection("messages")
                    .document(messageId).set(message).await()

                // Update chat last message & unread count
                val chatDoc = db.collection("chats").document(chatId).get().await()
                val chat = chatDoc.toObject(Chat::class.java)
                val currentUnread = chat?.unreadCounts?.get(recipientUid) ?: 0

                db.collection("chats").document(chatId).update(
                    mapOf(
                        "lastMessage" to text.trim(),
                        "lastMessageAt" to System.currentTimeMillis(),
                        "unreadCounts.$recipientUid" to currentUnread + 1
                    )
                ).await()
            } catch (e: Exception) {
                Log.e("ChatViewModel", "Error sending message", e)
            }
        }
    }

    fun requestPhoneChange(newPhone: String, onResult: (Boolean, String?) -> Unit) {
        val user = currentUser ?: return onResult(false, "User not loaded")
        val formattedNewPhone = "+91$newPhone"

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val reqId = UUID.randomUUID().toString()
                val req = NumberRequest(
                    requestId = reqId,
                    uid = user.uid,
                    name = user.name,
                    oldPhone = user.phone,
                    newPhone = formattedNewPhone,
                    status = "pending",
                    createdAt = System.currentTimeMillis()
                )

                db.collection("numberRequests").document(reqId).set(req).await()
                onResult(true, null)
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "Failed to request number change")
            }
        }
    }

    fun updateProfile(name: String, username: String, showOnline: Boolean, showLastSeen: Boolean, onResult: (Boolean, String?) -> Unit) {
        val uid = firebaseUser?.uid ?: return onResult(false, "Not authenticated")
        val lowerUsername = username.lowercase().trim()

        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (currentUser?.username != username) {
                    val unameDoc = db.collection("usernames").document(lowerUsername).get().await()
                    if (unameDoc.exists() && unameDoc.getString("uid") != uid) {
                        onResult(false, "Username already taken")
                        return@launch
                    }
                    db.collection("usernames").document(currentUser!!.username.lowercase()).delete().await()
                    db.collection("usernames").document(lowerUsername).set(mapOf("uid" to uid)).await()
                }

                db.collection("users").document(uid).update(
                    mapOf(
                        "name" to name.trim(),
                        "username" to username.trim(),
                        "usernameLower" to lowerUsername,
                        "showOnline" to showOnline,
                        "showLastSeen" to showLastSeen
                    )
                ).await()

                loadUserData(uid)
                onResult(true, null)
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "Failed to update profile")
            }
        }
    }

    fun logout() {
        updatePresence(false)
        auth.signOut()
        firebaseUser = null
        currentUser = null
        isSetupComplete = false
    }

    // Admin functions
    fun loadAdminData() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val usersSnap = db.collection("users").get().await()
                allUsers = usersSnap.documents.mapNotNull { it.toObject(User::class.java) }

                val reqsSnap = db.collection("numberRequests").whereEqualTo("status", "pending").get().await()
                pendingNumberRequests = reqsSnap.documents.mapNotNull { it.toObject(NumberRequest::class.java) }
            } catch (e: Exception) {
                Log.e("ChatViewModel", "Error loading admin data", e)
            }
        }
    }

    fun updateUserStatus(targetUid: String, newStatus: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                db.collection("users").document(targetUid).update("status", newStatus).await()
                loadAdminData()
            } catch (e: Exception) {
                Log.e("ChatViewModel", "Error updating user status", e)
            }
        }
    }

    fun handleNumberRequest(requestId: String, approved: Boolean, targetUid: String, newPhone: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val status = if (approved) "approved" else "rejected"
                db.collection("numberRequests").document(requestId).update("status", status).await()
                if (approved) {
                    db.collection("users").document(targetUid).update("phone", newPhone).await()
                    db.collection("phones").document(newPhone).set(mapOf("uid" to targetUid)).await()
                }
                loadAdminData()
            } catch (e: Exception) {
                Log.e("ChatViewModel", "Error handling number request", e)
            }
        }
    }

    fun broadcastNotification(title: String, message: String, type: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val id = UUID.randomUUID().toString()
                val notif = AppNotification(
                    notificationId = id,
                    title = title.trim(),
                    message = message.trim(),
                    type = type,
                    createdAt = System.currentTimeMillis()
                )
                db.collection("notifications").document(id).set(notif).await()
            } catch (e: Exception) {
                Log.e("ChatViewModel", "Error broadcasting notification", e)
            }
        }
    }

    fun updateAppConfig(config: AppConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                db.collection("config").document("app").set(config).await()
                appConfig = config
            } catch (e: Exception) {
                Log.e("ChatViewModel", "Error updating app config", e)
            }
        }
    }
}
