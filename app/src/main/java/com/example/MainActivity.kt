package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.ChatViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: ChatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val lifecycleOwner = LocalLifecycleOwner.current

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> viewModel.updatePresence(true)
                        Lifecycle.Event.ON_PAUSE -> viewModel.updatePresence(false)
                        else -> {}
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainRouter(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
fun MainRouter(viewModel: ChatViewModel) {
    val firebaseUser = viewModel.firebaseUser
    val currentUser = viewModel.currentUser
    val appConfig = viewModel.appConfig

    var currentScreen by remember { mutableStateOf("home") }
    var activeChatId by remember { mutableStateOf("") }
    var activeRecipientUid by remember { mutableStateOf("") }

    if (appConfig.maintenanceMode) {
        FullNoticeScreen(title = "Maintenance Mode", message = appConfig.maintenanceMessage, onLogout = { viewModel.logout() })
        return
    }

    if (firebaseUser == null) {
        LoginScreen(viewModel = viewModel)
        return
    }

    if (currentUser == null && !appConfig.registrationOpen) {
        FullNoticeScreen(title = "Registration Closed", message = "New user registration is currently closed by admin.", onLogout = { viewModel.logout() })
        return
    }

    if (!viewModel.isSetupComplete) {
        SetupScreen(viewModel = viewModel)
        return
    }

    when (currentUser?.status) {
        "disabled" -> {
            FullNoticeScreen(title = "Account Disabled", message = "Your account has been disabled by admin.", onLogout = { viewModel.logout() })
            return
        }
        "blocked" -> {
            FullNoticeScreen(title = "Account Blocked", message = "Your account has been blocked due to policy violations.", onLogout = { viewModel.logout() })
            return
        }
    }

    when (currentScreen) {
        "home" -> {
            HomeScreen(
                viewModel = viewModel,
                onOpenChat = { chatId, recipientUid ->
                    activeChatId = chatId
                    activeRecipientUid = recipientUid
                    currentScreen = "chat"
                },
                onOpenContacts = { currentScreen = "contacts" },
                onOpenNotifications = { currentScreen = "notifications" },
                onOpenAdmin = { currentScreen = "admin" }
            )
        }
        "contacts" -> {
            ContactsScreen(
                viewModel = viewModel,
                onBack = { currentScreen = "home" },
                onOpenChat = { chatId, recipientUid ->
                    activeChatId = chatId
                    activeRecipientUid = recipientUid
                    currentScreen = "chat"
                }
            )
        }
        "chat" -> {
            ChatScreen(
                viewModel = viewModel,
                chatId = activeChatId,
                recipientUid = activeRecipientUid,
                onBack = { currentScreen = "home" }
            )
        }
        "notifications" -> {
            NotificationsScreen(
                viewModel = viewModel,
                onBack = { currentScreen = "home" }
            )
        }
        "admin" -> {
            AdminScreen(
                viewModel = viewModel,
                onBack = { currentScreen = "home" }
            )
        }
        else -> {
            HomeScreen(
                viewModel = viewModel,
                onOpenChat = { chatId, recipientUid ->
                    activeChatId = chatId
                    activeRecipientUid = recipientUid
                    currentScreen = "chat"
                },
                onOpenContacts = { currentScreen = "contacts" },
                onOpenNotifications = { currentScreen = "notifications" },
                onOpenAdmin = { currentScreen = "admin" }
            )
        }
    }
}

@Composable
fun FullNoticeScreen(title: String, message: String, onLogout: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
            Spacer(modifier = Modifier.height(16.dp))
            Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(32.dp))
            Button(onClick = onLogout, shape = RoundedCornerShape(12.dp)) {
                Text("Log Out")
            }
        }
    }
}
