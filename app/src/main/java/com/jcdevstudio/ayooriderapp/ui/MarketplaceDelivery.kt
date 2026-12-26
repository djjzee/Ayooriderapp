package com.jcdevstudio.ayooriderapp.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.jcdevstudio.ayooriderapp.core.network.RiderApiClient
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private fun peso(value: Long) = String.format(Locale.US,"₱%,.2f", value / 100.0)
private fun JSONArray?.rows(): List<JSONObject> = if (this == null) emptyList() else List(length()) { getJSONObject(it) }

internal class MarketplaceBoard(val token: String?, private val scope: CoroutineScope) {
    var snapshot by mutableStateOf<JSONObject?>(null)
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    private var revision = 0
    val active get() = snapshot?.optJSONObject("active")
    val enabled get() = snapshot?.optBoolean("enabled") == true
    val offers get() = snapshot?.optJSONArray("offers").rows()

    suspend fun refresh() {
        val version = ++revision
        if (token == null) return
        try {
            val data = RiderApiClient.marketplace(token,"board")
            if (version == revision) { snapshot = data; error = null }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { if (version == revision) error = "Marketplace unavailable. Tap Refresh to retry." }
    }

    fun update(action: String, input: JSONObject, done: () -> Unit = {}) {
        if (token == null || busy) return
        busy = true
        revision++
        scope.launch {
            try {
                val response = RiderApiClient.marketplace(token, action, input)
                if (action == "preference") snapshot = JSONObject(snapshot.toString())
                    .put("enabled",response.getBoolean("enabled")).put("offers",JSONArray())
                done()
                refresh()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { refresh(); error = e.message ?: "Please refresh and retry." }
            finally { busy = false }
        }
    }
}

@Composable
internal fun rememberMarketplaceBoard(token: String?): MarketplaceBoard {
    val scope = rememberCoroutineScope()
    val board = remember(token) { MarketplaceBoard(token,scope) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    LaunchedEffect(board,lifecycle) {
        var lastOffer = 0L
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                if (!board.busy) board.refresh()
                val id = board.offers.firstOrNull()?.optLong("id") ?: 0L
                if (id != 0L && id != lastOffer) {
                    android.widget.Toast.makeText(context,"Marketplace delivery available in Jobs",android.widget.Toast.LENGTH_SHORT).show()
                    lastOffer = id
                }
                delay(if (board.enabled || board.active != null) 20000L else 60000L)
            }
        }
    }
    return board
}

@Composable
internal fun MarketplacePreference(board: MarketplaceBoard) {
    RiderBookingSwitchRow("Marketplace Delivery","Seller pickups · active jobs continue when off",board.enabled,
        enabled = board.snapshot != null && !board.busy) {
        board.update("preference",JSONObject().put("enabled",it))
    }
    board.error?.let { Text(it,Modifier.padding(12.dp),color=MaterialTheme.colorScheme.error) }
}

@Composable
internal fun MarketShortcut(board: MarketplaceBoard, active: Boolean, open: () -> Unit) {
    TextButton(onClick=open, modifier=Modifier.fillMaxWidth()) {
        Text(if (active && board.active != null) "Marketplace · Active delivery"
            else if (board.active != null) "Marketplace · View current trip"
            else "Marketplace Delivery · "+board.offers.size+" available")
    }
}

@Composable
internal fun MarketJobs(board: MarketplaceBoard, active: Boolean, onAccepted: () -> Unit,
                        onMap: (Double,Double,String) -> Unit) {
    val scope = rememberCoroutineScope()
    val current = board.active
    val jobs = if (current != null) listOf(current) else if (active) emptyList() else board.offers
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            TextButton(onClick={scope.launch { board.refresh() }}, enabled=!board.busy) { Text("Refresh") }
            board.error?.let { Text(it,color=MaterialTheme.colorScheme.error) }
            if (jobs.isEmpty()) Text(if (active) "No active Marketplace delivery." else "No eligible Marketplace jobs nearby.")
        }
        items(jobs.size,key={jobs[it].getLong("id")}) { i ->
            val job=jobs[i]
            val id=job.getLong("id")
            val state=job.getString("status")
            var failure by remember(id) { mutableStateOf(false) }
            var reason by remember(id) { mutableStateOf("") }
            var confirm by remember(id) { mutableStateOf(false) }
            fun act(action:String, next:String="", note:String="") {
                board.update(action,JSONObject().put("id",id).put("next",next).put("note",note)) {
                    if(action=="accept") onAccepted()
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                    Text("MARKETPLACE DELIVERY · #"+id,style=MaterialTheme.typography.labelLarge)
                    Text(job.getString("store_name"),style=MaterialTheme.typography.titleLarge)
                    Text("Pickup · "+job.getString("pickup"))
                    Text("Deliver · "+job.getString("destination"))
                    Text(String.format(Locale.US,"%.1f km · ",job.getDouble("distance_m")/1000)+peso(job.getLong("earning_cents"))+" earnings")
                    job.optJSONArray("items").rows().forEach { p -> Text(p.getString("qty")+" × "+p.getString("name")+" · "+p.getString("label")) }
                    Text("Paid directly to seller · Do not collect cash")
                    if (state=="waiting") {
                        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                            Button(onClick={act("accept")},enabled=!board.busy) { Text("Accept") }
                            OutlinedButton(onClick={act("decline")},enabled=!board.busy) { Text("Decline") }
                        }
                    } else {
                        Text(state.replace('_',' ').uppercase())
                        val pickup = state=="accepted" || state=="arrived"
                        TextButton(onClick={onMap(job.getDouble(if(pickup)"pickup_lat" else "lat"),
                            job.getDouble(if(pickup)"pickup_lng" else "lng"),if(pickup)"Store" else "Delivery")}) { Text("Open directions") }
                        val next=when(state) {
                            "accepted" -> "arrived" to "Arrived at store"
                            "arrived" -> "picked_up" to "Picked up"
                            "picked_up" -> "on_the_way" to "On the way"
                            "on_the_way" -> "delivered" to "Delivered"
                            else -> null
                        }
                        if(next!=null)Button(onClick={if(next.first=="delivered")confirm=true else act("rider_status",next.first)},enabled=!board.busy) { Text(next.second) }
                        if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Package delivered?")},
                            confirmButton={TextButton(onClick={confirm=false;act("rider_status","delivered")}){Text("Confirm")}},
                            dismissButton={TextButton(onClick={confirm=false}){Text("Back")}})
                        TextButton(onClick={failure=!failure}) { Text("Report failed delivery") }
                        if(failure) {
                            OutlinedTextField(value=reason,onValueChange={reason=it.take(600)},label={Text("Reason and package location")})
                            OutlinedButton(onClick={act("rider_status","failed",reason)},enabled=reason.isNotBlank()&&!board.busy){Text("Confirm failed delivery")}
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MarketHistory(board: MarketplaceBoard) {
    var before by remember { mutableStateOf(0L) }
    var rows by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var error by remember { mutableStateOf(false) }
    LaunchedEffect(board,before) {
        val token=board.token ?: return@LaunchedEffect
        try { rows=RiderApiClient.marketplace(token,"rider_history",before=before).optJSONArray("orders").rows(); error=false }
        catch(e:CancellationException){throw e}
        catch(_:Exception){error=true}
    }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Text("Marketplace earnings",style=MaterialTheme.typography.titleLarge)
            val summary=board.snapshot?.optJSONObject("summary")
            Text(if(summary==null)"Unavailable" else peso(summary.optLong("earnings"))+" · "+summary.optInt("completed")+" delivered")
            Text("Gross rider earnings · settlement pending")
            if(error) Text("Could not load delivery history.")
        }
        items(rows.size) { i ->
            val row=rows[i]
            Text("#"+row.getLong("id")+" · "+row.getString("store_name")+" · "+row.getString("status").replace('_',' '))
            Text(row.getString("updated_at")+if(row.getString("status")=="delivered") " · "+peso(row.getLong("earning_cents")) else "")
        }
        item {
            if(rows.size==50)TextButton(onClick={before=rows.last().getLong("id")}){Text("Older deliveries")}
            if(before>0)TextButton(onClick={before=0L}){Text("Latest deliveries")}
        }
    }
}
