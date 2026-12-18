package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.ChatViewModel

@Composable
fun SettingsScreen(
    viewModel: ChatViewModel,
    onOpenNotifications: () -> Unit,
    onOpenAdmin: () -> Unit
) {
    val user = viewModel.currentUser
    val isAdmin = user?.isAdmin == true || user?.email == "admin@chat.com"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(24.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                ListItem(
                    headlineContent = { Text("Notifications", fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text("View system alerts and updates") },
                    leadingContent = { Icon(Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable { onOpenNotifications() }
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
                ListItem(
                    headlineContent = { Text("App Version", fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text("1.0.0 (ChatApp)") },
                    leadingContent = { Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                )
            }
        }

        if (isAdmin) {
            Spacer(modifier = Modifier.height(16.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
            ) {
                ListItem(
                    headlineContent = { Text("Admin Dashboard", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) },
                    supportingContent = { Text("Manage users, number requests, and remote config") },
                    leadingContent = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable { onOpenAdmin() }
                )
            }
        }
    }
}
