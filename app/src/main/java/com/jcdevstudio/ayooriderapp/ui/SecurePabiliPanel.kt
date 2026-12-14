package com.jcdevstudio.ayooriderapp.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.jcdevstudio.ayooriderapp.R
import com.jcdevstudio.ayooriderapp.core.network.RiderApiClient
import com.jcdevstudio.ayooriderapp.core.network.RiderApiException
import com.jcdevstudio.ayooriderapp.ui.theme.AyooTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

internal fun securePabiliDevice(context:Context):String {
    val prefs=context.getSharedPreferences("secure_pabili",Context.MODE_PRIVATE)
    val id=prefs.getString("installation",null)?:java.util.UUID.randomUUID().toString().also {prefs.edit().putString("installation",it).commit()}
    return java.security.MessageDigest.getInstance("SHA-256").digest(id.toByteArray()).joinToString(""){"%02x".format(it.toInt() and 255)}
}

internal enum class SecurePabiliSection { PAYMENT, PROOF }

internal fun JSONObject.hasShoppingPhoto(kind: String): Boolean {
    val proofs = optJSONArray("proofs") ?: return false
    return (0 until proofs.length()).any { index ->
        val photo = proofs.optJSONObject(index) ?: return@any false
        photo.optString("kind") == kind && photo.optString("state") in listOf("uploaded", "reviewed")
    }
}

