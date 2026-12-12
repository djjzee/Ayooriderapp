package com.jcdevstudio.ayooriderapp.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Phone
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jcdevstudio.ayooriderapp.calling.CallApi
import com.jcdevstudio.ayooriderapp.calling.CallEngine
import com.jcdevstudio.ayooriderapp.core.network.RiderApiClient
import com.jcdevstudio.ayooriderapp.ui.theme.AyooTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

private enum class ShopPage { PICKUP, CHECKLIST, REVIEW, PAYMENT, RESULT, PROOF }

@Composable
internal fun RiderShoppingDialog(token:String,orderId:Long,onClose:()->Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val device=remember { securePabiliDevice(context) }
    var data by remember(orderId) { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var page by rememberSaveable(orderId) { mutableStateOf(ShopPage.PICKUP) }

    suspend fun refresh() {
        runCatching { RiderApiClient.shopping(token,orderId=orderId) }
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

    Dialog(onDismissRequest={},properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=true)) {
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
            val s=data
            if(s==null) Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) {
                Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) { CircularProgressIndicator();Text(error?:"Loading Shop & Deliver…");TextButton(onClick=onClose){Text("Back")} }
            } else {
                val paid=s.optJSONObject("payment")?.optString("status") in listOf("succeeded","cash_declared")
                val deliveryStage=s.optString("state")=="purchase_completed"
                LaunchedEffect(paid,deliveryStage) {
                    if(!paid)return@LaunchedEffect
                    if(deliveryStage)page=ShopPage.PROOF
                    else if(page !in listOf(ShopPage.RESULT,ShopPage.PROOF))page=ShopPage.RESULT
                }
                val visiblePage=if(page==ShopPage.RESULT&&!paid)ShopPage.PAYMENT else page
                Column(Modifier.fillMaxSize()) {
                    ShopHeader(title=when(visiblePage){ShopPage.PICKUP->"Shop & Deliver";ShopPage.CHECKLIST->"Shopping Checklist";ShopPage.REVIEW->"Review & Pay";ShopPage.PAYMENT->"Store Payment";ShopPage.RESULT->"Payment Result";ShopPage.PROOF->"Purchase Proof"},onBack={if(paid||visiblePage==ShopPage.PICKUP)onClose() else page=ShopPage.entries[visiblePage.ordinal-1]})
                    error?.let { Surface(color=MaterialTheme.colorScheme.errorContainer) { Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){Text(it,Modifier.weight(1f),color=MaterialTheme.colorScheme.onErrorContainer);TextButton(onClick={error=null}){Text("Dismiss")}} } }
                    Box(Modifier.weight(1f)) {
                        when(visiblePage) {
                            ShopPage.PICKUP -> PickupPage(s,busy,onStart={act("start"){page=ShopPage.CHECKLIST}},onContinue={page=ShopPage.CHECKLIST})
                            ShopPage.CHECKLIST -> ChecklistPage(s,busy,onAction={a,f->act(a,f)},onReview={page=ShopPage.REVIEW},onCall={CallApi.launch(context,"order",orderId.toString())})
                            ShopPage.REVIEW -> ReviewPage(s,busy,onContinue={page=ShopPage.PAYMENT})
                            ShopPage.PAYMENT -> SecurePabiliPanel(token,orderId,s,device,SecurePabiliSection.PAYMENT,onRefresh={scope.launch{refresh()}},onPrepareTotal={amount,ready->
                                act("cashier_total",JSONObject().put("cashier_total",amount)){act("prepare_purchase"){ready()}}
                            },onPrepareCashTotal={amount,ready->
                                // Rider's own money: validate/lock the cashier total, no QR reserve.
                                act("cashier_total",JSONObject().put("cashier_total",amount)){ready()}
                            })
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

@Composable private fun ShopHeader(title:String,onBack:()->Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
        TextButton(onClick=onBack){Text("‹ Back")};Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
    }
}

@Composable private fun PickupPage(s:JSONObject,busy:Boolean,onStart:()->Unit,onContinue:()->Unit) {
    val store=s.optJSONObject("store")?:JSONObject();val customer=s.optJSONObject("customer")?:JSONObject();val state=s.optString("state")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        StatusPill("Assigned Shop & Deliver")
        ElevatedCard { Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) { store.optString("logo_url").takeIf{it.isNotBlank()}?.let{RiderRemoteImage(it,Modifier.size(58.dp))};Column{Text(store.optString("name","Pickup store"),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text(store.optString("address"))} }
            HorizontalDivider();Text("Customer",fontWeight=FontWeight.SemiBold);Text(customer.optString("name","AYOO customer"));Text("Delivery address",fontWeight=FontWeight.SemiBold);Text(customer.optString("delivery_address"));Text("Estimated store cost",fontWeight=FontWeight.SemiBold);Money(s.optLong("estimated_cents"))
        } }
        Surface(shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.primaryContainer) { Text("Confirm items, enter the cashier total, then scan the merchant QR.",Modifier.padding(16.dp),color=MaterialTheme.colorScheme.onPrimaryContainer) }
        Text("Out-of-stock choice: ${s.optString("preference").replace('_',' ')}",style=MaterialTheme.typography.bodyMedium)
        Button(onClick=if(state=="rider_assigned")onStart else onContinue,enabled=!busy,modifier=Modifier.fillMaxWidth().height(54.dp)){Text(if(state=="rider_assigned")"I'm at Pickup" else "Open Shopping Checklist")}
    }
}

@Composable private fun ChecklistPage(s:JSONObject,busy:Boolean,onAction:(String,JSONObject)->Unit,onReview:()->Unit,onCall:()->Unit) {
    val call by CallEngine.view.collectAsState();val items=s.optJSONArray("items");var unresolved=0
    if(items!=null)for(i in 0 until items.length())if(items.getJSONObject(i).optString("status") !in listOf("found","replacement_approved","removed","purchased"))unresolved++
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Some full-screen dialog/device combinations report a zero navigation
        // inset. Keep the primary action visibly above that unreliable area.
        val actionBottomGap=(maxHeight*.08f).coerceIn(56.dp,80.dp)
        Column(Modifier.fillMaxSize().padding(bottom=actionBottomGap+74.dp)) {
            if(call.active||call.starting) CallBar(call.name,call.status,call.seconds)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically){Text("${items?.length()?:0} items",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium);OutlinedButton(onClick=onCall){Text("Call Customer");Spacer(Modifier.width(7.dp));Icon(Icons.Filled.Phone,"Call")}}
                if(items!=null)for(i in 0 until items.length()) ShoppingItemCard(items.getJSONObject(i),busy,onAction)
            }
        }
        Surface(
            modifier=Modifier.align(Alignment.BottomCenter).padding(start=14.dp,end=14.dp,bottom=actionBottomGap).fillMaxWidth(),
            shape=RoundedCornerShape(12.dp),
            shadowElevation=10.dp,
            color=MaterialTheme.colorScheme.surface
        ) {
            Button(
                onClick=onReview,
                enabled=!busy&&unresolved==0,
                modifier=Modifier.fillMaxWidth().padding(8.dp).height(52.dp),
                shape=RoundedCornerShape(14.dp)
            ) {Text(if(unresolved==0)"Review & Pay" else "Resolve $unresolved item${if(unresolved==1)"" else "s"}",fontWeight=FontWeight.Bold)}
        }
    }
}

