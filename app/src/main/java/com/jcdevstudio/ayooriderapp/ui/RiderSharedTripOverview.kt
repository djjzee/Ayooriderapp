package com.jcdevstudio.ayooriderapp.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jcdevstudio.ayooriderapp.model.RiderOrder
import org.json.JSONObject

@Composable
internal fun RiderSharedTripOverview(trip: JSONObject, orders: List<RiderOrder>, compact: Boolean = false) {
    val stops = trip.optJSONArray("stops") ?: return
    val ids = buildSet { for (i in 0 until stops.length()) add(stops.getJSONObject(i).optLong("order_id")) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (trip.optString("state") == "exception") {
            Text("Delivery timing needs attention. Follow the stop order and contact AYOO if needed.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            orders.filter { it.id in ids }.take(2).forEach { order ->
                Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(8.dp)) {
                        Text(order.orderNo, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(order.status.replace('_', ' '), fontSize = 11.sp)
                        Text("₱${"%.2f".format(order.riderEarning)}", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().heightIn(max = if (compact) 100.dp else 220.dp).verticalScroll(rememberScrollState())) {
            for (i in 0 until stops.length()) {
                val stop = stops.getJSONObject(i)
                val state = stop.optString("state")
                val next = trip.optJSONObject("next_stop")?.optInt("sequence_no") == stop.optInt("sequence_no")
                val prefix = when { state == "done" -> "Done"; state == "skipped" -> "Skipped"; next -> "Next"; else -> "${i + 1}" }
                Text("$prefix · ${if (stop.optString("kind") == "pickup") "Pickup" else "Deliver"} ${stop.optString("order_no")}",
                    fontSize = 12.sp, fontWeight = if (next) FontWeight.Bold else FontWeight.Normal,
                    color = if (next) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 3.dp))
            }
        }
    }
}
