package com.tgdrive.app.update

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data object NoRelease : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class NeedsPermission(val info: UpdateInfo) : UpdateState
    data class Downloading(val progress: Float) : UpdateState
    data object Installing : UpdateState
    data class Failed(val message: String) : UpdateState
}

class UpdateViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            InstallStatus.error.collect { message ->
                if (message != null) {
                    _state.value = UpdateState.Failed(message)
                    InstallStatus.error.value = null
                }
            }
        }
    }

    private fun installedVersionCode(): Int {
        val context = getApplication<Application>()
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return PackageInfoCompat.getLongVersionCode(info).toInt()
    }

    fun check() {
        if (_state.value is UpdateState.Checking || _state.value is UpdateState.Downloading) return
        viewModelScope.launch {
            _state.value = UpdateState.Checking
            _state.value = try {
                val latest = withContext(Dispatchers.IO) { UpdateChecker.fetchLatest() }
                when {
                    latest == null -> UpdateState.NoRelease
                    latest.versionCode > installedVersionCode() -> UpdateState.Available(latest)
                    else -> UpdateState.UpToDate
                }
            } catch (e: Exception) {
                UpdateState.Failed("Could not check for updates: ${e.message}")
            }
        }
    }

    fun install(info: UpdateInfo) {
        val context = getApplication<Application>()
        // Android asks the user once to allow this app to install apps.
        if (!context.packageManager.canRequestPackageInstalls()) {
            _state.value = UpdateState.NeedsPermission(info)
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settings)
            return
        }
        viewModelScope.launch {
            try {
                _state.value = UpdateState.Downloading(0f)
                val apk = withContext(Dispatchers.IO) {
                    ApkInstaller.download(context, info) { p -> _state.value = UpdateState.Downloading(p) }
                }
                _state.value = UpdateState.Installing
                ApkInstaller.install(context, apk)
            } catch (e: Exception) {
                _state.value = UpdateState.Failed("Update failed: ${e.message}")
            }
        }
    }
}
