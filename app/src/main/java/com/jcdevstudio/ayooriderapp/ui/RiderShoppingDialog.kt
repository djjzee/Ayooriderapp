package com.jcdevstudio.ayooriderapp.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Phone
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jcdevstudio.ayooriderapp.R
import com.jcdevstudio.ayooriderapp.calling.CallApi
import com.jcdevstudio.ayooriderapp.calling.CallEngine
import com.jcdevstudio.ayooriderapp.core.network.RiderApiClient
import com.jcdevstudio.ayooriderapp.model.RiderOrder
import com.jcdevstudio.ayooriderapp.ui.theme.AyooTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

private enum class ShopPage { PICKUP, CHECKLIST, PAYMENT, RESULT, PROOF }

@Composable
internal fun RiderShoppingDialog(
    token: String,
    orderId: Long,
    order: RiderOrder?,
    loadShopping: suspend () -> JSONObject? = { RiderApiClient.shopping(token, orderId = orderId) },
    openDirections: ((String, String, Double?, Double?) -> Unit)? = null,
    onClose: () -> Unit
) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val device=remember { securePabiliDevice(context) }
    val navigate = openDirections ?: rememberRiderAddressNavigation()
    var data by remember(orderId) { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var page by rememberSaveable(orderId) { mutableStateOf(ShopPage.PICKUP) }

    suspend fun refresh() {
        runCatching { loadShopping() }
            .onSuccess { fresh -> data=fresh;error=null }
            .onFailure { error=cleanShoppingMessage(it.message) }
    }
    LaunchedEffect(orderId) { while(true) { refresh();delay(5000) } }
    fun act(action:String,fields:JSONObject=JSONObject(),after:(JSONObject?)->Unit={}) {
        val s=data?:return;if(busy)return;busy=true;scope.launch {
            fields.put("action",action).put("version",s.optInt("version")).put("request_key",UUID.randomUUID().toString()).put("device_hash",device)
            runCatching { RiderApiClient.shopping(token,orderId=orderId,body=fields) }
                .onSuccess { fresh->data=fresh;error=null;busy=false;after(fresh) }
                .onFailure { busy=false;error=cleanShoppingMessage(it.message) }
        }
    }

    val paid = data?.optJSONObject("payment")?.optString("status") in listOf("succeeded", "cash_declared")
    val visiblePage = if (page == ShopPage.RESULT && !paid) ShopPage.PAYMENT else page
    fun back() {
        if (busy) return
        if (data?.optJSONObject("payment")?.optString("status") in listOf("succeeded", "cash_declared")) {
            onClose()
            return
        }
        when (page) {
            ShopPage.PICKUP, ShopPage.PROOF -> onClose()
            ShopPage.PAYMENT, ShopPage.RESULT -> page = ShopPage.CHECKLIST
            ShopPage.CHECKLIST -> page = ShopPage.PICKUP
        }
    }

    Dialog(
        onDismissRequest = { back() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
            val s=data
            if(s==null) Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) {
                Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) { CircularProgressIndicator();Text(error?:"Loading Shop & Deliver…");TextButton(onClick=onClose){Text("Back")} }
            } else {
                val deliveryStage=s.optString("state")=="purchase_completed"
                LaunchedEffect(paid,deliveryStage) {
                    if(!paid)return@LaunchedEffect
                    if(deliveryStage)page=ShopPage.PROOF
                    else if(page !in listOf(ShopPage.RESULT,ShopPage.PROOF))page=ShopPage.RESULT
                }
                Column(Modifier.fillMaxSize().imePadding()) {
                    ShopHeader(
                        title = when (visiblePage) {
                            ShopPage.PICKUP -> "Shop & Deliver"
                            ShopPage.CHECKLIST -> "Shopping Checklist"
                            ShopPage.PAYMENT -> "Store Payment"
                            ShopPage.RESULT -> "Payment Result"
                            ShopPage.PROOF -> "Purchase Proof"
                        },
                        onBack = { back() }
                    )
                    error?.let { Surface(color=MaterialTheme.colorScheme.errorContainer) { Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){Text(it,Modifier.weight(1f),color=MaterialTheme.colorScheme.onErrorContainer);TextButton(onClick={error=null}){Text("Dismiss")}} } }
                    Box(Modifier.weight(1f)) {
                        when(visiblePage) {
                            ShopPage.PICKUP -> PickupPage(
                                shopping = s,
                                order = order,
                                busy = busy,
                                navigate = navigate,
                                onStart = { act("start") { page = ShopPage.CHECKLIST } },
                                onContinue = { page = ShopPage.CHECKLIST }
                            )
                            ShopPage.CHECKLIST -> ChecklistPage(
                                s, busy,
                                onAction = { action, fields -> act(action, fields) },
                                onPay = { page = ShopPage.PAYMENT },
                                onCall = { CallApi.launch(context, "order", orderId.toString()) }
                            )
                            ShopPage.PAYMENT -> SecurePabiliPanel(token,orderId,s,device,SecurePabiliSection.PAYMENT,onRefresh={scope.launch{refresh()}},onPrepareTotal={amount,ready->
                                act("cashier_total",JSONObject().put("cashier_total",amount)){act("prepare_purchase"){ready()}}
                            },onPrepareCashTotal={amount,ready->
                                // Rider's own money: validate/lock the cashier total, no QR reserve.
                                act("cashier_total",JSONObject().put("cashier_total",amount)){ready()}
                            },preparingTotal=busy)
                            ShopPage.RESULT -> PaymentResultPage(s,onContinue={page=ShopPage.PROOF})
                            ShopPage.PROOF -> ProofPage(token,orderId,s,device,busy,onRefresh={scope.launch{refresh()}},
                                onComplete={amountCents->
                                    if(deliveryStage)scope.launch {
                                        busy=true
                                        runCatching { RiderApiClient.updateOrderStatus(token,orderId,"delivered",amountCents.takeIf{it>0}?.div(100.0)) }
                                            .onSuccess { onClose() }
                                            .onFailure { error=cleanShoppingMessage(it.message) }
                                        busy=false
                                    } else act("complete_purchase"){onClose()}
                                },
                                onUnableToCollect={
                                    act("report_shortfall") {
                                        val credit=data?.optJSONObject("customer_credit")
                                        error=if(credit?.optString("state") in listOf("offered","approved"))
                                            "Customer Credit offer sent. Ask the customer to open AYOO Pay and accept the exact amount, then complete with credit."
                                        else "Shortfall reported to AYOO Finance. No cash or customer debt was fabricated."
                                    }
                                },
                                onCompleteWithCredit={
                                    scope.launch {
                                        busy=true
                                        runCatching {
                                            RiderApiClient.updateOrderStatus(token,orderId,"delivered",customerCredit=true)
                                        }.onSuccess{onClose()}
                                         .onFailure{error=cleanShoppingMessage(it.message)}
                                        busy=false
                                    }
                                })
                        }
                    }
                    if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable private fun PaymentResultPage(s:JSONObject,onContinue:()->Unit) {
    val payment=s.optJSONObject("payment")?:JSONObject();val test=s.optBoolean("simulated")||s.optBoolean("sandbox")||s.optBoolean("catalog_test")
    val colors=AyooTheme.colors
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
        Surface(modifier=Modifier.size(80.dp),shape=CircleShape,color=colors.successSurface,contentColor=colors.success) {
            Box(contentAlignment=Alignment.Center){Icon(Icons.Default.Check,contentDescription=null,modifier=Modifier.size(44.dp))}
        }
        val riderCash=payment.optString("source")=="rider_cash"
        Spacer(Modifier.height(22.dp))
        Text(if(riderCash)"CASH RECORDED" else "PAID",style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold,color=colors.success)
        Text(if(riderCash)"Receipt review and rider reimbursement pending" else "Store payment confirmed",style=MaterialTheme.typography.titleMedium,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(18.dp));ElevatedCard(Modifier.fillMaxWidth()){Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){SummaryRow("Amount paid",payment.optLong("amount_cents"),true);payment.optString("reference_number").takeIf{it.isNotBlank()}?.let{Text("Reference: $it",style=MaterialTheme.typography.bodySmall)}}}
        if(test)Text("TEST only · no real merchant cash or QR payment must be made",Modifier.padding(top=14.dp),color=MaterialTheme.colorScheme.tertiary)
        if(riderCash)Text("This is not a wallet cashout. AYOO Finance must verify all receipt and delivery evidence before reimbursement.",Modifier.padding(top=8.dp),color=MaterialTheme.colorScheme.onSurfaceVariant,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Button(onClick=onContinue,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("Continue to purchase proof")}
    }
}

@Composable
private fun ShopHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun RiderRouteAddress(
    label: String,
    name: String,
    address: String,
    onNavigate: () -> Unit,
    distance: String? = null
) {
    val directions = if (label == "Pickup") "Navigate to pickup" else "Navigate to drop-off"
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = directions, onClick = onNavigate)
            .heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(address.ifBlank { "Address unavailable" }, style = MaterialTheme.typography.bodyMedium)
            distance?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
            Icon(
                painterResource(R.drawable.ayoo_navigation_icon),
                contentDescription = directions,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(44.dp).padding(11.dp)
            )
        }
    }
}

