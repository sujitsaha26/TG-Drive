package com.tgdrive.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tgdrive.app.ui.theme.TGDriveTheme
import com.tgdrive.app.update.UpdateCard
import com.tgdrive.app.update.UpdateViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val versionName = packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
        setContent {
            TGDriveTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val updates: UpdateViewModel = viewModel()
                    val updateState by updates.state.collectAsState()
                    // Look for a new version each time the app is opened.
                    LaunchedEffect(Unit) { updates.check() }

                    Column(
                        modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("TG Drive", style = MaterialTheme.typography.headlineLarge)
                        Text("Version $versionName", style = MaterialTheme.typography.bodyMedium)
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