@Composable private fun ShoppingItemCard(item:JSONObject,busy:Boolean,onAction:(String,JSONObject)->Unit) {
    val original=item.optJSONObject("original")?:JSONObject();val id=item.optLong("order_item_id");val status=item.optString("status");val quantity=original.optInt("quantity",1).coerceAtLeast(1)
    val savedCents=item.optLong("actual_cents").takeIf{it>0}?:item.optLong("original_cents")
    var replacement by remember(id){mutableStateOf("")};var replacementTotal by remember(id){mutableStateOf("")}
    var itemTotal by remember(id,savedCents){mutableStateOf(String.format("%.2f",savedCents/100.0))}
    val validTotal=itemTotal.toDoubleOrNull()?.takeIf{it>0}
    ElevatedCard { Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){original.optString("image_url").takeIf{it.isNotBlank()&&it!="null"}?.let{RiderRemoteImage(it,Modifier.size(68.dp))};Column(Modifier.weight(1f)){Text(original.optString("item_name"),fontWeight=FontWeight.Bold);Text("$quantity pc · estimate ${peso(item.optLong("original_cents"))}");Text(statusLabel(status),color=statusColor(status))}}
        if(status !in listOf("purchased","replacement_pending")) {
            OutlinedTextField(itemTotal,{itemTotal=it.filter{ch->ch.isDigit()||ch=='.'}},label={Text("Actual item total (₱)")},supportingText={Text("Correct this if the shelf or cashier price changed.")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true,modifier=Modifier.fillMaxWidth())
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Button(onClick={onAction("found",JSONObject().put("item_id",id).put("name",original.optString("item_name")).put("quantity",quantity).put("actual_total",itemTotal))},enabled=!busy&&validTotal!=null,modifier=Modifier.weight(1f).heightIn(min = 52.dp)){Text(if(status=="found")"✓ Available" else "Available")}
                OutlinedButton(onClick={onAction("unavailable",JSONObject().put("item_id",id))},enabled=!busy,modifier=Modifier.weight(1f).heightIn(min = 52.dp)){Text(if(status in listOf("unavailable","removed"))"✓ Unavailable" else "Unavailable")}
            }
            if(status=="found"&&validTotal!=null&&kotlin.math.abs(validTotal-savedCents/100.0)>.004)Button(onClick={onAction("price",JSONObject().put("item_id",id).put("name",original.optString("item_name")).put("quantity",quantity).put("actual_total",itemTotal))},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text("Save corrected price")}
        }
        if(status in listOf("unavailable","replacement_rejected")){OutlinedTextField(replacement,{replacement=it},label={Text("Agreed replacement")},modifier=Modifier.fillMaxWidth());OutlinedTextField(replacementTotal,{replacementTotal=it},label={Text("Replacement total (₱)")},modifier=Modifier.fillMaxWidth(),singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal));Button(onClick={onAction("replacement",JSONObject().put("item_id",id).put("name",replacement).put("quantity",quantity).put("actual_total",replacementTotal))},enabled=!busy&&replacement.isNotBlank()&&replacementTotal.toDoubleOrNull()!=null){Text("Send replacement for confirmation")}}
    } }
}

