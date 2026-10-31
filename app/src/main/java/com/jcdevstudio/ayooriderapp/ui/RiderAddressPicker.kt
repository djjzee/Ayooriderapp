package com.jcdevstudio.ayooriderapp.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import android.view.MotionEvent
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.jcdevstudio.ayooriderapp.core.config.AppEnvironment
import kotlinx.coroutines.launch
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

// Geoapify autocomplete and MapLibre pin run on our same-origin AYOO website address page.
class AddressBridge(val selected: (String) -> Unit, val current: () -> Unit, val resolved: (String) -> Unit) {
    @JavascriptInterface fun selected(value: String) = selected.invoke(value)
    @JavascriptInterface fun resolved(value: String) = resolved.invoke(value)
    @JavascriptInterface fun currentLocation() = current.invoke()
}

data class RiderPickedAddress(val address: String, val latitude: Double, val longitude: Double)

class RiderAddressWebView(context: Context) : WebView(context) {
    private var pendingConfirmation: CompletableDeferred<RiderPickedAddress>? = null

    suspend fun confirmAddress(): RiderPickedAddress = withContext(Dispatchers.Main.immediate) {
        val pending = CompletableDeferred<RiderPickedAddress>()
        pendingConfirmation = pending
        try {
            evaluateJavascript("window.confirmRiderAddress ? window.confirmRiderAddress() : window.RiderAddress.resolved(JSON.stringify({error:'The map is still loading. Please try again.'}))", null)
            withTimeout(20_000L) { pending.await() }
        } finally {
            if (pendingConfirmation === pending) pendingConfirmation = null
        }
    }

    fun completeAddress(value: String) {
        try {
            val data = JSONObject(value)
            if (data.has("error")) throw IllegalStateException(data.getString("error"))
            val address = data.getString("address")
            val lat = data.getDouble("lat"); val lng = data.getDouble("lng")
            if (address.isBlank() || !lat.isFinite() || !lng.isFinite()) throw IllegalStateException("Choose your address from the suggestions or map.")
            pendingConfirmation?.complete(RiderPickedAddress(address, lat, lng))
        } catch (e: Exception) { pendingConfirmation?.completeExceptionally(e) }
    }
}

@Composable
fun rememberRiderAddressPicker(initialAddress: RiderPickedAddress? = null, onSelected: (String, Double?, Double?) -> Unit): RiderAddressWebView {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val callback = rememberUpdatedState(onSelected)
    val view = remember {
        RiderAddressWebView(context).apply {
            setOnTouchListener { _, event ->
                parent?.requestDisallowInterceptTouchEvent(event.action != MotionEvent.ACTION_UP && event.action != MotionEvent.ACTION_CANCEL)
                false
            }
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    initialAddress?.let { value ->
                        val payload=JSONObject().put("address",value.address).put("lat",value.latitude).put("lng",value.longitude)
                        view?.evaluateJavascript("window.restoreRiderAddress && window.restoreRiderAddress($payload)",null)
                    }
                }
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?) = true
            }
        }
    }
    fun currentLocation() {
        scope.launch {
            try {
                val point = resolveRiderRegistrationLocation(context)
                    ?: throw IllegalStateException("Choose an address or allow Location access.")
                view.evaluateJavascript("window.setRiderLocation(${point.first},${point.second})", null)
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "Unable to get location.", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) currentLocation()
    }
    DisposableEffect(view) {
        view.addJavascriptInterface(AddressBridge({ value ->
            view.post {
                try {
                    val data = JSONObject(value)
                    val lat = if (data.isNull("lat")) null else data.getDouble("lat")
                    val lng = if (data.isNull("lng")) null else data.getDouble("lng")
                    callback.value(data.optString("address"), lat, lng)
                } catch (_: Exception) { callback.value("", null, null) }
            }
        }, {
            view.post {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) currentLocation()
                else permissions.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
        }, { value -> view.post { view.completeAddress(value) } }), "RiderAddress")
        val url = AppEnvironment.apiBaseUrl.substringBefore("api/v1/") + "rider/address.php?draft=rider&v=geoapify-20261101"
        view.loadUrl(url)
        onDispose { view.removeJavascriptInterface("RiderAddress"); view.stopLoading(); view.destroy() }
    }
    return view
}
