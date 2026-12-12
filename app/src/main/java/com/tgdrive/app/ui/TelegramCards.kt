package com.tgdrive.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.tgdrive.app.telegram.ApiCredentials
import com.tgdrive.app.telegram.ApiCredentialsParser
import com.tgdrive.app.telegram.AuthState
import com.tgdrive.app.telegram.StorageState

@Composable
fun LoginCard(
    auth: AuthState,
    error: String?,
    onSaveCredentials: (ApiCredentials) -> Unit,
    onPhone: (String) -> Unit,
    onCode: (String) -> Unit,
    onPassword: (String) -> Unit,
    onChangeCredentials: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Connect Telegram", style = MaterialTheme.typography.titleMedium)
            var localError by remember { mutableStateOf<String?>(null) }

            when (auth) {
                AuthState.Starting -> {
                    Text("Starting...")
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                AuthState.LoggingOut -> {
                    Text("Logging out...")
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                AuthState.NeedCredentials -> {
                    var idText by remember { mutableStateOf("") }
                    var hashText by remember { mutableStateOf("") }
                    Text("Enter the api_id and api_hash from my.telegram.org. They stay encrypted on this phone only.")
                    OutlinedTextField(
                        value = idText,
                        onValueChange = { idText = it; localError = null },
                        label = { Text("api_id") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = hashText,
                        onValueChange = { hashText = it; localError = null },
                        label = { Text("api_hash") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(onClick = {
                        val parsed = ApiCredentialsParser.parse(idText, hashText)
                        if (parsed == null) {
                            localError = "api_id must be a number and api_hash must be 32 letters/digits (0-9, a-f)."
                        } else {
                            onSaveCredentials(parsed)
                        }
                    }) { Text("Save and continue") }
                }
                AuthState.WaitPhone -> {
                    var phone by remember { mutableStateOf("") }
                    Text("Enter your Telegram phone number with the country code.")
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone number") },
                        placeholder = { Text("+8801XXXXXXXXX") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(onClick = { onPhone(phone) }) { Text("Send code") }
                    TextButton(onClick = onChangeCredentials) { Text("Change API credentials") }
                }
                AuthState.WaitCode -> {
                    var code by remember { mutableStateOf("") }
                    Text("Telegram sent you a login code. Look in your Telegram app (on another device if this is the only one) or SMS.")
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("Login code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(onClick = { onCode(code) }) { Text("Confirm") }
                    TextButton(onClick = onChangeCredentials) { Text("Start over") }
                }
                is AuthState.WaitPassword -> {
                    var password by remember { mutableStateOf("") }
                    Text("Your account has a 2-step verification password.")
                    if (auth.hint.isNotBlank()) Text("Hint: ${auth.hint}")
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("2-step password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(onClick = { onPassword(password) }) { Text("Confirm") }
                }
                is AuthState.Unsupported -> {
                    Text("Telegram asked for a login step this version cannot handle yet (${auth.what}).")
                    OutlinedButton(onClick = onChangeCredentials) { Text("Start over") }
                }
                AuthState.Ready -> Unit
            }

            val shown = localError ?: error
            if (shown != null) {
                Text(shown, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun ConnectedCard(
    userName: String?,
    storage: StorageState,
    error: String?,
    onCreateStorage: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Telegram connected", style = MaterialTheme.typography.titleMedium)
            Text("Signed in as ${userName ?: "..."}.")
            when (storage) {
                StorageState.Unknown -> Text("Checking your storage channel...")
                StorageState.NotCreated -> {
                    Text("Your private storage channel does not exist yet. It will be a Telegram channel with no public link, created in your account.")
                    Button(onClick = onCreateStorage) { Text("Create storage channel") }
                }
                StorageState.Creating -> {
                    Text("Creating the channel...")
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                is StorageState.Ready -> Text("Storage channel ready: ${storage.title}")
            }
            if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = onLogout) { Text("Log out") }
        }
    }
}
