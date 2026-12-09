package com.kiwii.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kiwii.browser.ui.KiWiiViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountScreen(
    viewModel: KiWiiViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val accountState by viewModel.accountState.collectAsState()
    val statusMsg by viewModel.authStatusMessage.collectAsState()
    var showQuickDemoDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Google Account & Quick Login") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ElevatedCard(shape = MaterialTheme.shapes.large) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("One-Tap Google Sign-In", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Add your Google account using Android Credential Manager so you can sign in to KiWii and websites without typing your email and password every time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { viewModel.signInWithGoogle(context) }) {
                                Icon(Icons.Rounded.Login, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Continue with Google")
                            }
                            OutlinedButton(onClick = { showQuickDemoDialog = true }) {
                                Text("Local Profile")
                            }
                        }
                        statusMsg?.let { msg ->
                            Text(
                                msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item {
                ElevatedCard(shape = MaterialTheme.shapes.large) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Auto-Login & Passkey Preferences", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Quick-fill Google email on login pages")
                            Switch(
                                checked = accountState.quickGoogleLoginOnWebsites,
                                onCheckedChange = { viewModel.updateAccountPreferences(quickGoogleLogin = it) }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Enable Passwordless Passkey Prompt")
                            Switch(
                                checked = accountState.passwordlessPasskeyPrompt,
                                onCheckedChange = { viewModel.updateAccountPreferences(passkeyPrompt = it) }
                            )
                        }
                    }
                }
            }

            if (accountState.accounts.isNotEmpty()) {
                item {
                    Text("Connected Google Accounts", style = MaterialTheme.typography.titleMedium)
                }
                items(accountState.accounts, key = { it.id }) { acc ->
                    val isActive = acc.id == accountState.activeAccount?.id
                    ElevatedCard(
                        onClick = { viewModel.switchGoogleAccount(acc.id) },
                        shape = MaterialTheme.shapes.large
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    acc.displayName.firstOrNull()?.uppercase() ?: "G",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(acc.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(acc.email, style = MaterialTheme.typography.bodySmall)
                            }
                            if (isActive) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Active", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { viewModel.removeGoogleAccount(acc.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQuickDemoDialog) {
        var email by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickDemoDialog = false },
            title = { Text("Add Local Quick-Fill Google Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") })
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Google Email") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (email.contains("@")) {
                        viewModel.addDemoGoogleAccount(email.trim(), name.ifBlank { email.substringBefore("@") })
                        showQuickDemoDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showQuickDemoDialog = false }) { Text("Cancel") } }
        )
    }
}
