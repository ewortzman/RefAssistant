package com.refassistant.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.horologist.annotations.ExperimentalHorologistApi
import com.google.android.horologist.compose.ambient.AmbientAware
import com.refassistant.app.ui.navigation.RootPager
import com.refassistant.app.ui.theme.RefAssistantTheme
import com.refassistant.app.util.Haptics
import com.refassistant.app.viewmodel.ClockEffect
import com.refassistant.app.viewmodel.MatchViewModel

class MainActivity : ComponentActivity() {

    private var viewModelRef: MatchViewModel? = null

    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        viewModelRef?.noteInteraction()
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchGenericMotionEvent(ev: android.view.MotionEvent): Boolean {
        viewModelRef?.noteInteraction()
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        viewModelRef?.noteInteraction()
        return super.dispatchKeyEvent(event)
    }

    @OptIn(ExperimentalHorologistApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        setContent {
            RefAssistantTheme {
                val viewModel: MatchViewModel = viewModel(
                    factory = MatchViewModel.factory(application)
                )
                viewModelRef = viewModel
                val context = LocalContext.current
                val dimmed by viewModel.dimmed.collectAsState()
                val settings by viewModel.settings.collectAsState()

                // Drop screen brightness while dimmed; restore system default otherwise.
                LaunchedEffect(dimmed, settings.dimBrightnessPercent) {
                    val attrs = window.attributes
                    attrs.screenBrightness = if (dimmed) settings.dimBrightnessPercent / 100f
                        else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    window.attributes = attrs
                }

                // Keep the screen on only while a clock is running; otherwise let it sleep
                // (ambient mode / system timeout) to save battery.
                LaunchedEffect(viewModel) {
                    viewModel.clockRunning.collect { running ->
                        if (running) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                LaunchedEffect(viewModel) {
                    viewModel.effects.collect { effect ->
                        if (!settings.hapticsEnabled) return@collect
                        when (effect) {
                            ClockEffect.Expired -> Haptics.expired(context)
                            ClockEffect.Defaulted -> Haptics.defaulted(context)
                            ClockEffect.LastBoutReached -> Haptics.rolloverWarning(context)
                            is ClockEffect.Undone -> Haptics.tick(context)
                        }
                    }
                }

                AmbientAware { ambientStateUpdate ->
                    val isAmbient = ambientStateUpdate.ambientState is
                            com.google.android.horologist.compose.ambient.AmbientState.Ambient
                    RootPager(
                        viewModel = viewModel,
                        onExit = { finishAndRemoveTask() },
                        isAmbient = isAmbient
                    )
                }
            }
        }
    }
}
