package com.tgdrive.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import android.os.SystemClock
import android.view.WindowManager
import com.tgdrive.app.security.AppLock
import com.tgdrive.app.security.LockLogic
import com.tgdrive.app.ui.LockScreen
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import com.tgdrive.app.ui.OverviewScreen
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tgdrive.app.playback.MediaPlayerScreen
import com.tgdrive.app.playback.MediaRequest
import com.tgdrive.app.telegram.AuthState
import com.tgdrive.app.telegram.StorageState
import com.tgdrive.app.transfer.Categories
import com.tgdrive.app.transfer.FileCategory
import com.tgdrive.app.transfer.FileOpener
import com.tgdrive.app.transfer.LibraryFilter
import com.tgdrive.app.transfer.LibraryItem
import com.tgdrive.app.transfer.SortBy
import androidx.compose.ui.graphics.vector.ImageVector
import com.tgdrive.app.transfer.LibraryStats
import com.tgdrive.app.transfer.UserLists
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.tgdrive.app.transfer.TransferSummary
import com.tgdrive.app.ui.FileActions
import com.tgdrive.app.ui.FilesScreen
import com.tgdrive.app.ui.HomeScreen
import com.tgdrive.app.ui.PhotoViewer
import com.tgdrive.app.ui.SettingsScreen
import com.tgdrive.app.ui.SetupScreen
import com.tgdrive.app.ui.TransfersScreen
import com.tgdrive.app.ui.rememberFilePicker
import com.tgdrive.app.ui.theme.TGDriveTheme
import com.tgdrive.app.ui.theme.ThemeMode
import com.tgdrive.app.ui.theme.ThemePrefs
import com.tgdrive.app.ui.theme.isDark
import com.tgdrive.app.update.UpdateViewModel
import android.graphics.Color as AndroidColor
import java.text.DateFormat

/** What is open on top of the file list, if anything. */
private sealed interface Viewer {
    data class Photos(val ids: List<Long>, val start: Int) : Viewer
    data class Media(val request: MediaRequest) : Viewer
}

class MainActivity : FragmentActivity() {
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private lateinit var appLock: AppLock
    private var leftAt: Long? = null
    private var locked by mutableStateOf(false)

    override fun onStop() {
        super.onStop()
        if (!locked) leftAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        if (appLock.settings.pinSet && !locked &&
            LockLogic.shouldLock(leftAt, SystemClock.elapsedRealtime(), appLock.settings.delay.millis)
        ) {
            locked = true
        }
        leftAt = null
    }

