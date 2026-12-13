package com.tgdrive.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tgdrive.app.telegram.AuthState
import com.tgdrive.app.telegram.StorageState
import com.tgdrive.app.ui.ConnectedCard
import com.tgdrive.app.transfer.FileOpener
import com.tgdrive.app.ui.LibraryCard
import com.tgdrive.app.ui.LoginCard
import com.tgdrive.app.ui.UploadsCard
import com.tgdrive.app.ui.theme.TGDriveTheme
import com.tgdrive.app.update.UpdateCard
import com.tgdrive.app.update.UpdateViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val versionName = packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
        val telegram = (application as TgDriveApp).telegram
        val uploads = (application as TgDriveApp).uploads
        val library = (application as TgDriveApp).library
        setContent {
            TGDriveTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val updates: UpdateViewModel = viewModel()
                    val updateState by updates.state.collectAsState()
                    val auth by telegram.auth.collectAsState()
                    val error by telegram.error.collectAsState()
                    val userName by telegram.userName.collectAsState()
                    val storage by telegram.storage.collectAsState()
                    val uploadItems by uploads.items.collectAsState()
                    val libraryItems by library.items.collectAsState()
                    val libraryLoading by library.loading.collectAsState()
                    val libraryNotice by library.notice.collectAsState()
                    val context = LocalContext.current
                    // Read the channel as soon as it is ready.
                    val storageReady = storage is StorageState.Ready
                    LaunchedEffect(storageReady) { if (storageReady) library.refresh() }
                    // Look for a new version each time the app is opened.
                    LaunchedEffect(Unit) { updates.check() }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("TG Drive", style = MaterialTheme.typography.headlineLarge)
                        Text("Version $versionName", style = MaterialTheme.typography.bodyMedium)

                        if (auth is AuthState.Ready) {
                            ConnectedCard(
                                userName = userName,
                                storage = storage,
                                error = error,
                                onCreateStorage = telegram::createStorageChannel,
                                onLogout = telegram::logOut,
                            )
                            if (storage is StorageState.Ready) {
                                UploadsCard(
                                    items = uploadItems,
                                    onPicked = uploads::enqueue,
                                    onClearFinished = uploads::clearFinished,
                                )
                                LibraryCard(
                                    items = libraryItems,
                                    loading = libraryLoading,
                                    notice = libraryNotice,
                                    onRefresh = library::refresh,
                                    onDownload = library::download,
                                    onCancel = library::cancelDownload,
                                    onOpen = { item ->
                                        FileOpener.open(context, item)?.let(library::setNotice)
                                    },
                                    onSave = library::saveTo,
                                    onRemoveCopy = library::removeFromPhone,
                                )
                            }
                        } else {
                            LoginCard(
                                auth = auth,
                                error = error,
                                onSaveCredentials = telegram::saveCredentials,
                                onPhone = telegram::submitPhone,
                                onCode = telegram::submitCode,
                                onPassword = telegram::submitPassword,
                                onChangeCredentials = telegram::changeCredentials,
                            )
                        }

                        UpdateCard(
                            state = updateState,
                            onCheck = updates::check,
                            onInstall = updates::install,
                        )
                    }
                }
            }
        }
    }
}