@Composable private fun ReviewPage(s:JSONObject,busy:Boolean,onContinue:()->Unit) {
    val pricing=s.optJSONObject("pricing")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text("Review the confirmed items before opening Store Payment.")
        if(pricing!=null)ElevatedCard { Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){SummaryRow("Actual items total",pricing.optLong("actual_cents"));SummaryRow("AYOO markup (${pricing.optInt("markup_basis_points")/100.0}%)",pricing.optLong("markup_cents"));SummaryRow("Delivery fee",pricing.optLong("delivery_cents"));if(pricing.optLong("tip_cents")>0)SummaryRow("Tip",pricing.optLong("tip_cents"));HorizontalDivider();SummaryRow("Customer total",pricing.optLong("customer_total_cents"),true);if(pricing.optLong("prepaid_cents")>0)SummaryRow("Paid online",pricing.optLong("prepaid_cents"));if(pricing.optLong("cod_due_cents")>0)SummaryRow(if(s.optString("payment_method")=="cod")"Cash due at delivery" else "Online adjustment needed",pricing.optLong("cod_due_cents"),true);if(pricing.optLong("refund_to_ayoo_pay_cents")>0)Text("Refund to AYOO Pay: ${peso(pricing.optLong("refund_to_ayoo_pay_cents"))}",color=MaterialTheme.colorScheme.primary);if(pricing.optLong("absorbed_cents")>0)Text("AYOO absorbed ${peso(pricing.optLong("absorbed_cents"))} of the small difference.")} }
        Button(onClick=onContinue,enabled=!busy,modifier=Modifier.fillMaxWidth().height(52.dp)){Text("Continue to Store Payment")}
    }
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
@Composable private fun StatusPill(text:String){Surface(shape=RoundedCornerShape(10.dp),color=MaterialTheme.colorScheme.primaryContainer){Text(text,Modifier.padding(horizontal=14.dp,vertical=8.dp),color=MaterialTheme.colorScheme.onPrimaryContainer)}}
@Composable private fun Money(cents:Long){Text(peso(cents),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)}
@Composable private fun SummaryRow(label:String,cents:Long,strong:Boolean=false){Row(Modifier.fillMaxWidth()){Text(label,Modifier.weight(1f),fontWeight=if(strong)FontWeight.Bold else FontWeight.Normal);Text(peso(cents),fontWeight=if(strong)FontWeight.Bold else FontWeight.Normal)}}
@Composable private fun statusColor(status:String)=when(status){"found","replacement_approved","purchased"->MaterialTheme.colorScheme.primary;"removed"->MaterialTheme.colorScheme.error;else->MaterialTheme.colorScheme.tertiary}
private fun statusLabel(status:String)=when(status){"found"->"Found";"removed"->"Unavailable — Removed";"replacement_approved"->"Unavailable — Replaced";"purchased"->"Purchased";"unavailable"->"Unavailable — waiting for decision";"replacement_pending"->"Replacement waiting for customer";else->"Check item"}
private fun peso(cents:Long)="₱%,.2f".format(cents/100.0)
private fun cleanShoppingMessage(message:String?):String {
    val raw=message?:"Connection interrupted. Your saved progress is safe; refresh before paying."
    if(raw.contains("rider_session_replaced",true)||raw.contains("currently online",true)||raw.contains("test_device_changed",true))return "Refreshing this delivery. Please try again."
    return raw.substringAfter(": ").replace('_',' ')
}
