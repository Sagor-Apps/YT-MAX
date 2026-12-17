package com.example

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.prefs.SettingsDataStore
import com.example.domain.model.AppSettings
import com.example.player.PlaybackController
import com.example.ui.navigation.YtMaxApp
import com.example.ui.theme.YtMaxTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var playbackController: PlaybackController

    @Inject
    lateinit var settingsDataStore: SettingsDataStore

    private val deepLinkFlow = MutableStateFlow<Uri?>(null)
    private var latestSettings: AppSettings = AppSettings()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkFlow.value = intent?.data

        setContent {
            val settings by settingsDataStore.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            latestSettings = settings
            val deepLinkUri by deepLinkFlow.collectAsStateWithLifecycle()

            YtMaxTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor
            ) {
                YtMaxApp(
                    playbackController = playbackController,
                    deepLinkUri = deepLinkUri,
                    onDeepLinkConsumed = { deepLinkFlow.value = null },
                    onEnterPip = { enterPipIfPossible() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.data != null) {
            deepLinkFlow.value = intent.data
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val state = playbackController.uiState.value
        if (state.hasActiveVideo && state.isExpanded && latestSettings.pipEnabled && state.isPlaying && !state.isAudioOnly) {
            enterPipIfPossible()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        playbackController.setInPipMode(isInPictureInPictureMode)
    }

    override fun onStart() {
        super.onStart()
        playbackController.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        playbackController.onAppBackgrounded()
    }

    private fun enterPipIfPossible() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && latestSettings.pipEnabled) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }
}
