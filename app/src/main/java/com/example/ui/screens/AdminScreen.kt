package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.ChatViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(viewModel: ChatViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Users, 1: Number Requests, 2: Broadcast, 3: Config

    val users = viewModel.allUsers
    val requests = viewModel.pendingNumberRequests
    val config = viewModel.appConfig

    var appName by remember(config) { mutableStateOf(config.appName) }
    var maintenanceMode by remember(config) { mutableStateOf(config.maintenanceMode) }
    var maintenanceMessage by remember(config) { mutableStateOf(config.maintenanceMessage) }
    var registrationOpen by remember(config) { mutableStateOf(config.registrationOpen) }

    var notifTitle by remember { mutableStateOf("") }
    var notifMsg by remember { mutableStateOf("") }
    var notifType by remember { mutableStateOf("normal") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Dashboard") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            ScrollableTabRow(selectedTabIndex = selectedTab, modifier = Modifier.fillMaxWidth()) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Users (${users.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Number Requests (${requests.size})") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Broadcast") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Config") })
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (selectedTab) {
                0 -> {
                    LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                        items(users) { u ->
                            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = RoundedCornerShape(12.dp)) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(u.name, fontWeight = FontWeight.Bold)
                                    Text("@${u.username} • ${u.phone}", style = MaterialTheme.typography.bodySmall)
                                    Text("Status: ${u.status}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { viewModel.updateUserStatus(u.uid, "active") },
                                            enabled = u.status != "active",
                                            shape = RoundedCornerShape(8.dp)
                                        ) { Text("Active") }
                                        OutlinedButton(
                                            onClick = { viewModel.updateUserStatus(u.uid, "disabled") },
                                            enabled = u.status != "disabled",
                                            shape = RoundedCornerShape(8.dp)
                                        ) { Text("Disable") }
                                        OutlinedButton(
                                            onClick = { viewModel.updateUserStatus(u.uid, "blocked") },
                                            enabled = u.status != "blocked",
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                        ) { Text("Block") }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (requests.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No pending number change requests")
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                            items(requests) { req ->
                                Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = RoundedCornerShape(12.dp)) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("User: ${req.name}", fontWeight = FontWeight.Bold)
                                        Text("Old Phone: ${req.oldPhone}")
                                        Text("New Phone: ${req.newPhone}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    viewModel.handleNumberRequest(req.requestId, true, req.uid, req.newPhone)
                                                    Toast.makeText(context, "Approved", Toast.LENGTH_SHORT).show()
                                                },
                                                shape = RoundedCornerShape(8.dp)
                                            ) { Text("Approve") }
                                            OutlinedButton(
                                                onClick = {
                                                    viewModel.handleNumberRequest(req.requestId, false, req.uid, req.newPhone)
                                                    Toast.makeText(context, "Rejected", Toast.LENGTH_SHORT).show()
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                            ) { Text("Reject") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        Text("Broadcast Notification", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = notifTitle,
                            onValueChange = { notifTitle = it },
                            label = { Text("Title") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = notifMsg,
                            onValueChange = { notifMsg = it },
                            label = { Text("Message") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            maxLines = 3
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                if (notifTitle.isBlank() || notifMsg.isBlank()) {
                                    Toast.makeText(context, "Enter title and message", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                viewModel.broadcastNotification(notifTitle, notifMsg, notifType)
                                Toast.makeText(context, "Broadcast sent!", Toast.LENGTH_SHORT).show()
                                notifTitle = ""
                                notifMsg = ""
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Send Broadcast")
                        }
                    }
                }
                3 -> {
                    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        Text("App Remote Config", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = appName,
                            onValueChange = { appName = it },
                            label = { Text("App Name") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = maintenanceMessage,
                            onValueChange = { maintenanceMessage = it },
                            label = { Text("Maintenance Message") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Maintenance Mode")
                            Switch(checked = maintenanceMode, onCheckedChange = { maintenanceMode = it })
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Registration Open")
                            Switch(checked = registrationOpen, onCheckedChange = { registrationOpen = it })
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = {
                                val newCfg = config.copy(
                                    appName = appName,
                                    maintenanceMode = maintenanceMode,
                                    maintenanceMessage = maintenanceMessage,
                                    registrationOpen = registrationOpen
                                )
                                viewModel.updateAppConfig(newCfg)
                                Toast.makeText(context, "Config saved!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save Configuration")
                        }
                    }
                }
            }
        }
    }
}
