package com.jcdevstudio.ayooriderapp.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.webkit.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.jcdevstudio.ayooriderapp.core.config.AppEnvironment

/** Provider-owned card fields stay in this isolated view. No AYOO tokens or JS bridge. */
@Composable
internal fun WalletPaymentDialog(url:String,onClose:()->Unit,onReturn:()->Unit) {
    val context=LocalContext.current
    val returned=rememberUpdatedState(onReturn)
    var loading by remember {mutableStateOf(true)}
    var error by remember {mutableStateOf<String?>(null)}
    val web=remember(url) {
        WebView(context).apply {
            settings.javaScriptEnabled=true
            settings.domStorageEnabled=true
            settings.allowFileAccess=false
            settings.allowContentAccess=false
            settings.mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.cacheMode=WebSettings.LOAD_NO_CACHE
            settings.setSupportMultipleWindows(false)
            isSaveEnabled=false
            importantForAutofill=android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            CookieManager.getInstance().setAcceptThirdPartyCookies(this,true)
            webViewClient=object:WebViewClient() {
                override fun shouldOverrideUrlLoading(view:WebView?,request:WebResourceRequest?):Boolean {
                    val uri=request?.url ?: return true
                    if(!request.isForMainFrame)return uri.scheme!="https"
                    val api=Uri.parse(AppEnvironment.apiBaseUrl)
                    val sameHost=uri.host==api.host
                    if((uri.scheme=="ayoo-rider"&&uri.host=="cod-topup") || (sameHost&&(uri.path==api.path.orEmpty().substringBefore("api/v1/")+"wallet/app-return.php" || uri.path?.endsWith("/wallet/rider-cod-return.php")==true))) {
                        returned.value();return true
                    }
                    if(uri.scheme=="https")return false
                    val schemes=setOf("gcash","paymaya","maya","grab","shopee","shopeepay")
                    try {
                        val intent=if(uri.scheme=="intent") Intent.parseUri(uri.toString(),Intent.URI_INTENT_SCHEME).apply {
                            component=null;selector=null;action=Intent.ACTION_VIEW;addCategory(Intent.CATEGORY_BROWSABLE)
                        } else Intent(Intent.ACTION_VIEW,uri)
                        if(intent.data?.scheme !in schemes){error="This payment link is not supported.";return true}
                        // No provider data is logged or saved. Android opens the official app handler.
                        context.startActivity(intent)
                    }catch(_:ActivityNotFoundException){error="Install your e-wallet app, then retry this payment."}
                    catch(_:Exception){error="Unable to open the payment app. Please retry."}
                    return true
                }
                override fun onPageFinished(view:WebView?,url:String?){loading=false}
                override fun onReceivedError(view:WebView?,request:WebResourceRequest?,failure:WebResourceError?){if(request?.isForMainFrame==true){loading=false;error="Payment could not load. Check your connection and retry."}}
            }
            val initial=Uri.parse(url)
            if(paymentAuthorizationUrl(url) && initial.scheme=="https")loadUrl(url)
            else if(paymentAuthorizationUrl(url) && initial.scheme=="gcash")runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,initial)) }.onFailure { loading=false;error="Install GCash to continue this payment." }
            else {loading=false;error="Invalid payment destination."}
        }
    }
    val owner=androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        var paused=false
        val observer=androidx.lifecycle.LifecycleEventObserver { _, event ->
            if(event==androidx.lifecycle.Lifecycle.Event.ON_PAUSE)paused=true
            if(event==androidx.lifecycle.Lifecycle.Event.ON_RESUME && paused){paused=false;returned.value()}
        }
        owner.lifecycle.addObserver(observer);onDispose { owner.lifecycle.removeObserver(observer) }
    }
    DisposableEffect(web){onDispose{web.stopLoading();web.destroy()}}
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false,securePolicy=SecureFlagPolicy.SecureOn)) {
        Surface(Modifier.fillMaxWidth().height((androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp-64).coerceAtLeast(300).dp)) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text("Secure payment",modifier=Modifier.weight(1f),style=MaterialTheme.typography.titleMedium);IconButton(onClick=onClose){Icon(Icons.Filled.Close,"Close payment")}}
                if(loading)LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let {Text(it,Modifier.padding(12.dp),color=MaterialTheme.colorScheme.error);TextButton(onClick={error=null;loading=true;web.reload()}){Text("Retry")}}
                AndroidView(factory={web},modifier=Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}
