package com.tgdrive.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tgdrive.app.telegram.AuthState
import com.tgdrive.app.telegram.StorageState
import com.tgdrive.app.transfer.FileCategory
import com.tgdrive.app.transfer.FileOpener
import com.tgdrive.app.transfer.LibraryFilter
import com.tgdrive.app.transfer.LibraryItem
import com.tgdrive.app.transfer.SortBy
import com.tgdrive.app.ui.ConnectedCard
import com.tgdrive.app.ui.LibraryHeader
import com.tgdrive.app.ui.LibraryRow
import com.tgdrive.app.ui.LoginCard
import com.tgdrive.app.ui.UploadsCard
import com.tgdrive.app.ui.theme.TGDriveTheme
import com.tgdrive.app.update.UpdateCard
import com.tgdrive.app.update.UpdateViewModel
import java.text.DateFormat

class MainActivity : ComponentActivity() {
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 13+ asks before an app may show the "transfer in progress" notification.
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val versionName = packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
        val app = application as TgDriveApp
        val telegram = app.telegram
        val uploads = app.uploads
        val library = app.library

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

                    // Look for a new version each time the app is opened.
                    LaunchedEffect(Unit) { updates.check() }
                    // Read the channel as soon as it is ready.
                    val storageReady = storage is StorageState.Ready
                    LaunchedEffect(storageReady) { if (storageReady) library.refresh() }

                    var categoryIndex by rememberSaveable { mutableIntStateOf(0) }
                    var sortIndex by rememberSaveable { mutableIntStateOf(0) }
                    var query by rememberSaveable { mutableStateOf("") }
                    val category = FileCategory.entries[categoryIndex]
                    val sort = SortBy.entries[sortIndex]
                    val visible = remember(libraryItems, category, query, sort) {
                        LibraryFilter.apply(libraryItems, category, query, sort)
                    }
                    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

                    // "Save to phone": the system asks where to put the file.
                    var pendingSave by remember { mutableStateOf<LibraryItem?>(null) }
                    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
                        val item = pendingSave
                        pendingSave = null
                        if (uri != null && item != null) library.saveTo(item, uri)
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .imePadding(),
                        contentPadding = PaddingValues(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        item { Text("TG Drive", style = MaterialTheme.typography.headlineLarge) }
                        item { Text("Version $versionName", style = MaterialTheme.typography.bodyMedium) }
                        item {
                            UpdateCard(
                                state = updateState,
                                onCheck = updates::check,
                                onInstall = updates::install,
                            )
                        }
                        item {
                            if (auth is AuthState.Ready) {
                                ConnectedCard(
                                    userName = userName,
                                    storage = storage,
                                    error = error,
                                    onCreateStorage = telegram::createStorageChannel,
                                    onLogout = telegram::logOut,
                                )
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
                        }
                        if (storageReady) {
                            item {
                                UploadsCard(
                                    items = uploadItems,
                                    onPicked = uploads::enqueue,
                                    onClearFinished = uploads::clearFinished,
                                )
                            }
                            item {
                                LibraryHeader(
                                    shown = visible.size,
                                    total = libraryItems.size,
                                    loading = libraryLoading,
                                    notice = libraryNotice,
                                    category = category,
                                    onCategory = { categoryIndex = it.ordinal },
                                    query = query,
                                    onQuery = { query = it },
                                    sort = sort,
                                    onNextSort = { sortIndex = (sortIndex + 1) % SortBy.entries.size },
                                    onRefresh = library::refresh,
                                )
                            }
                            items(visible, key = { it.messageId }) { file ->
                                LibraryRow(
                                    item = file,
                                    dateFormat = dateFormat,
                                    onDownload = library::download,
                                    onCancel = library::cancelDownload,
                                    onOpen = { f -> FileOpener.open(context, f)?.let(library::setNotice) },
                                    onSave = { f ->
                                        pendingSave = f
                                        saver.launch(f.name)
                                    },
                                    onRemoveCopy = library::removeFromPhone,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
