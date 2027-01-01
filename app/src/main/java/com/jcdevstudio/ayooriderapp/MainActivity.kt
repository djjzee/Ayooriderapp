package com.jcdevstudio.ayooriderapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.jcdevstudio.ayooriderapp.ui.AyooRiderApp
import com.jcdevstudio.ayooriderapp.ui.theme.AyooThemeMode
import com.jcdevstudio.ayooriderapp.ui.theme.AyooriderappTheme
import com.jcdevstudio.ayooriderapp.core.notification.RiderPush
import com.jcdevstudio.ayooriderapp.core.notification.ExpressOffers
import com.jcdevstudio.ayooriderapp.core.notification.RiderPushRoute

class MainActivity : ComponentActivity() {
    private val notificationPermission=registerForActivityResult(ActivityResultContracts.RequestPermission()){RiderPush.scheduleRegistration(this)}
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.jcdevstudio.ayooriderapp.calling.CallApi.watch(this)
        RiderPush.initialize(this,intent.getStringExtra("rider_notification_id"))
        if (savedInstanceState == null) openExpress(intent)
        if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        enableEdgeToEdge()
        setContent {
            val preferences = remember { getSharedPreferences("ayoo_rider_preferences", MODE_PRIVATE) }
            var themeMode by remember {
                val saved = preferences.getString("theme_mode", null)
                val initial = if (saved != null) {
                    AyooThemeMode.fromStorage(saved)
                } else if (preferences.contains("dark_mode")) {
                    if (preferences.getBoolean("dark_mode", false)) AyooThemeMode.DARK else AyooThemeMode.LIGHT
                } else {
                    AyooThemeMode.DARK
                }
                mutableStateOf(initial)
            }
            val systemDark = isSystemInDarkTheme()
            val resolvedDarkMode = when (themeMode) {
                AyooThemeMode.LIGHT -> false
                AyooThemeMode.DARK -> true
                AyooThemeMode.SYSTEM -> systemDark
            }
            AyooriderappTheme(themeMode = themeMode) {
                AyooRiderApp(
                    themeMode = themeMode,
                    darkMode = resolvedDarkMode,
                    onThemeModeChanged = { mode ->
                        themeMode = mode
                        preferences.edit()
                            .putString("theme_mode", mode.storageValue)
                            .remove("dark_mode")
                            .apply()
                    }
                )
            }
        }
    }

    private fun openExpress(intent: Intent) {
        if (intent.action == ExpressOffers.OPEN_RIDE) {
            RiderPush.pendingRoute.value = RiderPushRoute(0L, "RIDE", "ride_jobs", "", "")
        } else if (intent.action == ExpressOffers.OPEN) {
            RiderPush.pendingRoute.value = RiderPushRoute(0L, "EXPRESS", "express_jobs", "", "")
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openExpress(intent)
        intent.getStringExtra("rider_notification_id")?.toLongOrNull()?.let { RiderPush.open(this,it) }
    }
}
