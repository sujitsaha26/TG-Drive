package com.tgdrive.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.tgdrive.app.telegram.ApiCredentials
import com.tgdrive.app.telegram.ApiCredentialsParser
import com.tgdrive.app.telegram.AuthState
import com.tgdrive.app.telegram.StorageState

/** Shown until Telegram is connected and the storage channel exists. Walks through the steps one at a time. */
@Composable
fun SetupScreen(
    auth: AuthState,
    storage: StorageState,
    error: String?,
    onSaveCredentials: (ApiCredentials) -> Unit,
    onPhone: (String) -> Unit,
    onCode: (String) -> Unit,
    onPassword: (String) -> Unit,
    onChangeCredentials: () -> Unit,
    onCreateStorage: () -> Unit,
    onLogout: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Spacer(Modifier.height(24.dp))
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(34.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("TG Drive", style = MaterialTheme.typography.displaySmall)
                Text(
                    "Your own cloud, kept in a private Telegram channel.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            val step = when {
                auth == AuthState.NeedCredentials -> 1
                auth == AuthState.WaitPhone -> 2
                auth == AuthState.WaitCode || auth is AuthState.WaitPassword -> 3
                auth == AuthState.Ready -> 4
                else -> 0
            }
            if (step > 0) {
                StepDots(step)
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    var localError by remember { mutableStateOf<String?>(null) }
                    when (auth) {
                        AuthState.Starting -> Busy("Starting")
                        AuthState.LoggingOut -> Busy("Logging out")
                        AuthState.NeedCredentials -> CredentialsStep(
                            onSave = onSaveCredentials,
                            onInvalid = { localError = it },
                            clearError = { localError = null },
                        )
                        AuthState.WaitPhone -> PhoneStep(onPhone, onChangeCredentials)
                        AuthState.WaitCode -> CodeStep(onCode, onChangeCredentials)
                        is AuthState.WaitPassword -> PasswordStep(auth.hint, onPassword)
                        is AuthState.Unsupported -> {
                            Text("Telegram asked for a login step this version cannot handle yet (${auth.what}).")
                            OutlinedButton(onClick = onChangeCredentials) { Text("Start over") }
                        }
                        AuthState.Ready -> ChannelStep(storage, onCreateStorage, onLogout)
                    }
                    val shown = localError ?: error
                    if (shown != null) Text(shown, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun StepDots(step: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 1..4) {
            Box(
                modifier = Modifier
                    .height(6.dp)
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (i <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
    Text(
        when (step) {
            1 -> "Step 1 of 4: Telegram keys"
            2 -> "Step 2 of 4: Phone number"
            3 -> "Step 3 of 4: Confirm it is you"
            else -> "Step 4 of 4: Storage channel"
        },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Busy(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium)
    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
}

@Composable
private fun CredentialsStep(onSave: (ApiCredentials) -> Unit, onInvalid: (String) -> Unit, clearError: () -> Unit) {
    var idText by remember { mutableStateOf("") }
    var hashText by remember { mutableStateOf("") }
    Text("Enter your Telegram keys", style = MaterialTheme.typography.titleLarge)
    Text("Get the api_id and api_hash from my.telegram.org. They stay encrypted on this phone only.")
    OutlinedTextField(
        value = idText,
        onValueChange = { idText = it; clearError() },
        label = { Text("api_id") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = hashText,
        onValueChange = { hashText = it; clearError() },
        label = { Text("api_hash") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        onClick = {
            val parsed = ApiCredentialsParser.parse(idText, hashText)
            if (parsed == null) {
                onInvalid("api_id must be a number and api_hash must be 32 letters/digits (0-9, a-f).")
            } else {
                onSave(parsed)
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Save and continue") }
}

@Composable
private fun PhoneStep(onPhone: (String) -> Unit, onChangeCredentials: () -> Unit) {
    var phone by remember { mutableStateOf("") }
    Text("Your phone number", style = MaterialTheme.typography.titleLarge)
    Text("Use the number of your Telegram account, with the country code.")
    OutlinedTextField(
        value = phone,
        onValueChange = { phone = it },
        label = { Text("Phone number") },
        placeholder = { Text("+8801XXXXXXXXX") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        modifier = Modifier.fillMaxWidth(),
    )
    Button(onClick = { onPhone(phone) }, modifier = Modifier.fillMaxWidth()) { Text("Send code") }
    TextButton(onClick = onChangeCredentials) { Text("Change Telegram keys") }
}

@Composable
private fun CodeStep(onCode: (String) -> Unit, onStartOver: () -> Unit) {
    var code by remember { mutableStateOf("") }
    Text("Enter the login code", style = MaterialTheme.typography.titleLarge)
    Text("Telegram sent a code. Look in your Telegram app (on another device if this is the only one) or in SMS.")
    OutlinedTextField(
        value = code,
        onValueChange = { code = it },
        label = { Text("Login code") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
    Button(onClick = { onCode(code) }, modifier = Modifier.fillMaxWidth()) { Text("Confirm") }
    TextButton(onClick = onStartOver) { Text("Start over") }
}

@Composable
private fun PasswordStep(hint: String, onPassword: (String) -> Unit) {
    var password by remember { mutableStateOf("") }
    Text("2-step password", style = MaterialTheme.typography.titleLarge)
    Text("Your account has a 2-step verification password.")
    if (hint.isNotBlank()) Text("Hint: $hint", color = MaterialTheme.colorScheme.onSurfaceVariant)
    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text("2-step password") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
    Button(onClick = { onPassword(password) }, modifier = Modifier.fillMaxWidth()) { Text("Confirm") }
}

@Composable
private fun ChannelStep(storage: StorageState, onCreate: () -> Unit, onLogout: () -> Unit) {
    Text("Your storage channel", style = MaterialTheme.typography.titleLarge)
    when (storage) {
        StorageState.Unknown -> Busy("Checking your storage channel")
        StorageState.NotCreated -> {
            Text("Your files will live in a private Telegram channel with no public link. It is created in your account.")
            Button(onClick = onCreate, modifier = Modifier.fillMaxWidth()) { Text("Create storage channel") }
        }
        StorageState.Creating -> Busy("Creating the channel")
        is StorageState.Ready -> Text("Ready: ${storage.title}")
    }
    TextButton(onClick = onLogout) { Text("Log out") }
}
