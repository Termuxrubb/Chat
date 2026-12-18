package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.Chat
import com.example.ui.viewmodel.ChatViewModel
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: ChatViewModel,
    onOpenChat: (String, String) -> Unit, // chatId, recipientUid
    onOpenContacts: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAdmin: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Chats, 1: Profile, 2: Settings
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (isSearching) {
                        TextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search chats...") },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                                unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(viewModel.appConfig.appName, fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    if (selectedTab == 0) {
                        IconButton(onClick = {
                            isSearching = !isSearching
                            if (!isSearching) searchQuery = ""
                        }) {
                            Icon(
                                imageVector = if (isSearching) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = "Search"
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Chat, contentDescription = "Chats") },
                    label = { Text("Chats") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
                    label = { Text("Profile") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") }
                )
            }
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = onOpenContacts,
                    containerColor = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Message,
                        contentDescription = "New Chat / Contacts",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (selectedTab) {
                0 -> {
                    ChatListContent(
                        viewModel = viewModel,
                        searchQuery = searchQuery,
                        onOpenChat = onOpenChat,
                        onOpenContacts = onOpenContacts
                    )
                }
                1 -> {
                    ProfileScreen(viewModel = viewModel)
                }
                2 -> {
                    SettingsScreen(
                        viewModel = viewModel,
                        onOpenNotifications = onOpenNotifications,
                        onOpenAdmin = onOpenAdmin
                    )
                }
            }
        }
    }
}

@Composable
fun ChatListContent(
    viewModel: ChatViewModel,
    searchQuery: String,
    onOpenChat: (String, String) -> Unit,
    onOpenContacts: () -> Unit
) {
    val chats = viewModel.chats
    val currentUid = viewModel.firebaseUser?.uid ?: return

    if (chats.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Icon(
                    imageVector = Icons.Default.ChatBubbleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text("No chats yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Start a conversation by adding a contact.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(onClick = onOpenContacts, shape = RoundedCornerShape(12.dp)) {
                    Text("Add Contact / Start Chat")
                }
            }
        }
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(chats) { chat ->
                val otherUid = chat.participants.firstOrNull { it != currentUid } ?: ""
                val unreadCount = chat.unreadCounts[currentUid] ?: 0

                var otherName by remember { mutableStateOf("Loading...") }
                var otherPhoto by remember { mutableStateOf("") }

                LaunchedEffect(otherUid) {
                    if (otherUid.isNotBlank()) {
                        val doc = FirebaseFirestore.getInstance().collection("users").document(otherUid).get().await()
                        if (doc.exists()) {
                            otherName = doc.getString("name") ?: "Chat User"
                            otherPhoto = doc.getString("photoURL") ?: ""
                        }
                    }
                }

                if (searchQuery.isBlank() || otherName.contains(searchQuery, ignoreCase = true) || chat.lastMessage.contains(searchQuery, ignoreCase = true)) {
                    ListItem(
                        headlineContent = { Text(otherName, fontWeight = FontWeight.Bold) },
                        supportingContent = {
                            Text(
                                text = if (chat.lastMessage.isBlank()) "Tap to chat" else chat.lastMessage,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                            )
                        },
                        leadingContent = {
                            if (otherPhoto.isNotBlank()) {
                                AsyncImage(
                                    model = otherPhoto,
                                    contentDescription = null,
                                    modifier = Modifier.size(52.dp).clip(CircleShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = otherName.take(1).uppercase(),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        },
                        trailingContent = {
                            Column(horizontalAlignment = Alignment.End) {
                                if (chat.lastMessageAt > 0L) {
                                    Text(
                                        text = formatChatTime(chat.lastMessageAt),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                                    )
                                }
                                if (unreadCount > 0) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                        Text(text = unreadCount.toString(), color = MaterialTheme.colorScheme.onPrimary)
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenChat(chat.chatId, otherUid) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
                }
            }
        }
    }
}

private fun formatChatTime(timeMillis: Long): String {
    val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
    return sdf.format(Date(timeMillis))
}
