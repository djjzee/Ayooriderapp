package com.jcdevstudio.ayooriderapp.core.update

import android.app.Activity
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private object UpdateUiSafety {
    val blockers = mutableStateMapOf<Any, Unit>()
}

/** A camera, form, booking action or another sensitive screen owns a temporary lease. */
@Composable
fun DeferAppUpdates(blocked: Boolean) {
    val lease = remember { Any() }
    SideEffect {
        if (blocked) UpdateUiSafety.blockers[lease] = Unit else UpdateUiSafety.blockers.remove(lease)
    }
    DisposableEffect(lease) { onDispose { UpdateUiSafety.blockers.remove(lease) } }
}

/** Native Play updates only. No downloaded executable code or APK self-installer. */
@Composable
fun AyooAppUpdates(screenSafe: Boolean, verifyWorkSafe: suspend () -> Boolean = { true }) {
    val context = LocalContext.current
    val activity = remember(context) {
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<androidx.activity.ComponentActivity>().firstOrNull()
    } ?: return
    val manager = remember(activity) { AppUpdateManagerFactory.create(activity) }
    val preferences = remember { context.getSharedPreferences("ayoo_play_updates", 0) }
    val scope = rememberCoroutineScope()
    val safeScreen = screenSafe && UpdateUiSafety.blockers.isEmpty()
    val currentScreenSafe by rememberUpdatedState(safeScreen)
    val currentVerify by rememberUpdatedState(verifyWorkSafe)
    var resumed by remember { mutableStateOf(activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var resumeGeneration by remember { mutableStateOf(0) }
    var candidate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var status by remember { mutableIntStateOf(InstallStatus.UNKNOWN) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(0L) }
    var workSafe by remember { mutableStateOf(false) }
    var flowRunning by remember { mutableStateOf(false) }
    var declinedInSession by remember { mutableStateOf(false) }
    var actionRunning by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var alive by remember { mutableStateOf(true) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        flowRunning = false
        if (result.resultCode != Activity.RESULT_OK) {
            declinedInSession = true
            error = if (result.resultCode == Activity.RESULT_CANCELED) null else "The update could not start. Please try again."
        }
        refresh++
    }

    DisposableEffect(activity, manager) {
        alive = true
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> { resumed = true; resumeGeneration++ }
                Lifecycle.Event.ON_PAUSE -> { resumed = false; workSafe = false }
                else -> Unit
            }
        }
        val listener = InstallStateUpdatedListener { state ->
            if (alive) {
                if (status != state.installStatus()) refresh++
                status = state.installStatus()
                downloadedBytes = state.bytesDownloaded()
                totalBytes = state.totalBytesToDownload()
                if (status == InstallStatus.FAILED) error = "The download was interrupted. Please try again."
            }
        }
        activity.lifecycle.addObserver(observer)
        manager.registerListener(listener)
        onDispose {
            alive = false
            manager.unregisterListener(listener)
            activity.lifecycle.removeObserver(observer)
        }
    }

    suspend fun fetchInfo(): AppUpdateInfo? = suspendCancellableCoroutine { continuation ->
        try {
            manager.appUpdateInfo.addOnSuccessListener { info ->
                if (continuation.isActive) continuation.resume(info)
            }.addOnFailureListener {
                if (continuation.isActive) continuation.resume(null)
            }
        } catch (_: Exception) {
            if (continuation.isActive) continuation.resume(null)
        }
    }

    suspend fun safeNow(): Boolean {
        // Dialog windows do not have Activity window focus; they must still allow Retry/Restart.
        if (!currentScreenSafe || !resumed) return false
        val verified = try { withTimeoutOrNull(12_000) { currentVerify() } == true }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { false }
        return UpdatePolicy.mayInterrupt(currentScreenSafe && UpdateUiSafety.blockers.isEmpty(), resumed, verified)
    }

    fun startFlow(info: AppUpdateInfo, type: Int) {
        if (flowRunning || actionRunning) return
        // Each AppUpdateInfo is used once; every retry fetches a fresh instance.
        flowRunning = true
        declinedInSession = false
        error = null
        try {
            if (!manager.startUpdateFlowForResult(info, launcher, AppUpdateOptions.newBuilder(type).build())) {
                flowRunning = false
                declinedInSession = true
                error = "The update could not start. Please try again."
            }
        } catch (_: Exception) {
            flowRunning = false
            declinedInSession = true
            error = "The update could not start. Please try again."
        }
    }

    // Check on foreground entry, then periodically while visible. Never blocks startup.
    LaunchedEffect(resumed, resumeGeneration, refresh) {
        if (!resumed) return@LaunchedEffect
        delay(2_000) // Let splash/permission and login-return handling finish first.
        while (resumed) {
            val info = withTimeoutOrNull(15_000) { fetchInfo() }
            if (info != null) {
                candidate = info
                status = info.installStatus()
                downloadedBytes = info.bytesDownloaded()
                totalBytes = info.totalBytesToDownload()
            }
            delay(60_000)
        }
    }

    val info = candidate
    val available = info?.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
    val continuing = info?.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
    val critical = info != null && (UpdatePolicy.critical(info.updatePriority()) || continuing)
    val pending = status == InstallStatus.PENDING || status == InstallStatus.DOWNLOADING || status == InstallStatus.INSTALLING
    val downloaded = status == InstallStatus.DOWNLOADED
    val eligible = info != null && (info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) || info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE))
    val needsAttention = available && eligible || continuing || downloaded || critical && pending

    // Booking safety is revalidated only when an update is actually waiting.
    LaunchedEffect(needsAttention, safeScreen, resumed, refresh) {
        workSafe = false
        if (!needsAttention || !safeScreen || !resumed || flowRunning) return@LaunchedEffect
        while (true) {
            workSafe = safeNow()
            delay(15_000)
        }
    }

    // Google owns the consent screen. A declined normal update is not asked again for 24h.
    LaunchedEffect(info, workSafe, resumed, safeScreen) {
        if (info == null || !workSafe || !safeScreen || !resumed || flowRunning || pending || downloaded) return@LaunchedEffect
        if (!available && !continuing) return@LaunchedEffect
        val key = "prompt_${info.availableVersionCode()}"
        val now = System.currentTimeMillis()
        if (!UpdatePolicy.mayAutoPrompt(now, preferences.getLong(key, 0L), critical, continuing, declinedInSession)) return@LaunchedEffect
        // Critical updates stay on the AYOO required dialog after cancel/failure.
        if (safeNow()) {
            val fresh = withTimeoutOrNull(15_000) { fetchInfo() } ?: return@LaunchedEffect
            if (fresh.updateAvailability() !in setOf(UpdateAvailability.UPDATE_AVAILABLE, UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) || fresh.installStatus() == InstallStatus.DOWNLOADED) {
                candidate = fresh; status = fresh.installStatus(); return@LaunchedEffect
            }
            if (!safeNow()) return@LaunchedEffect
            val type = when {
                critical && fresh.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
                fresh.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
                fresh.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
                else -> return@LaunchedEffect
            }
            preferences.edit().putLong(key, now).apply()
            startFlow(fresh, type)
        }
    }

    val restartKey = "restart_${info?.availableVersionCode() ?: 0}"
    val showRestart = downloaded && (critical || UpdatePolicy.mayPrompt(System.currentTimeMillis(), preferences.getLong(restartKey, 0L)))
    val required = critical && needsAttention
    if (workSafe && safeScreen && resumed && !flowRunning && (required || showRestart)) {
        AlertDialog(
            onDismissRequest = {
                if (!required) { preferences.edit().putLong(restartKey, System.currentTimeMillis()).apply(); refresh++ }
            },
            title = { Text(if (required) "Update required" else "Update ready") },
            text = {
                Column {
                    Text(error ?: when {
                        downloaded -> "The latest AYOO is ready. Restart to finish updating."
                        pending -> "Updating AYOO. Please wait."
                        else -> "Please update AYOO to continue."
                    })
                    if (pending) {
                        if (totalBytes > 0) LinearProgressIndicator(progress = { (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) }, modifier = Modifier.padding(top = 16.dp))
                        else LinearProgressIndicator(modifier = Modifier.padding(top = 16.dp))
                    }
                }
            },
            confirmButton = {
                if (!pending || status == InstallStatus.FAILED) TextButton(enabled = !actionRunning, onClick = {
                    scope.launch {
                        actionRunning = true
                        try {
                            if (!safeNow()) { workSafe = false; return@launch }
                            val fresh = withTimeoutOrNull(15_000) { fetchInfo() }
                            if (fresh == null) { error = "Cannot reach Google Play. Check your connection and retry."; return@launch }
                            candidate = fresh
                            status = fresh.installStatus()
                            if (!safeNow()) { workSafe = false; return@launch }
                            if (status == InstallStatus.DOWNLOADED) {
                                val completed = withTimeoutOrNull(15_000) { suspendCancellableCoroutine<Boolean> { continuation ->
                                    manager.completeUpdate().addOnSuccessListener {
                                        if (continuation.isActive) continuation.resume(true)
                                    }.addOnFailureListener {
                                        if (continuation.isActive) continuation.resume(false)
                                    }
                                } } == true
                                if (completed) status = InstallStatus.INSTALLING
                                else error = "The update could not finish. Please retry."
                            } else {
                                val type = when {
                                    fresh.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) && critical -> AppUpdateType.IMMEDIATE
                                    fresh.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
                                    fresh.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
                                    else -> { error = "Open Google Play to check this update."; return@launch }
                                }
                                actionRunning = false
                                startFlow(fresh, type)
                            }
                        } catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { error = "The update could not finish. Please retry." }
                        finally { actionRunning = false }
                    }
                }) { Text(if (downloaded) "Restart" else "Update now") }
            },
            dismissButton = {
                if (required) TextButton(onClick = { activity.finish() }) { Text("Close app") }
                else TextButton(onClick = { preferences.edit().putLong(restartKey, System.currentTimeMillis()).apply(); refresh++ }) { Text("Later") }
            }
        )
    }
}
