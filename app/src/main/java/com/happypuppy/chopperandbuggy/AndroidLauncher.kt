package com.happypuppy.chopperandbuggy

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.happypuppy.chopperandbuggy.sim.SafeAreaInsets
import com.happypuppy.chopperandbuggy.ui.AppBuildInfo

class AndroidLauncher : AndroidApplication() {
    @Volatile
    private var firstFrameRendered: Boolean = false

    @Volatile
    private var cachedSystemReducedMotion: Boolean = false

    @Volatile
    private var cutoutLeftPx: Int = 0

    @Volatile
    private var cutoutTopPx: Int = 0

    @Volatile
    private var cutoutRightPx: Int = 0

    @Volatile
    private var cutoutBottomPx: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        val splashStartMs = SystemClock.uptimeMillis()
        splashScreen.setKeepOnScreenCondition {
            !firstFrameRendered && (SystemClock.uptimeMillis() - splashStartMs) < SPLASH_MAX_HOLD_MS
        }
        super.onCreate(savedInstanceState)
        cachedSystemReducedMotion = readSystemReducedMotion()
        val config = AndroidApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useImmersiveMode = Build.VERSION.SDK_INT < Build.VERSION_CODES.R
        }
        initialize(
            ChopperAndBuggyGdxGame(
                buildInfo = readBuildInfo(),
                onRateApp = { openPlayStore() },
                onFirstFrameRendered = { firstFrameRendered = true },
                onReadSafeAreaInsets = { out: SafeAreaInsets ->
                    out.set(
                        leftPx = cutoutLeftPx.toFloat(),
                        topPx = cutoutTopPx.toFloat(),
                        rightPx = cutoutRightPx.toFloat(),
                        bottomPx = cutoutBottomPx.toFloat(),
                    )
                },
            ),
            config,
        )
        attachDisplayCutoutListener()
        configureEdgeToEdgeSystemBars()
    }

    override fun onResume() {
        super.onResume()
        cachedSystemReducedMotion = readSystemReducedMotion()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            configureEdgeToEdgeSystemBars()
        }
    }

    private fun attachDisplayCutoutListener() {
        window.decorView.setOnApplyWindowInsetsListener { _, insets ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val cutout = insets.getInsets(WindowInsets.Type.displayCutout())
                cutoutLeftPx = cutout.left
                cutoutTopPx = cutout.top
                cutoutRightPx = cutout.right
                cutoutBottomPx = cutout.bottom
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val cutout = insets.displayCutout
                cutoutLeftPx = cutout?.safeInsetLeft ?: 0
                cutoutTopPx = cutout?.safeInsetTop ?: 0
                cutoutRightPx = cutout?.safeInsetRight ?: 0
                cutoutBottomPx = cutout?.safeInsetBottom ?: 0
            }
            insets
        }
        window.decorView.requestApplyInsets()
    }

    private fun configureEdgeToEdgeSystemBars() {
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.R..Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            @Suppress("DEPRECATION")
            window.setDecorFitsSystemWindows(false)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.apply {
                setSystemBarsAppearance(
                    0,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                )
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                )
        }
    }

    private fun openPlayStore() {
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            val marketIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=$packageName"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                startActivity(marketIntent)
            } catch (_: ActivityNotFoundException) {
                openPlayStoreWebFallback()
            } catch (_: SecurityException) {
                openPlayStoreWebFallback()
            }
        }
    }

    private fun openPlayStoreWebFallback() {
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$packageName"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(webIntent)
        } catch (_: ActivityNotFoundException) {
            // No Play Store or browser installed; ignore safely.
        } catch (_: SecurityException) {
            // System blocked external intent; ignore safely.
        }
    }

    private fun readBuildInfo(): AppBuildInfo {
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0)
        }
        val vName = pkgInfo.versionName ?: "1.0.0"
        val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }
        return AppBuildInfo(
            versionName = vName,
            versionCode = vCode,
            systemReducedMotion = cachedSystemReducedMotion,
            systemReducedMotionProvider = { cachedSystemReducedMotion },
        )
    }

    private fun readSystemReducedMotion(): Boolean {
        val animScale = try {
            Settings.Global.getFloat(
                contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f,
            )
        } catch (_: Exception) {
            1.0f
        }
        return animScale == 0f
    }

    companion object {
        private const val SPLASH_MAX_HOLD_MS = 1_200L
    }
}