    private fun applyScreenshotBlock(block: Boolean) {
        if (block) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private fun biometricReady(): Boolean =
        BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS

    private fun askBiometric(onSuccess: () -> Unit) {
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock TG Drive")
            .setNegativeButtonText("Use PIN")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .build()
        prompt.authenticate(info)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appLock = AppLock(applicationContext)
        locked = appLock.settings.pinSet
        applyScreenshotBlock(appLock.settings.blockScreenshots)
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

        val themePrefs = ThemePrefs(this)
        val lists = UserLists(applicationContext)

        setContent {
            var themeMode by remember { mutableStateOf(themePrefs.load()) }
            TGDriveTheme(themeMode) {
                val dark = isDark(themeMode)
                // Keep the status and navigation bar icons readable on whichever theme is showing.
                DisposableEffect(dark) {
                    val style = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { dark }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                    onDispose { }
                }
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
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
                    val storageChatId = (storage as? StorageState.Ready)?.chatId
                    var shownChatId by remember { mutableStateOf<Long?>(null) }
                    LaunchedEffect(storageChatId) {
                        if (storageChatId != null) {
                            // First time: just read. A different place was picked: forget the old list first.
                            if (shownChatId != null && shownChatId != storageChatId) library.switchChat() else library.refresh()
                            shownChatId = storageChatId
                        }
                    }
                    val avatarPath by telegram.avatarPath.collectAsState()
                    val storageChoices by telegram.choices.collectAsState()
                    val choicesLoading by telegram.choicesLoading.collectAsState()

                    var tab by rememberSaveable { mutableIntStateOf(0) }
                    var categoryIndex by rememberSaveable { mutableIntStateOf(0) }
                    var sortIndex by rememberSaveable { mutableIntStateOf(0) }
                    var query by rememberSaveable { mutableStateOf("") }
                    val category = FileCategory.entries[categoryIndex]
                    val sort = SortBy.entries[sortIndex]
                    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
                    var recentOnly by rememberSaveable { mutableStateOf(false) }
                    val favorites = lists.favorites
                    val recents = lists.recents
                    val visible = remember(libraryItems, category, query, sort, favoritesOnly, recentOnly, favorites, recents) {
                        LibraryFilter.apply(
                            libraryItems,
                            category,
                            query,
                            sort,
                            favorites = if (favoritesOnly) favorites else null,
                            recents = if (recentOnly) recents else null,
                        )
                    }
                    val stats = remember(libraryItems) { LibraryStats.compute(libraryItems) }
                    val recent = remember(libraryItems) { libraryItems.sortedByDescending { it.dateSeconds }.take(10) }
                    var gridView by rememberSaveable { mutableStateOf(true) }
                    val transfers = remember(uploadItems, libraryItems) { TransferSummary.of(uploadItems, libraryItems) }
                    val dateFormat = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
                    val itemsById = remember(libraryItems) { libraryItems.associateBy { it.messageId } }
                    var viewer by remember { mutableStateOf<Viewer?>(null) }
                    BackHandler(enabled = viewer != null) { viewer = null }
                    BackHandler(enabled = viewer == null && storageReady && tab != 0) { tab = 0 }

                    // "Save to phone": the system asks where to put the file.
                    var pendingDelete by remember { mutableStateOf<LibraryItem?>(null) }
                    var pendingSave by remember { mutableStateOf<LibraryItem?>(null) }
                    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
                        val item = pendingSave
                        pendingSave = null
                        if (uri != null && item != null) library.saveTo(item, uri)
                    }
                    val chooseFiles = rememberFilePicker(uploads::enqueue)

                    // Opening a file depends on its kind: photos and media open inside the app.
                    val openFile: (LibraryItem) -> Unit = { f ->
                        lists.noteOpened(f.messageId)
                        when (Categories.of(f.name, f.mimeType)) {
                            FileCategory.PHOTOS -> {
                                val ids = visibleOrAll(visible, libraryItems)
                                    .filter { Categories.of(it.name, it.mimeType) == FileCategory.PHOTOS }
                                    .map { it.messageId }
                                viewer = Viewer.Photos(ids, ids.indexOf(f.messageId).coerceAtLeast(0))
                            }
                            FileCategory.VIDEOS ->
                                viewer = Viewer.Media(MediaRequest(f.messageId, listOf(f.messageId), true))
                            FileCategory.AUDIO -> {
                                // Songs already on the phone, in the order shown, play one after another.
                                val queue = visibleOrAll(visible, libraryItems)
                                    .filter { Categories.of(it.name, it.mimeType) == FileCategory.AUDIO && it.localPath != null }
                                    .map { it.messageId }
                                viewer = Viewer.Media(
                                    MediaRequest(f.messageId, queue.ifEmpty { listOf(f.messageId) }, false),
                                )
                            }
                            else -> FileOpener.open(context, f)?.let(library::setNotice)
                        }
                    }
                    val actions = FileActions(
                        onDownload = library::download,
                        onCancel = library::cancelDownload,
                        onOpen = openFile,
                        onSave = { f ->
                            pendingSave = f
                            saver.launch(f.name)
                        },
                        onRemoveCopy = library::removeFromPhone,
                        onToggleFavorite = { lists.toggleFavorite(it.messageId) },
                        onDelete = { pendingDelete = it },
                        favorites = favorites,
                    )

                    Box(modifier = Modifier.fillMaxSize()) {
                        if (auth !is AuthState.Ready || storage !is StorageState.Ready) {
                            SetupScreen(
                                auth = auth,
                                storage = storage,
                                error = error,
                                onSaveCredentials = telegram::saveCredentials,
                                onPhone = telegram::submitPhone,
                                onCode = telegram::submitCode,
                                onPassword = telegram::submitPassword,
                                onChangeCredentials = telegram::changeCredentials,
                                onCreateStorage = telegram::createStorageChannel,
                                onLogout = telegram::logOut,
                            )
                        } else {
                            val channelTitle = (storage as StorageState.Ready).title
                            Scaffold(
                                containerColor = MaterialTheme.colorScheme.background,
                                bottomBar = {
                                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                                        val itemColors = NavigationBarItemDefaults.colors(
                                            selectedTextColor = MaterialTheme.colorScheme.tertiary,
                                            indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                        )
                                        Tabs.forEachIndexed { index, t ->
                                            NavigationBarItem(
                                                selected = tab == index,
                                                onClick = { tab = index },
                                                colors = itemColors,
                                                icon = {
                                                    if (index == 3 && transfers.active > 0) {
                                                        BadgedBox(badge = { Badge { Text("${transfers.active}") } }) {
                                                            Icon(t.icon, contentDescription = null)
                                                        }
                                                    } else {
                                                        Icon(t.icon, contentDescription = null)
                                                    }
                                                },
                                                label = { Text(t.label) },
                                            )
                                        }
                                    }
                                },
                            ) { padding ->
                                when (tab) {
                                    0 -> HomeScreen(
                                        userName = userName,
                                        avatarPath = avatarPath,
                                        channelTitle = channelTitle,
                                        selectedChatId = storageChatId ?: 0L,
                                        choices = storageChoices,
                                        choicesLoading = choicesLoading,
                                        onLoadChoices = telegram::loadChoices,
                                        onSelectStorage = telegram::selectStorage,
                                        stats = stats,
                                        loading = libraryLoading,
                                        notice = libraryNotice,
                                        transfers = transfers,
                                        updateState = updateState,
                                        onCheckUpdate = updates::check,
                                        onInstallUpdate = updates::install,
                                        onUpload = chooseFiles,
                                        onRefresh = library::refresh,
                                        onOpenCategory = { c ->
                                            categoryIndex = c.ordinal
                                            query = ""
                                            tab = 2
                                        },
                                        onOpenTransfers = { tab = 3 },
                                        onOpenFiles = {
                                            categoryIndex = 0
                                            query = ""
                                            tab = 2
                                        },
                                        contentPadding = padding,
                                    )
                                    1 -> OverviewScreen(
                                        stats = stats,
                                        recent = recent,
                                        dateFormat = dateFormat,
                                        onItem = { f ->
                                            if (f.localPath != null || Categories.of(f.name, f.mimeType) == FileCategory.PHOTOS) {
                                                openFile(f)
                                            } else {
                                                library.download(f)
                                                tab = 3
                                            }
                                        },
                                        onOpenCategory = { c ->
                                            categoryIndex = c.ordinal
                                            query = ""
                                            tab = 2
                                        },
                                        onOpenFiles = {
                                            categoryIndex = 0
                                            query = ""
                                            tab = 2
                                        },
                                        contentPadding = padding,
                                    )
                                    2 -> FilesScreen(
                                        visible = visible,
                                        total = libraryItems.size,
                                        channelTitle = channelTitle,
                                        gridView = gridView,
                                        onToggleView = { gridView = !gridView },
                                        loading = libraryLoading,
                                        notice = libraryNotice,
                                        category = category,
                                        onCategory = { categoryIndex = it.ordinal },
                                        query = query,
                                        onQuery = { query = it },
                                        sort = sort,
                                        onNextSort = { sortIndex = (sortIndex + 1) % SortBy.entries.size },
                                        favoritesOnly = favoritesOnly,
                                        onFavoritesOnly = { favoritesOnly = it },
                                        recentOnly = recentOnly,
                                        onRecentOnly = { recentOnly = it },
                                        dateFormat = dateFormat,
                                        actions = actions,
                                        contentPadding = padding,
                                    )
                                    3 -> TransfersScreen(
                                        uploads = uploadItems,
                                        downloads = libraryItems.filter { it.progress != null },
                                        onChooseFiles = chooseFiles,
                                        onClearFinished = uploads::clearFinished,
                                        onCancelDownload = library::cancelDownload,
                                        contentPadding = padding,
                                    )
                                    else -> SettingsScreen(
                                        userName = userName,
                                        channelTitle = channelTitle,
                                        versionName = versionName,
                                        themeMode = themeMode,
                                        onThemeMode = { themeMode = it; themePrefs.save(it) },
                                        updateState = updateState,
                                        onCheckUpdate = updates::check,
                                        onInstallUpdate = updates::install,
                                        onLogout = telegram::logOut,
                                        appLock = appLock,
                                        biometricAvailable = biometricReady(),
                                        onBlockScreenshots = { on ->
                                            appLock.setBlockScreenshots(on)
                                            applyScreenshotBlock(on)
                                        },
                                        contentPadding = padding,
                                    )
                                }
                            }
                        }

                        when (val v = viewer) {
                            is Viewer.Photos -> PhotoViewer(
                                ids = v.ids,
                                startIndex = v.start,
                                itemsById = itemsById,
                                onDownload = library::download,
                                onClose = { viewer = null },
                            )
                            is Viewer.Media -> MediaPlayerScreen(
                                request = v.request,
                                itemsById = itemsById,
                                onClose = { viewer = null },
                            )
                            null -> Unit
                        }

                        pendingDelete?.let { target ->
                            AlertDialog(
                                onDismissRequest = { pendingDelete = null },
                                title = { Text("Delete this file?") },
                                text = {
                                    Text(
                                        "\"${target.name}\" will be removed from your Telegram channel and from this phone. " +
                                            "This cannot be undone.",
                                    )
                                },
                                confirmButton = {
                                    TextButton(onClick = { pendingDelete = null; library.delete(target) }) {
                                        Text("Delete", color = MaterialTheme.colorScheme.error)
                                    }
                                },
                                dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Keep it") } },
                            )
                        }

                        if (locked) {
                            LockScreen(
                                appLock = appLock,
                                biometricReady = biometricReady(),
                                onUnlocked = { locked = false },
                                onAskBiometric = { askBiometric { locked = false } },
                            )
                            // Back must not reveal the app behind the lock.
                            BackHandler { moveTaskToBack(true) }
                        }
                    }
                }
            }
        }
    }
}

private class Tab(val label: String, val icon: ImageVector)

private val Tabs = listOf(
    Tab("Home", Icons.Filled.Home),
    Tab("Overview", Icons.Filled.PieChart),
    Tab("Files", Icons.Filled.Folder),
    Tab("Transfers", Icons.Filled.SwapVert),
    Tab("Settings", Icons.Filled.Settings),
)

/** Photo and song queues follow the list the person is looking at; from Home that is the whole library. */
private fun visibleOrAll(visible: List<LibraryItem>, all: List<LibraryItem>): List<LibraryItem> =
    if (visible.isEmpty()) all else visible
