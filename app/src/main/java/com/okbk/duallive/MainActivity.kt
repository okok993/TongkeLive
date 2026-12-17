package com.okbk.duallive

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: LiveViewModel
    private var isInPipMode = false
    private var enteringPip = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel = ViewModelProvider(this)[LiveViewModel::class.java]
        setContent {
            DualLiveTheme {
                DualLiveApp(viewModel, onEnterPip = { enterPip() })
            }
        }
    }

    private fun enterPip() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || isInPipMode) return
        try {
            enteringPip = true
            val builder = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setSeamlessResizeEnabled(true)
                builder.setAutoEnterEnabled(false)
            }
            enterPictureInPictureMode(builder.build())
        } catch (_: Exception) {
            enteringPip = false
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
        enteringPip = false
        if (::viewModel.isInitialized) viewModel.setPipMode(isInPictureInPictureMode)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (::viewModel.isInitialized && !enteringPip && !isInPipMode) viewModel.pauseAll()
    }

    override fun onStop() {
        super.onStop()
        if (::viewModel.isInitialized && !isInPipMode && !enteringPip && !isChangingConfigurations) viewModel.pauseAll()
    }
}