@Composable
private fun PickupPage(
    shopping: JSONObject,
    order: RiderOrder?,
    busy: Boolean,
    navigate: (String, String, Double?, Double?) -> Unit,
    onStart: () -> Unit,
    onContinue: () -> Unit
) {
    val store = shopping.optJSONObject("store") ?: JSONObject()
    val customer = shopping.optJSONObject("customer") ?: JSONObject()
    val pickupAddress = store.optString("address").ifBlank { order?.store?.address.orEmpty() }
    val dropOffAddress = customer.optString("delivery_address").ifBlank { order?.deliveryAddress.orEmpty() }
    val snapshotLatitude = store.optDouble("latitude")
    val snapshotLongitude = store.optDouble("longitude")
    val snapshotHasPin = snapshotLatitude.isFinite() && snapshotLongitude.isFinite()
    val arriving = shopping.optString("state") == "rider_assigned"
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OutlinedCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
            RiderRouteAddress(
                label = "Pickup",
                name = store.optString("name").ifBlank { order?.store?.name ?: "Pickup store" },
                address = pickupAddress,
                onNavigate = {
                    navigate(
                        "Navigate to pickup", pickupAddress,
                        if (snapshotHasPin) snapshotLatitude else order?.store?.latitude,
                        if (snapshotHasPin) snapshotLongitude else order?.store?.longitude
                    )
                }
            )
            HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
            RiderRouteAddress(
                label = "Drop-off",
                name = customer.optString("name").ifBlank { order?.customer?.name ?: "Customer" },
                address = dropOffAddress,
                onNavigate = {
                    navigate("Navigate to drop-off", dropOffAddress, order?.deliveryLatitude, order?.deliveryLongitude)
                }
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface
        ) {
            Box(Modifier.padding(14.dp)) {
                SummaryRow("Store estimate", shopping.optLong("estimated_cents"), strong = true)
            }
        }
        Button(
            onClick = if (arriving) onStart else onContinue,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Text(if (arriving) "I'm at pickup" else "Shopping checklist", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ChecklistPage(
    shopping: JSONObject,
    busy: Boolean,
    onAction: (String, JSONObject) -> Unit,
    onPay: () -> Unit,
    onCall: () -> Unit
) {
    val call by CallEngine.view.collectAsState()
    val items = shopping.optJSONArray("items")
    val count = items?.length() ?: 0
    val unresolved = (0 until count).count { index ->
        items?.optJSONObject(index)?.optString("status") !in listOf("found", "replacement_approved", "removed", "purchased")
    }
    Column(Modifier.fillMaxSize()) {
        if (call.active || call.starting) CallBar(call.name, call.status, call.seconds)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (count == 1) "1 item" else "$count items", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                OutlinedButton(onClick = onCall, modifier = Modifier.heightIn(min = 48.dp), shape = MaterialTheme.shapes.medium) {
                    Icon(Icons.Filled.Phone, contentDescription = "Call customer", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Call")
                }
            }
            for (index in 0 until count) {
                items?.optJSONObject(index)?.let { ShoppingItemCard(it, busy, onAction) }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
            Button(
                onClick = onPay,
                enabled = !busy && unresolved == 0,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).heightIn(min = 52.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text(
                    if (unresolved == 0) "Pay" else "Resolve $unresolved " + if (unresolved == 1) "item" else "items",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable private fun ShoppingItemCard(item:JSONObject,busy:Boolean,onAction:(String,JSONObject)->Unit) {
    val original=item.optJSONObject("original")?:JSONObject();val id=item.optLong("order_item_id");val status=item.optString("status");val quantity=original.optInt("quantity",1).coerceAtLeast(1)
    val savedCents=item.optLong("actual_cents").takeIf{it>0}?:item.optLong("original_cents")
    var replacement by remember(id){mutableStateOf("")};var replacementTotal by remember(id){mutableStateOf("")}
    var itemTotal by remember(id,savedCents){mutableStateOf(String.format(java.util.Locale.US, "%.2f", savedCents / 100.0))}
    val validTotal=itemTotal.toDoubleOrNull()?.takeIf{it>0}
    ElevatedCard { Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){original.optString("image_url").takeIf{it.isNotBlank()&&it!="null"}?.let{RiderRemoteImage(it,Modifier.size(68.dp))};Column(Modifier.weight(1f)){Text(original.optString("item_name"),fontWeight=FontWeight.Bold);Text("$quantity pc · est. ${peso(item.optLong("original_cents"))}");if(status !in listOf("found","pending"))Text(statusLabel(status),color=statusColor(status))}}
        if(status !in listOf("purchased","replacement_pending")) {
            OutlinedTextField(itemTotal,{itemTotal=it.filter{ch->ch.isDigit()||ch=='.'}},label={Text("Item total (₱)")},enabled=!busy,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true,modifier=Modifier.fillMaxWidth())
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Button(onClick={onAction("found",JSONObject().put("item_id",id).put("name",original.optString("item_name")).put("quantity",quantity).put("actual_total",itemTotal))},enabled=!busy&&validTotal!=null,modifier=Modifier.weight(1f).heightIn(min = 52.dp)){Text(if(status=="found")"✓ Available" else "Available")}
                OutlinedButton(onClick={onAction("unavailable",JSONObject().put("item_id",id))},enabled=!busy,modifier=Modifier.weight(1f).heightIn(min = 52.dp)){Text(if(status in listOf("unavailable","removed"))"✓ Unavailable" else "Unavailable")}
            }
            if(status=="found"&&validTotal!=null&&kotlin.math.abs(validTotal-savedCents/100.0)>.004)Button(onClick={onAction("price",JSONObject().put("item_id",id).put("name",original.optString("item_name")).put("quantity",quantity).put("actual_total",itemTotal))},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Save corrected price")}
        }
        if(status in listOf("unavailable","replacement_rejected")){OutlinedTextField(replacement,{replacement=it},label={Text("Agreed replacement")},modifier=Modifier.fillMaxWidth());OutlinedTextField(replacementTotal,{replacementTotal=it},label={Text("Replacement total (₱)")},modifier=Modifier.fillMaxWidth(),singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal));Button(onClick={onAction("replacement",JSONObject().put("item_id",id).put("name",replacement).put("quantity",quantity).put("actual_total",replacementTotal))},enabled=!busy&&replacement.isNotBlank()&&replacementTotal.toDoubleOrNull()!=null){Text("Send replacement for confirmation")}}
    } }
}

@Composable private fun ProofPage(token:String,orderId:Long,s:JSONObject,device:String,busy:Boolean,onRefresh:()->Unit,onComplete:(Long)->Unit,onUnableToCollect:()->Unit,onCompleteWithCredit:()->Unit) {
    val proofs=s.optJSONArray("proofs")
    fun has(kind:String):Boolean {
        if(proofs!=null)for(i in 0 until proofs.length())
            if(proofs.getJSONObject(i).optString("kind")==kind)return true
        return false
    }
    val deliveryStage=s.optString("state")=="purchase_completed"
    val pricing=s.optJSONObject("pricing")
    val final=s.optLong("final_total_cents",pricing?.optLong("customer_total_cents")?:0)
    val prepaid=maxOf(0,s.optLong("collected_cents")-s.optLong("refunded_cents"))
    // A verified online payment may have a receipt difference. This is NOT
    // an entirely unpaid COD order: show only the exact remaining balance.
    val customerCollect=maxOf(0,final-prepaid)
    val paymentMethod=s.optString("payment_method","")
    val isOriginallyPrepaid=paymentMethod!="cod"
    val onlineNeedsAdjustment=paymentMethod!="cod" && customerCollect>0
    val credit=s.optJSONObject("customer_credit")
    val creditState=credit?.optString("state").orEmpty()
    val creditMatches=credit?.optLong("amount_cents")==customerCollect
    val creditApproved=creditState=="approved" && creditMatches
    val creditPending=creditState=="offered" && creditMatches
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)){
            SecurePabiliPanel(token,orderId,s,device,SecurePabiliSection.PROOF,onRefresh)
        }
        Surface(shadowElevation=8.dp) {
            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                if(deliveryStage && customerCollect>0){
                    Text(if(isOriginallyPrepaid) "Online adjustment needed: ${peso(customerCollect)}" else "Customer Collect: ${peso(customerCollect)}",fontWeight=FontWeight.Bold,
                        color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.titleLarge)
                    Text(
                        if(onlineNeedsAdjustment)"Online payment already recorded. Never collect additional cash. Customer must settle the difference via AYOO Pay or eligible approved Customer Credit."
                        else if(isOriginallyPrepaid)"Online payment already recorded. No additional cash should be collected."
                        else "Collect the exact amount from the customer.",
                        color=MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if(deliveryStage && isOriginallyPrepaid){
                    Text("Customer payment covered",color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.SemiBold)
                }
                Button(
                    onClick={onComplete(if(isOriginallyPrepaid) 0 else customerCollect)},
                    enabled=!busy && !onlineNeedsAdjustment && (if(deliveryStage)has("dropoff_package") else has("receipt")&&has("pickup_items")),
                    modifier=Modifier.fillMaxWidth().height(52.dp)
                ){
                    Text(if(!deliveryStage)"Confirm Goods & Start Delivery"
                        else if(onlineNeedsAdjustment)"AWAITING ONLINE PAYMENT"
                        else if(customerCollect>0)"CONFIRM CASH RECEIVED · ${peso(customerCollect)}"
                        else "Complete Delivery")
                }
                if(deliveryStage && customerCollect>0){
                    Text(if(isOriginallyPrepaid) "No physical cash collection for prepaid orders." else "Never mark cash as received unless the customer actually paid.",
                        color=MaterialTheme.colorScheme.onSurfaceVariant,
                        style=MaterialTheme.typography.bodySmall)
                    if(creditApproved){
                        Button(
                            onClick=onCompleteWithCredit,
                            enabled=!busy && has("dropoff_package"),
                            modifier=Modifier.fillMaxWidth()
                        ) { Text("COMPLETE DELIVERY WITH CUSTOMER CREDIT · ${peso(customerCollect)}") }
                        Text("The customer approved repayment from a future AYOO Pay top-up. Do NOT collect cash or charge the rider.",
                            color=MaterialTheme.colorScheme.onSurfaceVariant,
                            style=MaterialTheme.typography.bodySmall)
                    } else if(creditPending) {
                        Text("Customer Credit offer sent. Waiting for CUSTOMER approval in AYOO Pay. Tap refresh to check.",
                            color=MaterialTheme.colorScheme.secondary,fontWeight=FontWeight.SemiBold)
                    } else {
                        OutlinedButton(
                            onClick=onUnableToCollect,
                            enabled=!busy && has("dropoff_package"),
                            modifier=Modifier.fillMaxWidth()
                        ){ Text(if(isOriginallyPrepaid) "Request Customer Credit / AYOO Support" else "Customer cannot pay — request Customer Credit") }
                    }
                    Text("Reporting does not create a negative wallet balance or mark delivery fully paid. AYOO Finance must resolve the amount.",
                        style=MaterialTheme.typography.bodySmall,
                        color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable private fun CallBar(name:String,status:String,seconds:Long){Surface(color=MaterialTheme.colorScheme.tertiaryContainer){Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){Text("Calling ${name.ifBlank{"customer"}}",Modifier.weight(1f),fontWeight=FontWeight.Bold);Text(if(seconds>0)"%02d:%02d".format(seconds/60,seconds%60) else status)}}}
@Composable private fun SummaryRow(label:String,cents:Long,strong:Boolean=false){Row(Modifier.fillMaxWidth()){Text(label,Modifier.weight(1f),fontWeight=if(strong)FontWeight.Bold else FontWeight.Normal);Text(peso(cents),fontWeight=if(strong)FontWeight.Bold else FontWeight.Normal)}}
@Composable private fun statusColor(status:String)=when(status){"found","replacement_approved","purchased"->MaterialTheme.colorScheme.primary;"removed"->MaterialTheme.colorScheme.error;else->MaterialTheme.colorScheme.tertiary}
private fun statusLabel(status:String)=when(status){"found"->"Found";"removed"->"Unavailable — Removed";"replacement_approved"->"Unavailable — Replaced";"purchased"->"Purchased";"unavailable"->"Unavailable — waiting for decision";"replacement_pending"->"Replacement waiting for customer";else->"Check item"}
private fun peso(cents:Long)="₱%,.2f".format(cents/100.0)
private fun cleanShoppingMessage(message:String?):String {
    val raw=message?:"Connection interrupted. Your saved progress is safe; refresh before paying."
    if(raw.contains("rider_session_replaced",true)||raw.contains("currently online",true)||raw.contains("test_device_changed",true))return "Refreshing this delivery. Please try again."
    return raw.substringAfter(": ").replace('_',' ')
}
