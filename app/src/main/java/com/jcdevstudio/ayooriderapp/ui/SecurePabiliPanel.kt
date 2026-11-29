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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.jcdevstudio.ayooriderapp.R
import com.jcdevstudio.ayooriderapp.core.network.RiderApiClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

internal fun securePabiliDevice(context:Context):String {
    val prefs=context.getSharedPreferences("secure_pabili",Context.MODE_PRIVATE)
    val id=prefs.getString("installation",null)?:java.util.UUID.randomUUID().toString().also {prefs.edit().putString("installation",it).commit()}
    return java.security.MessageDigest.getInstance("SHA-256").digest(id.toByteArray()).joinToString(""){"%02x".format(it.toInt() and 255)}
}

internal enum class SecurePabiliSection { PAYMENT, PROOF }

@Composable
internal fun SecurePabiliPanel(token:String,orderId:Long,shopping:JSONObject,device:String,section:SecurePabiliSection=SecurePabiliSection.PAYMENT,onRefresh:()->Unit,onPrepareTotal:(String,()->Unit)->Unit={_,ready->ready()},onPrepareCashTotal:(String,()->Unit)->Unit={_,ready->ready()}) {
    val context=LocalContext.current;val scope=rememberCoroutineScope()
    var busy by remember {mutableStateOf(false)};var message by remember {mutableStateOf("")}
    var scanning by remember {mutableStateOf(false)};var authorization by remember {mutableStateOf<JSONObject?>(null)}
    // Unregistered QR payload is held in RAM only during the user's immediate scan
    // decision. Never persist it, trust the QR display name or submit funds on scan.
    var scanReview by remember {mutableStateOf<JSONObject?>(null)}
    var fundingPreview by remember(orderId) {mutableStateOf<JSONObject?>(null)}
    var previewSource by remember(orderId) {mutableStateOf("")}
    var pendingVerifiedQr by remember {mutableStateOf<String?>(null)}
    var cashConfirmOpen by rememberSaveable(orderId) { mutableStateOf(false) }
    var personalProvider by rememberSaveable(orderId) { mutableStateOf("") }
    var paymentReference by rememberSaveable(orderId) { mutableStateOf("") }
    val cashRequestKey = rememberSaveable(orderId) { java.util.UUID.randomUUID().toString() }
    var proof by remember {mutableStateOf<JSONObject?>(null)}
    var captureFile by remember {mutableStateOf<java.io.File?>(null)}
    fun send(action:String,body:JSONObject=JSONObject(),done:(JSONObject)->Unit={}) {
        if(busy)return;busy=true;scope.launch {
            runCatching {RiderApiClient.securePurchase(token,orderId,body.put("action",action).put("device_hash",device))}
                .onSuccess {busy=false;done(it);onRefresh()}
                .onFailure {busy=false;message=securePabiliMessage(it.message)}
        }
    }
    val capture=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) {saved ->
        val challenge=proof;val file=captureFile;proof=null;captureFile=null
        if(saved&&challenge!=null&&file!=null)scope.launch {
            runCatching {kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){try{require(file.length() in 1..6000000){"Photo exceeds 6 MB. Capture a smaller photo or request review."};android.util.Base64.encodeToString(file.readBytes(),android.util.Base64.NO_WRAP)}finally{file.delete()}}}
                .onSuccess {send("proof_upload",JSONObject().put("kind",challenge.getString("kind")).put("challenge",challenge.getString("challenge")).put("source","camera").put("image_base64",it))}
                .onFailure {message=it.message?:"Unable to read camera photo."}
        }else {file?.delete();message="Photo cancelled. No evidence was submitted."}
    }
    var cameraGranted by remember {mutableStateOf(ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){cameraGranted=it;if(!it)message="Camera permission is required. Ask Admin to review if capture is unavailable."}
    Column(Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
    val payment=shopping.optJSONObject("payment")
    if(section==SecurePabiliSection.PAYMENT) {
        val testMode=shopping.optBoolean("sandbox")||shopping.optBoolean("simulated")||shopping.optBoolean("catalog_test")
        val pricing=shopping.optJSONObject("pricing")
        val cashier=shopping.optJSONObject("cashier_total")
        val savedItemsCents=(pricing?.optLong("actual_cents")?.takeIf{it>0}
            ?:cashier?.optLong("amount_cents")?.takeIf{it>0}
            ?:payment?.optLong("amount_cents")?.takeIf{it>0}
            ?:0L)
        var total by remember(savedItemsCents) { mutableStateOf(if(savedItemsCents>0)String.format("%.2f",savedItemsCents/100.0) else "") }
        val enteredCents=(total.toDoubleOrNull()?.times(100))?.let{kotlin.math.round(it).toLong()}?.takeIf{it>0}?:0L
        val sources=shopping.optJSONObject("store_payment_sources")
        val balances=shopping.optJSONObject("funding_balances")
        val ayooPayBalance=balances?.optLong("ayoo_pay_cents")?:0L
        val riderEarningsBalance=balances?.optLong("rider_earnings_cents")?:0L
        val companyFundBalance=balances?.optLong("company_funds_cents")?:0L
        val riderFundedCod=sources?.optBoolean("rider_funded_cod")==true
        val companyLive=!testMode&&sources?.optBoolean("company_qr_live")==true
        val ayooPayLive=!testMode&&sources?.optBoolean("ayoo_pay")==true
        val riderEarningsLive=!testMode&&sources?.optBoolean("rider_earnings")==true
        val showCompanyQr=testMode||companyLive
        val externalWalletEnabled=!testMode&&sources?.optBoolean("personal_ewallet")==true
        val state=payment?.optString("status")?:"not_started"
        val canChoosePayment = payment==null || state in listOf("failed","blocked")
        if(payment!=null)AyooPaymentStatusCard(state,payment.optLong("amount_cents"))
        if(state=="cash_declared"){
            ElevatedCard(Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text("Personal purchase recorded",fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
                    Text("Your out-of-pocket store purchase is awaiting receipt and Finance verification. It is not earnings or an automatic wallet cashout.",fontSize = 14.sp)
                    Text("Next: photograph the official store receipt and the purchased items.",fontSize = 14.sp,fontWeight=FontWeight.SemiBold)
                }
            }
        }
        if(canChoosePayment)OutlinedTextField(
            value=total,
            onValueChange={
                total=it.filter{ch->ch.isDigit()||ch=='.'}
                // A new cashier amount invalidates any previous scan/authorization.
                scanReview=null;pendingVerifiedQr=null;authorization=null;fundingPreview=null
            },
            label={Text("Total")},
            prefix={Text("₱ ")},
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),
            singleLine=true,
            modifier=Modifier.fillMaxWidth()
        )
        if(canChoosePayment && !scanning) {
            Text("Choose how to pay the store",fontWeight=FontWeight.Bold,fontSize=16.sp)
            Text("Choose the actual source of store payment. Never pay the same purchase twice.",fontSize=14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(shopping.optBoolean("cash_advance_enabled")) {
                OutlinedButton(
                    enabled=!busy&&enteredCents>0,
                    onClick={personalProvider="";paymentReference="";cashConfirmOpen=true},
                    modifier=Modifier.fillMaxWidth().height(56.dp),
                    shape=RoundedCornerShape(14.dp)
                ) { Text("Personal Cash",fontWeight=FontWeight.Bold) }
                Text("Pay the cashier yourself, then record the advance and capture the official receipt.",fontSize = 13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text("Cash Advance is not enabled yet. Ask AYOO Finance to install the cash ledger.",fontSize = 14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if(canChoosePayment&&!scanning&&!testMode){
            if(externalWalletEnabled){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedButton(enabled=!busy&&enteredCents>0,onClick={personalProvider="gcash";paymentReference="";cashConfirmOpen=true},modifier=Modifier.weight(1f)){Text("Personal GCash")}
                    OutlinedButton(enabled=!busy&&enteredCents>0,onClick={personalProvider="maya";paymentReference="";cashConfirmOpen=true},modifier=Modifier.weight(1f)){Text("Personal Maya")}
                }
                Text("Pay in your own GCash or Maya app first. Record the real payment reference and photograph the receipt. AYOO does not send this payment.",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Pay the seller by QR",fontWeight=FontWeight.Bold)
            Text("Scan the approved seller QR, choose the funding source, and confirm the payment. The app checks the balance before sending.",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            val qrSources=listOf(
                Triple("ayoo_pay","AYOO Pay",ayooPayLive&&ayooPayBalance>=enteredCents),
                Triple("rider_earnings","Rider Earnings",riderEarningsLive&&riderEarningsBalance>=enteredCents),
                Triple("company_funds","AYOO Funds",companyLive&&companyFundBalance>=enteredCents)
            )
            qrSources.forEach { (source,label,available) ->
                OutlinedButton(enabled=!busy&&enteredCents>0&&available,onClick={
                    previewSource=source
                    fundingPreview=null;scanReview=null;pendingVerifiedQr=null;authorization=null;message=""
                    if(cameraGranted)onPrepareCashTotal(total){scanning=true}
                    else permission.launch(Manifest.permission.CAMERA)
                },modifier=Modifier.fillMaxWidth().height(54.dp)){
                    Text(label+if(available)" · Scan & Pay" else " · Not available / insufficient balance",fontWeight=FontWeight.Bold)
                }
                val availableCents=when(source){"ayoo_pay"->ayooPayBalance;"rider_earnings"->riderEarningsBalance;else->companyFundBalance}
                Text("Available: "+securePeso(availableCents),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if(testMode&&showCompanyQr&&!cameraGranted&&canChoosePayment)Button(onClick={permission.launch(Manifest.permission.CAMERA)},modifier=Modifier.fillMaxWidth().height(52.dp)){Text("Allow camera to scan")}
        if(testMode&&showCompanyQr&&canChoosePayment&&cameraGranted&&!scanning)Button(enabled=!busy&&enteredCents>0,onClick={
            authorization=null;scanReview=null;pendingVerifiedQr=null;message=""
            // Save cashier quote without reserving company funds for an unknown QR.
            // Merchant identity and cashier total are reviewed after scanning. No money is sent merely by scanning.
            if(testMode) onPrepareTotal(total){scanning=true}
            else onPrepareCashTotal(total){scanning=true}
        },modifier=Modifier.fillMaxWidth().height(54.dp),shape=RoundedCornerShape(14.dp)){Text(if(testMode)"Scan TEST merchant QR" else "AYOO Funds · Check Merchant QR",fontWeight=FontWeight.Bold)}
        if(scanning)SecureQrCamera(enteredCents,testMode,onCode={qr->
            scanning=false
            if(!testMode) {
                val selected=previewSource.ifBlank{"company_funds"}
                send("funding_qr_preview",JSONObject().put("funding_source",selected).put("amount_cents",enteredCents).put("qr_string",qr)){result->
                    fundingPreview=result
                    pendingVerifiedQr=if(result.optBoolean("payment_allowed"))qr else null
                    authorization=null
                    message=if(result.optBoolean("payment_allowed"))"QR verified. Check the seller and confirm the payment." else "Scan completed. No funds sent or deducted."
                }
            } else if(testMode) {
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
                // The scanned merchant name is only a QR label, not account
                // ownership proof. Rider must verify it with the cashier.
                // Scan itself never sends funds.
                send("inspect_qr",JSONObject().put("qr_string",qr)){review->
                    scanReview=review
                    pendingVerifiedQr=if(review.optBoolean("payment_allowed"))qr else null
                    message=if(review.optBoolean("payment_allowed"))
                        "Merchant QR scanned. Check the merchant name and cashier amount before confirming."
                    else "No payment sent. "+secureQrReviewMessage(review.optString("reason"))
                }
            }
        },onClose={scanning=false})
        fundingPreview?.let { result ->
            ElevatedCard(shape=RoundedCornerShape(12.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    val source=when(result.optString("funding_source")){"ayoo_pay"->"AYOO Pay";"rider_earnings"->"Rider Earnings";else->"AYOO Funds"}
                    val personalQr=result.optBoolean("personal_qr_detected")
                    Text(source+" · "+if(personalQr)"Personal GCash P2P" else "Merchant QR Ph",fontWeight=FontWeight.Bold)
                    Text("Seller: "+result.optString("recipient_label").ifBlank{"Not provided"})
                    Text("Store amount: "+securePeso(result.optLong("entered_amount_cents")))
                    Text(if(result.optBoolean("amount_matches"))"QR amount compatible" else "QR amount mismatch")
                    Text(if(result.optBoolean("recipient_approved"))"Approved recipient matched" else "No approved recipient record matched")
                    Text("Selected source balance: "+securePeso(result.optLong("source_available_cents")))
                    Text("PayMongo QR decode: "+result.optString("provider_decode").replace('_',' '))
                    Text(if(result.optBoolean("payment_allowed"))"Recipient, amount, funding balance and live payment checks passed. Verify the seller name before confirming." else secureQrReviewMessage(result.optString("reason")),fontWeight=FontWeight.SemiBold)
                    if(result.optBoolean("payment_allowed")&&pendingVerifiedQr!=null){
                        Button(enabled=!busy,onClick={
                            val qr=pendingVerifiedQr?:return@Button
                            val fundingSource=result.optString("funding_source")
                            pendingVerifiedQr=null;fundingPreview=null;message=""
                            send("authorize",JSONObject().put("qr_string",qr).put("merchant_confirmed",true).put("funding_source",fundingSource)){a->
                                if(a.optLong("amount_cents")!=enteredCents){authorization=null;message="Amount changed. No payment sent. Refresh the cashier total."}
                                else send("confirm",JSONObject().put("authorization_id",a.getString("authorization_id")).put("authorization_token",a.getString("authorization_token"))){confirmed->
                                    authorization=null
                                    val paymentStatus=confirmed.optJSONObject("payment")?.optString("status").orEmpty()
                                    message=when(paymentStatus){
                                        "succeeded"->"Store payment successful. The seller has been paid."
                                        "failed"->"Payment failed. Do not pay again until the wallet balance and payment status are checked."
                                        "pending","queued","submitting","unknown_status"->"Payment is being processed. Do not pay again. Refresh to check the confirmed status."
                                        else->"Payment submitted. Wait for provider-confirmed success. Do not pay again."
                                    }
                                }
                            }
                        },modifier=Modifier.fillMaxWidth()){Text("Confirm & Pay "+securePeso(result.optLong("entered_amount_cents")))}
                    }else Text("No money has been sent or deducted.",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick={fundingPreview=null;pendingVerifiedQr=null}){Text("Close")}
                }
            }
        }
        scanReview?.let {review->
            ElevatedCard(shape=RoundedCornerShape(12.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Text("Store Merchant QR Ph · no payment sent",fontWeight=FontWeight.Bold)
                    Text(
                        if(review.optBoolean("merchant_qr_detected")) "QR merchant name: ${review.optString("recipient_label")}"
                        else "Not a supported merchant QR",
                        fontWeight=FontWeight.Bold
                    )
                    if(review.optBoolean("merchant_qr_detected"))
                        Text("Confirm this is the cashier's genuine business QR for this store. The name in a QR alone is not verified by AYOO.",fontSize = 14.sp)
                    Text("QR: ${review.optString("qr_mode")} · Store amount: ${securePeso(enteredCents)}",fontSize = 14.sp)
                    Text(secureQrReviewMessage(review.optString("reason")),fontSize = 14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    if(review.optBoolean("payment_allowed")&&pendingVerifiedQr!=null){
                        Button(enabled=!busy,onClick={
                            val qr=pendingVerifiedQr?:return@Button
                            pendingVerifiedQr=null;scanReview=null;message=""
                            onPrepareTotal(total){
                                send("authorize",JSONObject()
                                    .put("qr_string",qr)
                                    .put("merchant_confirmed",true)){a->
                                    if(a.optLong("amount_cents")!=enteredCents){
                                        authorization=null
                                        message="Amount changed. No payment sent. Refresh the cashier total."
                                    } else {
                                        // Rider already confirmed the merchant and locked amount.
                                        // One confirmation -> server authorizes, then safely
                                        // queues a payment. Final success is provider-confirmed.
                                        send("confirm",JSONObject()
                                            .put("authorization_id",a.getString("authorization_id"))
                                            .put("authorization_token",a.getString("authorization_token"))){result->
                                            authorization=null
                                            message="Payment submitted. Check Payment until provider-confirmed success; do not pay again."
                                        }
                                    }
                                }
                            }
                        },modifier=Modifier.fillMaxWidth()){
                            Text("Confirm Store & Pay ${securePeso(enteredCents)}")
                        }
                    } else {
                        Text("QR was checked, but AYOO's merchant-payment service is not ready. No funds were sent.",fontSize = 14.sp)
                    }
                    TextButton(onClick={scanReview=null;pendingVerifiedQr=null},modifier=Modifier.align(Alignment.End)){Text("Dismiss")}
                }
            }
        }
        authorization?.let {a ->
            AyooAuthorizationCard(a,busy,onConfirm={send("confirm",JSONObject().put("authorization_id",a.getString("authorization_id")).put("authorization_token",a.getString("authorization_token"))){authorization=null}},onCancel={authorization=null})
        }
        val float=shopping.optJSONObject("purchase_float");val account=float?.optJSONObject("account");val qrLocked=state in listOf("queued","submitting","pending","unknown_status","succeeded","cash_declared")
        // An unregistered/unsupported QR is NOT a reason to unlock AYOO-funded
        // Purchase Float. Offer Float only after a definitively failed attempt.
        val floatFallback=state in listOf("failed","blocked")
        if(showCompanyQr&&floatFallback&&float?.optBoolean("enabled")==true&&account?.optString("status")=="active")OutlinedButton(enabled=!busy&&!qrLocked,onClick={send("purchase_float",JSONObject().put("request_key",java.util.UUID.randomUUID().toString()))},modifier=Modifier.fillMaxWidth()){Text("Use Purchase Float (cash backup) · ${account.optLong("balance_cents").let{"₱${"%.2f".format(it/100.0)}"}}")}
        if(payment!=null&&state !in listOf("succeeded","cash_declared"))OutlinedButton(enabled=!busy,onClick={send("refresh")},modifier=Modifier.fillMaxWidth()){Text("Check Payment")}
        if(qrLocked&&state !in listOf("succeeded","cash_declared"))Text("Checking payment…",color=MaterialTheme.colorScheme.tertiary)
        if(cashConfirmOpen)AlertDialog(
            onDismissRequest={cashConfirmOpen=false},
            title={Text(if(personalProvider.isEmpty())"Confirm personal cash payment" else "Confirm personal e-wallet payment")},
            text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text((if(testMode)"TEST ONLY — do not pay a real store. " else "")+
                    "Have you ALREADY paid the cashier "+securePeso(enteredCents)+" using your OWN money? This records a personal advance, not an AYOO transfer.")
                if(personalProvider.isNotEmpty()){
                    Text("Enter the actual ${if(personalProvider=="gcash") "GCash" else "Maya"} transaction reference. Keep the payment evidence for review.")
                    OutlinedTextField(value=paymentReference,onValueChange={paymentReference=it.filter{c->c.isLetterOrDigit()||c=='-'}.take(64)},label={Text("Transaction reference")},singleLine=true)
                }
                Text("The official receipt and package photos are required. Do not declare a payment that has not been made.")
            }},
            confirmButton={Button(enabled=!busy&&enteredCents>0&&(personalProvider.isEmpty()||paymentReference.matches(Regex("[A-Za-z0-9-]{8,64}"))),onClick={
                cashConfirmOpen=false
                message=""
                val provider=personalProvider
                val ref=paymentReference
                onPrepareCashTotal(total){
                    val body=JSONObject().put("request_key",cashRequestKey)
                    if(provider.isNotEmpty())body.put("provider",provider).put("payment_reference",ref)
                    send(if(provider.isEmpty())"rider_cash_paid" else "rider_ewallet_paid",body){
                        message="Personal purchase recorded. Capture the official receipt and packed items."
                        paymentReference=""
                    }
                }
            }){Text("I've Already Paid")}},
            dismissButton={TextButton(onClick={cashConfirmOpen=false}){Text("Not Yet")}}
        )
    } else if(section==SecurePabiliSection.PROOF&&payment?.optString("status") in listOf("succeeded","cash_declared")){
        Text("Purchase Proof",style=MaterialTheme.typography.titleLarge)
        Text(if(shopping.optString("state")=="purchase_completed")"Take the drop-off photo, then complete delivery." else if(payment?.optString("status")=="cash_declared")"Personal advance declared · take the official receipt and packed-items photos. Keep payment evidence for Finance review." else "Capture the receipt and packed goods, then start delivery.")
        if(!cameraGranted)Button(onClick={permission.launch(Manifest.permission.CAMERA)},modifier=Modifier.fillMaxWidth()){Text("Allow Camera")}
        if(cameraGranted){
        val deliveryStage=shopping.optString("state")=="purchase_completed"
        val requiredProofs=if(deliveryStage)listOf("dropoff_package" to "Photograph package at drop-off") else listOf("receipt" to "Photograph receipt","pickup_items" to "Photograph packed items")
        requiredProofs.forEach {(kind,label)->
            val proofs=shopping.optJSONArray("proofs");var saved=false;if(proofs!=null)for(i in 0 until proofs.length())if(proofs.getJSONObject(i).optString("kind")==kind)saved=true
            OutlinedButton(enabled=!busy,onClick={send("proof_challenge",JSONObject().put("kind",kind)){proof=it
                val dir=java.io.File(context.cacheDir,"model2_capture").apply {mkdirs()}
                val file=java.io.File.createTempFile("proof-",".jpg",dir);captureFile=file
                capture.launch(androidx.core.content.FileProvider.getUriForFile(context,context.packageName+".fileprovider",file))
            }},modifier=Modifier.fillMaxWidth()){Text(if(saved)"✓ $label" else label)}
        }
        Text("Photograph items and packages only. Avoid faces, IDs and private interiors. Photos are privately stored for review.")
        }
    } else if(section==SecurePabiliSection.PROOF) {
        Text("Confirmed store payment is required before taking purchase photos.")
    }
    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(message.isNotBlank())Text(message)
    }
}

private fun secureQrReviewMessage(reason:String):String = when(reason){
    "approved_qr_ready_for_rider_confirmation" -> "Check the seller name and the cashier amount before confirming payment."
    "personal_gcash_recipient_not_approved" -> "This exact Personal GCash QR is not yet approved. Ask the seller to upload it in the Pabili Partner portal and complete Finance approval."
    "exact_seller_qr_not_approved" -> "This seller QR has not been approved by AYOO Finance."
    "unsupported_qr_type" -> "This is not a supported Merchant QR or Personal GCash P2P QR."
    "pabili_partner_store_not_active" -> "This Pabili Partner store is not active or not enabled for the pilot area."
    "store_approval_required" -> "Store purchases are not yet activated for this branch in AYOO."
    "store_amount_mismatch" -> "The QR amount and locked cashier total differ, or the total was not saved."
    "payment_already_attempted" -> "A payment was already attempted. Resolve its provider status before any retry."
    "selected_funding_balance_insufficient" -> "The selected funding source does not have enough available balance."
    "company_purchase_fund_or_fee_insufficient" -> "The AYOO Purchase Fund cannot cover the payment and reserved fee."
    "cash_cod_not_eligible_for_company_funding" -> "This COD order is outside the approved Pabili Partner funding pilot."
    "recipient_purchase_cap_exceeded" -> "The purchase exceeds the configured PHP 2,000 per-order limit."
    "live_provider_or_order_gate_not_ready" -> "The LIVE PayMongo transfer contract or order eligibility has not been approved yet."
    "outgoing_provider_not_authorized" -> "Live outgoing QR payment is not yet authorized for AYOO's PayMongo account."
    else -> "Payment is held for secure Finance review."
}

private fun securePabiliMessage(raw:String?):String {
    val message=raw?:"Connection unavailable. Refresh status before retrying payment."
    if(message.startsWith("encryption_key_missing"))return "Secure TEST payment setup is incomplete. Ask AYOO Admin to finish the test setup."
    return message.substringAfter(": ").replace('_',' ')
}

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
@Composable
private fun SecureQrCamera(lockedAmountCents:Long,testMode:Boolean,onCode:(String)->Unit,onClose:()->Unit) {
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
                ) { Text("AYOO SECURE SCAN",Modifier.padding(horizontal=14.dp,vertical=7.dp),color=Color.White,fontSize = 14.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp) }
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
private fun AyooSecurePaymentHeader(amountCents:Long,testMode:Boolean) {
    Surface(shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.surface,tonalElevation=2.dp) {
        Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Surface(Modifier.size(48.dp),shape=RoundedCornerShape(14.dp),color=MaterialTheme.colorScheme.primary) {
                    Image(painterResource(R.drawable.ayoo_rider_splash_logo),"AYOO Rider",Modifier.padding(7.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text("AYOO Secure Pay",fontWeight=FontWeight.Bold,fontSize=20.sp)
                    Text("Protected store QR checkout",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize = 14.sp)
                }
                if(testMode)Surface(shape=CircleShape,color=MaterialTheme.colorScheme.tertiaryContainer){Text("TEST",Modifier.padding(horizontal=10.dp,vertical=6.dp),color=MaterialTheme.colorScheme.onTertiaryContainer,fontSize = 14.sp,fontWeight=FontWeight.Bold)}
            }
            Surface(shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.primaryContainer) {
                Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {Text("LOCKED PAYMENT AMOUNT",color=MaterialTheme.colorScheme.onPrimaryContainer,fontSize = 14.sp,fontWeight=FontWeight.Bold,letterSpacing=.7.sp);Text("Actual items total only",color=MaterialTheme.colorScheme.onPrimaryContainer,fontSize = 14.sp)}
                    Text(if(amountCents>0)securePeso(amountCents) else "—",color=MaterialTheme.colorScheme.onPrimaryContainer,fontSize=26.sp,fontWeight=FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AyooHybridQrInfo() {
    Surface(shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.surfaceVariant.copy(alpha=.55f)) {
        Column(Modifier.fillMaxWidth().padding(15.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Text("Hybrid QR ready",fontWeight=FontWeight.Bold,fontSize=15.sp)
            Text("Dynamic QR · embedded amount must match exactly",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize = 14.sp)
            Text("Static QR · AYOO securely supplies the locked amount",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize = 14.sp)
            Text("Markup, delivery fee and tip are never sent to the store.",color=MaterialTheme.colorScheme.primary,fontSize = 14.sp,fontWeight=FontWeight.Bold)
        }
    }
}

@Composable
private fun AyooPaymentStatusCard(state:String,amountCents:Long) {
    ElevatedCard(shape=RoundedCornerShape(12.dp)) {Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically) {Column(Modifier.weight(1f)){Text("Payment status",style=MaterialTheme.typography.labelLarge);Text(state.replace('_',' '),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)};if(amountCents>0)Text(securePeso(amountCents),fontWeight=FontWeight.Bold)}}
}

@Composable
private fun AyooAuthorizationCard(a:JSONObject,busy:Boolean,onConfirm:()->Unit,onCancel:()->Unit) {
    val dynamic=a.optString("qr_mode")=="dynamic"
    ElevatedCard(shape=RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text("Verify store payment",fontSize=20.sp,fontWeight=FontWeight.Bold)
            Text(a.optString("recipient_label"),color=MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("Actual items total",fontWeight=FontWeight.Bold);Text(securePeso(a.optLong("amount_cents")),fontSize=22.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)}
            HorizontalDivider()
            Text(if(dynamic)"Dynamic QR · amount verified from QR" else "Static QR · AYOO will supply the locked amount",fontSize = 14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Text("No markup, delivery fee or tip is included.",fontSize = 14.sp,color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold)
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
