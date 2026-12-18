package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.Message
import com.example.ui.viewmodel.ChatViewModel
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    chatId: String,
    recipientUid: String,
    onBack: () -> Unit
) {
    BackHandler {
        onBack()
    }

    var recipientName by remember { mutableStateOf("Chat") }
    var recipientPhoto by remember { mutableStateOf("") }
    var recipientOnline by remember { mutableStateOf(false) }
    var recipientLastSeen by remember { mutableStateOf(0L) }
    var showOnlineStatus by remember { mutableStateOf(true) }
    var showLastSeenStatus by remember { mutableStateOf(true) }

    var textInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val messages = viewModel.messages
    val currentUid = viewModel.firebaseUser?.uid ?: ""

    LaunchedEffect(recipientUid) {
        if (recipientUid.isNotBlank()) {
            val doc = FirebaseFirestore.getInstance().collection("users").document(recipientUid).get().await()
            if (doc.exists()) {
                recipientName = doc.getString("name") ?: "User"
                recipientPhoto = doc.getString("photoURL") ?: ""
                recipientOnline = doc.getBoolean("online") ?: false
                recipientLastSeen = doc.getLong("lastSeen") ?: 0L
                showOnlineStatus = doc.getBoolean("showOnline") ?: true
                showLastSeenStatus = doc.getBoolean("showLastSeen") ?: true
            }
        }
    }

    LaunchedEffect(chatId) {
        viewModel.markChatAsRead(chatId)
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (recipientPhoto.isNotBlank()) {
                            AsyncImage(
                                model = recipientPhoto,
                                contentDescription = null,
                                modifier = Modifier.size(36.dp).clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = recipientName.take(1).uppercase(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(recipientName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            val subText = when {
                                recipientOnline && showOnlineStatus -> "online"
                                showLastSeenStatus && recipientLastSeen > 0 -> "last seen at ${formatLastSeen(recipientLastSeen)}"
                                else -> ""
                            }
                            if (subText.isNotBlank()) {
                                Text(subText, fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = { Text("Type a message...") },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(24.dp),
                        maxLines = 4
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (textInput.isNotBlank()) {
                                viewModel.sendMessage(chatId, textInput, recipientUid)
                                textInput = ""
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    ) {
                        Icon(Icons.Default.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item { Spacer(modifier = Modifier.height(8.dp)) }
                items(messages) { message ->
                    val isMe = message.senderId == currentUid
                    MessageBubble(message = message, isMe = isMe)
                }
                item { Spacer(modifier = Modifier.height(8.dp)) }
            }
        }
    }
}

@Composable
fun MessageBubble(message: Message, isMe: Boolean) {
    val bubbleColor = if (isMe) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    val textColor = if (isMe) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isMe) 16.dp else 4.dp,
                bottomEnd = if (isMe) 4.dp else 16.dp
            ),
            color = bubbleColor,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(text = message.text, color = textColor, fontSize = 15.sp)
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatMsgTime(message.createdAt),
                        fontSize = 11.sp,
                        color = textColor.copy(alpha = 0.6f)
                    )
                    if (isMe) {
                        Spacer(modifier = Modifier.width(4.dp))
                        // Status tick icon
                        when (message.status) {
                            "sending" -> Icon(Icons.Default.AccessTime, contentDescription = "Sending", modifier = Modifier.size(12.dp), tint = textColor.copy(alpha = 0.6f))
                            "sent" -> Icon(Icons.Default.Check, contentDescription = "Sent", modifier = Modifier.size(14.dp), tint = textColor.copy(alpha = 0.6f))
                            "delivered" -> Icon(Icons.Default.DoneAll, contentDescription = "Delivered", modifier = Modifier.size(14.dp), tint = textColor.copy(alpha = 0.6f))
                            "read" -> Icon(Icons.Default.DoneAll, contentDescription = "Read", modifier = Modifier.size(14.dp), tint = Color(0xFF34B7F1)) // WhatsApp blue tick
                            else -> Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = textColor.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }
    }
}

private fun formatMsgTime(timeMillis: Long): String {
    if (timeMillis == 0L) return ""
    val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
    return sdf.format(Date(timeMillis))
}

private fun formatLastSeen(timeMillis: Long): String {
    val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
    return sdf.format(Date(timeMillis))
}
