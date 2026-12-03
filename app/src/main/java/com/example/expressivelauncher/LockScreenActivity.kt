package com.example.expressivelauncher

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.example.expressivelauncher.data.LockScreenOptions
import com.example.expressivelauncher.data.LockUnlockStyle
import com.example.expressivelauncher.data.Permissions
import com.example.expressivelauncher.ui.Fx
import com.example.expressivelauncher.ui.LocalFx
import com.example.expressivelauncher.ui.LocalHaptics
import com.example.expressivelauncher.ui.LocalHostView
import com.example.expressivelauncher.ui.LocalSettings
import com.example.expressivelauncher.ui.components.Haptics
import com.example.expressivelauncher.ui.components.LauncherToastHost
import com.example.expressivelauncher.ui.home.LauncherLockScreen
import com.example.expressivelauncher.ui.theme.LauncherTheme
import com.example.expressivelauncher.ui.theme.LauncherThemes
import com.example.expressivelauncher.ui.theme.LocalThemeSpec

/** Separate task so dismissing the lock screen reveals the app that was open. */
internal class LockScreenActivity : ComponentActivity() {
    private val store get() = (application as LauncherApp).settings
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    private val haptics by lazy { Haptics(this) { store.state.value } }
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var authenticating by mutableStateOf(false)
    private var editingMode by mutableStateOf(false)
    private var preArmed = false
    private var observingUnlock = false
    private val checkUnlockedAfterWake = Runnable {
        if (!editingMode && getSystemService(PowerManager::class.java).isInteractive && !keyguard.isKeyguardLocked) {
            finishAndRemoveTask()
        }
    }
    private val unlocked = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Если пользователь в редакторе экрана блокировки открыл галерею (и ради неё разблокировал телефон),
            // НЕ закрываем экран блокировки, чтобы выбор фото успешно применился.
            if (!editingMode) finishAndRemoveTask()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
        preArmed = intent?.getBooleanExtra(EXTRA_PREARM, false) == true
        val screenOff = !getSystemService(PowerManager::class.java).isInteractive
        if (!canShow(this, store.state.value.lockScreen) || (!keyguard.isKeyguardLocked && !(preArmed && screenOff))) {
            finishAndRemoveTask()
            return
        }
        setShowWhenLocked(true)
        isVisible = true
        com.example.expressivelauncher.data.BadgeListenerService.ensureBound(this)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        ContextCompat.registerReceiver(
            this, unlocked, IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        observingUnlock = true
        setContent {
            val raw by store.state.collectAsState()
            val spec = LauncherThemes.of(raw.style)
            val settings = spec.effective(raw, android.animation.ValueAnimator.areAnimatorsEnabled())
            val lite = spec.lite || (raw.liteOnPowerSave && getSystemService(PowerManager::class.java).isPowerSaveMode)
            val fx = Fx(lite = lite, blur = settings.blurBackground && !lite)
            LaunchedEffect(raw.lockScreen.enabled, raw.lockScreen.unlockStyle) {
                if (!canShow(this@LockScreenActivity, raw.lockScreen)) finishAndRemoveTask()
            }
            LauncherTheme(settings, fx, spec) {
                CompositionLocalProvider(
                    LocalSettings provides settings,
                    LocalThemeSpec provides spec,
                    LocalFx provides fx,
                    LocalHostView provides window.decorView,
                    LocalHaptics provides haptics,
                ) {
                    LauncherLockScreen(
                        settings.lockScreen,
                        Modifier.fillMaxSize(),
                        onUnlock = ::authenticate,
                        authenticating = authenticating,
                        onUpdateOptions = { transform ->
                            store.update { it.copy(lockScreen = transform(it.lockScreen)) }
                        },
                        onEditingChange = { editingMode = it },
                    )
                    LauncherToastHost()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        preArmed = intent.getBooleanExtra(EXTRA_PREARM, false)
        setShowWhenLocked(true)
        com.example.expressivelauncher.data.BadgeListenerService.ensureBound(this)
    }

    override fun onResume() {
        super.onResume()
        isVisible = true
        mainHandler.removeCallbacks(checkUnlockedAfterWake)
        com.example.expressivelauncher.data.BadgeListenerService.ensureBound(this)
        val interactive = getSystemService(PowerManager::class.java).isInteractive
        if (!editingMode && interactive && !keyguard.isKeyguardLocked) {
            if (preArmed) {
                // Короткая пауза на случай, если Keyguard ещё фиксирует блокировку в первые миллисекунды пробуждения
                preArmed = false
                mainHandler.postDelayed(checkUnlockedAfterWake, 220L)
            } else {
                finishAndRemoveTask()
            }
        }
    }

    override fun onPause() {
        isVisible = false
        mainHandler.removeCallbacks(checkUnlockedAfterWake)
        super.onPause()
    }

    override fun onDestroy() {
        isVisible = false
        mainHandler.removeCallbacks(checkUnlockedAfterWake)
        if (observingUnlock) unregisterReceiver(unlocked)
        super.onDestroy()
    }

    private fun authenticate() {
        if (authenticating) return
        if (!keyguard.isKeyguardLocked) {
            finishAndRemoveTask()
            return
        }
        authenticating = true
        keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() { finishAndRemoveTask() }
            override fun onDismissCancelled() { authenticating = false }
            override fun onDismissError() {
                setShowWhenLocked(false)
                finishAndRemoveTask()
            }
        })
    }

    companion object {
        const val EXTRA_PREARM = "prearm"
        @Volatile
        var isVisible: Boolean = false

        fun canShow(context: Context, options: LockScreenOptions): Boolean =
            options.enabled && options.unlockStyle != LockUnlockStyle.SYSTEM && Permissions.isDefaultHome(context)
    }
}