@Composable
internal fun SecurePabiliPanel(
    token: String,
    orderId: Long,
    shopping: JSONObject,
    device: String,
    section: SecurePabiliSection = SecurePabiliSection.PAYMENT,
    onRefresh: () -> Unit,
    onPrepareTotal: (String, () -> Unit) -> Unit = { _, ready -> ready() },
    onPrepareCashTotal: (String, () -> Unit) -> Unit = { _, ready -> ready() },
    preparingTotal: Boolean = false
) {
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    var busy by remember {mutableStateOf(false)};var message by remember {mutableStateOf("")}
    var scanning by remember {mutableStateOf(false)};var authorization by remember {mutableStateOf<JSONObject?>(null)}
    // Keep the QR in memory for the current scan only.
    var scanReview by remember { mutableStateOf<JSONObject?>(null) }
    var pendingVerifiedQr by remember { mutableStateOf<String?>(null) }
    var cashConfirmOpen by rememberSaveable(orderId) { mutableStateOf(false) }
    val cashRequestKey = rememberSaveable(orderId) { java.util.UUID.randomUUID().toString() }
    val testMode = shopping.optBoolean("sandbox") || shopping.optBoolean("simulated") || shopping.optBoolean("catalog_test")
    val showCompanyQr = testMode || shopping.optJSONObject("store_payment_sources")?.optBoolean("company_qr_live") == true
    fun prepareScan(total: String) {
        val prepare = if (testMode) onPrepareTotal else onPrepareCashTotal
        prepare(total) { scanning = true }
    }
    var proof by remember {mutableStateOf<JSONObject?>(null)}
    var captureFile by remember {mutableStateOf<java.io.File?>(null)}
    var readingPhoto by remember { mutableStateOf(false) }
    fun send(action:String,body:JSONObject=JSONObject(),done:(JSONObject)->Unit={}) {
        if(busy)return;busy=true;scope.launch {
            runCatching {RiderApiClient.securePurchase(token,orderId,body.put("action",action).put("device_hash",device))}
                .onSuccess {busy=false;done(it);onRefresh()}
                .onFailure {
                    busy=false
                    message=securePabiliMessage(it.message)
                    // Confirm may have created an attempt before its response failed.
                    if(action=="confirm")onRefresh()
                }
        }
    }
    val capture=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) {saved ->
        val challenge=proof;val file=captureFile;proof=null;captureFile=null
        if(saved&&challenge!=null&&file!=null)scope.launch {
            readingPhoto = true
            runCatching {kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){try{require(file.length() in 1..6000000){"Photo exceeds 6 MB. Capture a smaller photo or request review."};android.util.Base64.encodeToString(file.readBytes(),android.util.Base64.NO_WRAP)}finally{file.delete()}}}
                .onSuccess {send("proof_upload",JSONObject().put("kind",challenge.getString("kind")).put("challenge",challenge.getString("challenge")).put("source","camera").put("image_base64",it))}
                .onFailure {message=it.message?:"Unable to read camera photo."}
            readingPhoto = false
        }else {file?.delete();message=""}
    }
    var cameraGranted by remember {mutableStateOf(ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)}
    var startScanAfterPermission by remember {mutableStateOf(false)}
    var requestedScanTotal by remember {mutableStateOf("")}
    var scanPayCents by remember(orderId) {mutableStateOf<Long?>(null)}
    val deliveryStage = shopping.optString("state") == "purchase_completed"
    val proofKind = if (deliveryStage) "dropoff_package" else "receipt"
    fun startPhoto() {
        send("proof_challenge", JSONObject().put("kind", proofKind)) { challenge ->
            runCatching {
                val dir = java.io.File(context.cacheDir, "model2_capture").apply { mkdirs() }
                val file = java.io.File.createTempFile("proof-", ".jpg", dir)
                proof = challenge
                captureFile = file
                capture.launch(androidx.core.content.FileProvider.getUriForFile(
                    context, context.packageName + ".fileprovider", file
                ))
            }.onFailure {
                captureFile?.delete()
                captureFile = null
                proof = null
                message = "Couldn’t open the camera. Try again."
            }
        }
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        cameraGranted=granted
        if(granted&&startScanAfterPermission){
            startScanAfterPermission=false
            prepareScan(requestedScanTotal)
        }else if(granted && section==SecurePabiliSection.PROOF){
            startPhoto()
        }else if(!granted){
            startScanAfterPermission=false
            scanPayCents=null
            message="Allow camera access in Settings."
        }
    }
    val panelModifier = if (section == SecurePabiliSection.PAYMENT) {
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
    } else {
        Modifier.fillMaxWidth()
    }
    Column(panelModifier,verticalArrangement=Arrangement.spacedBy(10.dp)) {
    val payment=shopping.optJSONObject("payment")
    if(section==SecurePabiliSection.PAYMENT) {
        val pricing=shopping.optJSONObject("pricing")
        val cashier=shopping.optJSONObject("cashier_total")
        val savedItemsCents=(pricing?.optLong("actual_cents")?.takeIf{it>0}
            ?:cashier?.optLong("amount_cents")?.takeIf{it>0}
            ?:payment?.optLong("amount_cents")?.takeIf{it>0}
            ?:0L)
        var total by remember(savedItemsCents) { mutableStateOf(if(savedItemsCents>0)String.format(java.util.Locale.US, "%.2f", savedItemsCents / 100.0) else "") }
        val enteredCents=(total.toDoubleOrNull()?.times(100))?.let{kotlin.math.round(it).toLong()}?.takeIf{it>0}?:0L
        fun payReviewedQr(qr:String,approvedCents:Long) {
            pendingVerifiedQr=null;scanReview=null;message=""
            onPrepareTotal(total){
                send("authorize",JSONObject()
                    .put("qr_string",qr)
                    .put("merchant_confirmed",true)){authorizationResult->
                    if(authorizationResult.optLong("amount_cents")!=approvedCents){
                        authorization=null
                        message="Amount changed. No payment sent. Refresh the cashier total."
                    }else{
                        send("confirm",JSONObject()
                            .put("authorization_id",authorizationResult.getString("authorization_id"))
                            .put("authorization_token",authorizationResult.getString("authorization_token"))){
                            authorization=null
                            message=""
                        }
                    }
                }
            }
        }
        val state=payment?.optString("status")?:"not_started"
        val processing=state in listOf("queued","submitting","pending")
        val latestRefresh by rememberUpdatedState(onRefresh)
        val lifecycle=LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle,token,orderId,state) {
            if(!processing&&state!="unknown_status")return@LaunchedEffect
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var interval=if(state=="unknown_status")15000L else 1000L
                var action=when {
                    state=="queued" -> "status"
                    testMode -> "refresh"
                    else -> "reconcile"
                }
                while(true) {
                    delay(interval)
                    interval=(interval*2).coerceAtMost(15000L)
                    if(busy)continue
                    val result=try {
                        RiderApiClient.securePurchase(token,orderId,JSONObject().put("action",action))
                    } catch(cancelled:kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch(error:RiderApiException) {
                        // Older servers reconcile a submitted transfer through refresh.
                        // Queued attempts always use status, which cannot submit them.
                        if(action=="reconcile"&&error.message=="Unknown purchase action.")action="refresh"
                        continue
                    } catch(_:Exception) {
                        continue
                    }
                    val updated=result.optJSONObject("payment")?.optString("status")
                    if(!updated.isNullOrBlank()&&updated!=state){
                        message=""
                        latestRefresh()
                        return@repeatOnLifecycle
                    }
                }
            }
        }
        val canChoosePayment = payment==null || state in listOf("failed","blocked")
        if(payment!=null)AyooPaymentStatusCard(state,payment.optLong("amount_cents"))
        val cashAvailable = shopping.optBoolean("cash_advance_enabled")
        val purchaseFloat = shopping.optJSONObject("purchase_float")
        val floatAccount = purchaseFloat?.optJSONObject("account")
        val floatAvailable = showCompanyQr && state in listOf("failed", "blocked") &&
            purchaseFloat?.optBoolean("enabled") == true && floatAccount?.optString("status") == "active"
        val actionsEnabled = !busy && !preparingTotal && enteredCents > 0
        if (canChoosePayment && !scanning && !cashConfirmOpen && scanReview == null && authorization == null) {
            OutlinedTextField(
                value = total,
                onValueChange = { total = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("Store total") },
                prefix = { Text("₱ ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                enabled = !busy && !preparingTotal,
                modifier = Modifier.fillMaxWidth()
            )
            if (testMode) {
                Text("TEST payment only", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StorePaymentOption(
                    label = "Cash",
                    icon = R.drawable.ic_store_cash,
                    enabled = !busy && !preparingTotal && (cashAvailable && enteredCents > 0 || floatAvailable),
                    onClick = { cashConfirmOpen = true },
                    modifier = Modifier.weight(1f)
                )
                StorePaymentOption(
                    label = "Scan to pay",
                    icon = R.drawable.ic_store_qr_scan,
                    enabled = actionsEnabled && showCompanyQr,
                    onClick = {
                        scanPayCents = if (testMode) null else enteredCents
                        scanReview = null
                        pendingVerifiedQr = null
                        authorization = null
                        message = ""
                        if (cameraGranted) {
                            prepareScan(total)
                        } else {
                            requestedScanTotal = total
                            startScanAfterPermission = true
                            permission.launch(Manifest.permission.CAMERA)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            if (!showCompanyQr) Text("QR payment unavailable", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!cashAvailable && !floatAvailable) Text("Cash recording unavailable", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if(scanning)SecureQrCamera(enteredCents,testMode,onCode={qr->
            scanning=false
            val approvedScanAmount=scanPayCents
            scanPayCents=null
            if (testMode) {
                // Preserve isolated TEST fixture behavior, never real transfers.
                send("authorize",JSONObject().put("qr_string",qr)){a->
                    if(a.optLong("amount_cents")!=enteredCents){authorization=null;message="TEST amount mismatch."}
                    else if(a.optBoolean("sandbox")||a.optBoolean("simulated"))
                        send("confirm",JSONObject().put("authorization_id",a.getString("authorization_id")).put("authorization_token",a.getString("authorization_token"))){
                            authorization=null;message="TEST payment complete · no real funds sent."
                        }
                    else authorization=a
                }
            } else {
                send("inspect_qr",JSONObject().put("qr_string",qr)){review->
                    val permitted=review.optBoolean("payment_allowed")
                    if(permitted&&review.optBoolean("personal_recipient_verified")
                        &&approvedScanAmount!=null&&approvedScanAmount==enteredCents
                        &&review.optLong("cashier_amount_cents")==approvedScanAmount){
                        payReviewedQr(qr,approvedScanAmount)
                    }else{
                        scanReview=review
                        pendingVerifiedQr=if(permitted)qr else null
                        message=""
                    }
                }
            }
        },onClose={scanning=false;scanPayCents=null})
        scanReview?.let {review->
            ElevatedCard(shape=RoundedCornerShape(12.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    val canPay = review.optBoolean("payment_allowed") && pendingVerifiedQr != null
                    if (canPay) {
                        Text(
                            review.optString("recipient_label").ifBlank { "Store recipient" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text("Store receives ${securePeso(enteredCents)}", style = MaterialTheme.typography.bodyLarge)
                        Text("Confirm the recipient with the cashier.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("Unable to pay this QR", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    if(canPay){
                        Button(enabled=!busy&&!preparingTotal,onClick={
                            val qr=pendingVerifiedQr?:return@Button
                            payReviewedQr(qr,enteredCents)
                        },modifier=Modifier.fillMaxWidth()){
                            Text("Pay ${securePeso(enteredCents)}")
                        }
                    } else {
                        Text(secureQrReviewMessage(review.optString("reason")),fontSize=14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick={scanReview=null;pendingVerifiedQr=null},modifier=Modifier.align(Alignment.End)){Text("Dismiss")}
                }
            }
        }
        authorization?.let {a ->
            AyooAuthorizationCard(a,busy,onConfirm={send("confirm",JSONObject().put("authorization_id",a.getString("authorization_id")).put("authorization_token",a.getString("authorization_token"))){authorization=null}},onCancel={authorization=null})
        }
        if(state=="queued"||state=="unknown_status")OutlinedButton(enabled=!busy,onClick={send(if(state=="queued"||testMode)"refresh" else "reconcile"){result->
            val verified=result.optJSONObject("payment")?.optString("status") ?: result.optString("status")
            message=when(verified){
                "succeeded" -> "Provider-confirmed payment: STORE PAID."
                "failed" -> "Payment failed. Do not resend without checking Finance records."
                "unknown_status" -> "Payment still needs reconciliation. Do not send again."
                else -> "Payment still processing or not confirmed. Do not send again."
            }
        }},modifier=Modifier.fillMaxWidth()){Text(if(state=="queued")"Resume payment" else "Refresh status")}
        if (cashConfirmOpen && canChoosePayment) {
            OutlinedCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Cash payment", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (cashAvailable) {
                        Text(if (testMode) "TEST only. Do not pay a real store." else "Already paid ${securePeso(enteredCents)} with your own cash?")
                        Text("Keep the store receipt.", style = MaterialTheme.typography.bodySmall)
                        Button(
                            enabled = actionsEnabled,
                            onClick = {
                                cashConfirmOpen = false
                                message = ""
                                onPrepareCashTotal(total) {
                                    send("rider_cash_paid", JSONObject().put("request_key", cashRequestKey)) {
                                        message = "Cash recorded. Take photos of the receipt and items."
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = MaterialTheme.shapes.medium
                        ) { Text("Record cash payment") }
                    }
                    if (floatAvailable) {
                        OutlinedButton(
                            enabled = !busy && !preparingTotal,
                            onClick = {
                                cashConfirmOpen = false
                                send("purchase_float", JSONObject().put("request_key", java.util.UUID.randomUUID().toString()))
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = MaterialTheme.shapes.medium
                        ) { Text("Use Purchase Float · ${securePeso(floatAccount?.optLong("balance_cents") ?: 0L)}") }
                    }
                    TextButton(onClick = { cashConfirmOpen = false }, modifier = Modifier.align(Alignment.End)) {
                        Text("Cancel")
                    }
                }
            }
        }
    } else if(section==SecurePabiliSection.PROOF&&payment?.optString("status") in listOf("succeeded","cash_declared")){
        ShoppingPhotoCard(
            label = if (deliveryStage) "Drop-off photo" else "Receipt photo",
            saved = shopping.hasShoppingPhoto(proofKind),
            enabled = !busy && !preparingTotal && !readingPhoto && captureFile == null,
            onClick = {
                message = ""
                if (!cameraGranted) {
                    permission.launch(Manifest.permission.CAMERA)
                } else {
                    startPhoto()
                }
            }
        )
    } else if(section==SecurePabiliSection.PROOF) {
        Text("Confirm store payment first.")
    }
    if(busy || readingPhoto)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(message.isNotBlank())Text(message)
    }
}

@Composable
private fun ShoppingPhotoCard(label: String, saved: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val theme = MaterialTheme.colorScheme
    val colors = AyooTheme.colors
    OutlinedCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = if (saved) "Retake photo" else "Take photo", onClick = onClick)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (saved) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = colors.success, modifier = Modifier.size(16.dp))
                        Text("Photo saved", color = colors.success, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Surface(
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                color = if (enabled) theme.secondaryContainer else colors.disabledBackground,
                contentColor = if (enabled) theme.onSecondaryContainer else colors.disabledForeground
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_ayoo_camera), contentDescription = null, modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}

private fun secureQrReviewMessage(reason: String): String = when (reason) {
    "personal_gcash_account_not_bound" -> "This personal GCash QR needs AYOO verification."
    "verified_recipient_not_eligible_for_pilot" -> "QR payments are unavailable for this recipient."
    "qrph_merchant_or_verified_personal_required", "merchant_qr_required_personal_qr_rejected" ->
        "Scan a merchant QR Ph or an AYOO-verified Personal GCash QR."
    "store_approval_required" -> "QR payments are unavailable for this store."
    "cashier_or_dynamic_amount_mismatch" -> "QR amount must match the store total."
    "payment_already_attempted_hold" -> "Check the previous payment before trying again."
    "outgoing_provider_not_authorized" -> "AYOO QR payments are unavailable right now."
    else -> "Payment needs AYOO review."
}

private fun securePabiliMessage(raw:String?):String {
    val message=raw?:"Connection unavailable. Refresh status before retrying payment."
    if(message.startsWith("encryption_key_missing"))return "Secure TEST payment setup is incomplete. Ask AYOO Admin to finish the test setup."
    return message.substringAfter(": ").replace('_',' ')
}

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@Composable
private fun SecureQrCamera(amountCents:Long,testMode:Boolean,onCode:(String)->Unit,onClose:()->Unit) {
    val context=LocalContext.current;val owner=LocalLifecycleOwner.current
    val previewView=remember {PreviewView(context)}
    val scanner=remember {BarcodeScanning.getClient(BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build())}
    val executor=remember {java.util.concurrent.Executors.newSingleThreadExecutor()}
    var camera by remember {mutableStateOf<androidx.camera.core.Camera?>(null)};var torch by remember {mutableStateOf(false)}
    var error by remember {mutableStateOf("")};val delivered=remember {java.util.concurrent.atomic.AtomicBoolean(false)}
    val providerFuture=remember {ProcessCameraProvider.getInstance(context)}
    DisposableEffect(Unit){
        val preview=Preview.Builder().build().apply {setSurfaceProvider(previewView.surfaceProvider)}
        val analysis=ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        analysis.setAnalyzer(executor){proxy->
            val image=proxy.image
            if(image==null||delivered.get())proxy.close() else scanner.process(InputImage.fromMediaImage(image,proxy.imageInfo.rotationDegrees))
                .addOnSuccessListener {codes->codes.firstOrNull()?.rawValue?.let {if(delivered.compareAndSet(false,true))onCode(it)}}
                .addOnCompleteListener {proxy.close()}
        }
        providerFuture.addListener({if(!delivered.get())runCatching {camera=providerFuture.get().bindToLifecycle(owner,CameraSelector.DEFAULT_BACK_CAMERA,preview,analysis)}.onFailure {error="Camera unavailable. Close and request review."}},ContextCompat.getMainExecutor(context))
        onDispose {delivered.set(true);analysis.clearAnalyzer();if(providerFuture.isDone)runCatching {providerFuture.get().unbind(preview,analysis)};scanner.close();executor.shutdown()}
    }
    LaunchedEffect(Unit){delay(60000);onClose()}
    Surface(
        modifier=Modifier.fillMaxWidth(),
        shape=RoundedCornerShape(24.dp),
        color=Color(0xFF11121C),
        shadowElevation=10.dp
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(330.dp).clip(RoundedCornerShape(topStart=24.dp,topEnd=24.dp))) {
                AndroidView(factory={previewView},modifier=Modifier.fillMaxSize())
                QrFinderOverlay()
                Surface(
                    modifier=Modifier.align(Alignment.TopCenter).padding(top=14.dp),
                    shape=CircleShape,
                    color=Color.Black.copy(alpha=.70f)
                ) { Text(if (testMode) "Scan TEST QR" else "Scan to pay ${securePeso(amountCents)}",Modifier.padding(horizontal=14.dp,vertical=7.dp),color=Color.White,fontSize = 14.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp) }
            }
            if(error.isNotBlank())Text(error,Modifier.padding(horizontal=16.dp,vertical=8.dp),color=MaterialTheme.colorScheme.error)
            Row(Modifier.fillMaxWidth().padding(12.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick={torch=!torch;camera?.cameraControl?.enableTorch(torch)},modifier=Modifier.weight(1f),colors=ButtonDefaults.outlinedButtonColors(contentColor=Color.White)){Text(if(torch)"Flashlight on" else "Flashlight")}
                Button(onClick=onClose,modifier=Modifier.weight(1f),colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF303149),contentColor=Color.White)){Text("Cancel")}
            }
        }
    }
}

@Composable
private fun StorePaymentOption(
    label: String,
    icon: Int,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = if (enabled) colors.secondaryContainer else colors.surface,
        contentColor = if (enabled) colors.onSecondaryContainer else colors.onSurfaceVariant,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            Modifier.heightIn(min = 104.dp).padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
        ) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(30.dp))
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
private fun AyooPaymentStatusCard(state:String,amountCents:Long) {
    val label=when(state){
        "queued" -> "Awaiting submission"
        "submitting","pending" -> "Confirming with PayMongo…"
        "unknown_status" -> "Payment needs review"
        "succeeded" -> "Store paid"
        else -> state.replace('_',' ')
    }
    ElevatedCard(shape=RoundedCornerShape(12.dp)) {Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically) {Column(Modifier.weight(1f)){Text("Payment status",style=MaterialTheme.typography.labelLarge);Text(label,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)};if(amountCents>0)Text(securePeso(amountCents),fontWeight=FontWeight.Bold)}}
}

@Composable
private fun AyooAuthorizationCard(a:JSONObject,busy:Boolean,onConfirm:()->Unit,onCancel:()->Unit) {
    ElevatedCard(shape=RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text(a.optString("recipient_label").ifBlank { "Store recipient" }, style = MaterialTheme.typography.titleMedium)
            Text(securePeso(a.optLong("amount_cents")), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Button(enabled=!busy,onClick=onConfirm,modifier=Modifier.fillMaxWidth().height(52.dp),shape=RoundedCornerShape(14.dp)){Text(if(a.optBoolean("sandbox")||a.optBoolean("simulated"))"Confirm TEST payment" else "Confirm store payment",fontWeight=FontWeight.Bold)}
            TextButton(onClick=onCancel,modifier=Modifier.align(Alignment.CenterHorizontally)){Text("Scan a different QR")}
        }
    }
}

@Composable
private fun QrFinderOverlay() {
    Canvas(Modifier.fillMaxSize()) {
        val side=size.minDimension*.62f
        val left=(size.width-side)/2f
        // Keep the target in the upper camera area so riders naturally align
        // the phone's rear lens with the merchant QR instead of aiming low.
        val top=(size.height*.12f).coerceAtMost(size.height-side-8.dp.toPx())
        val right=left+side
        val bottom=top+side
        val shade=Color.Black.copy(alpha=.42f)
        drawRect(shade,topLeft=androidx.compose.ui.geometry.Offset.Zero,size=androidx.compose.ui.geometry.Size(size.width,top))
        drawRect(shade,topLeft=androidx.compose.ui.geometry.Offset(0f,bottom),size=androidx.compose.ui.geometry.Size(size.width,size.height-bottom))
        drawRect(shade,topLeft=androidx.compose.ui.geometry.Offset(0f,top),size=androidx.compose.ui.geometry.Size(left,side))
        drawRect(shade,topLeft=androidx.compose.ui.geometry.Offset(right,top),size=androidx.compose.ui.geometry.Size(size.width-right,side))
        val color=Color(0xFFF0A4F1);val stroke=4.dp.toPx();val corner=30.dp.toPx()
        fun line(x1:Float,y1:Float,x2:Float,y2:Float)=drawLine(color,androidx.compose.ui.geometry.Offset(x1,y1),androidx.compose.ui.geometry.Offset(x2,y2),stroke,StrokeCap.Round)
        line(left,top,left+corner,top);line(left,top,left,top+corner)
        line(right,top,right-corner,top);line(right,top,right,top+corner)
        line(left,bottom,left+corner,bottom);line(left,bottom,left,bottom-corner)
        line(right,bottom,right-corner,bottom);line(right,bottom,right,bottom-corner)
    }
}

private fun securePeso(cents:Long)="₱%,.2f".format(cents/100.0)
