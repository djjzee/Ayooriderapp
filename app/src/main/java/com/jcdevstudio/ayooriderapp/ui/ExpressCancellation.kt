package com.jcdevstudio.ayooriderapp.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.jcdevstudio.ayooriderapp.core.network.RiderApiClient
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.util.Locale

private val releaseReasons = linkedMapOf(
    "unreachable" to "Customer unreachable",
    "wrong_pickup" to "Incorrect pickup location",
    "oversized" to "Parcel too large",
    "unsafe" to "Unsafe or prohibited item",
    "customer_request" to "Customer asked me to cancel",
    "emergency" to "Emergency or breakdown",
    "mistake" to "Accepted by mistake",
    "other" to "Other"
)

@Composable
internal fun ExpressReleaseButton(bookingId: Long, busy: Boolean, release: (String) -> Unit) {
    var open by remember(bookingId) { mutableStateOf(false) }
    var reason by remember(bookingId) { mutableStateOf("") }
    OutlinedButton(
        onClick = { reason = ""; open = true }, enabled = !busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    ) { Text("Cancel my pickup", color = MaterialTheme.colorScheme.error) }
    if (open && !busy) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Release EX-$bookingId?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("AYOO will find another driver. This counts toward your cancellation rate unless exempted after review. No fee.")
                Text("Only release if you have not collected the parcel or any cash.",
                    Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.titleSmall)
                releaseReasons.forEach { (code, title) ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                        selected = reason == code, role = Role.RadioButton, onClick = { reason = code }
                    ), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = reason == code, onClick = null)
                        Text(title, Modifier.padding(start = 10.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = reason in releaseReasons, onClick = { open = false; release(reason) }) {
                Text("Release pickup", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text("Keep job") } }
    )
}

@Composable
internal fun ExpressCancellationStats(token: String?, refresh: Int) {
    if (token.isNullOrBlank()) return
    var result by remember(token) { mutableStateOf<JSONObject?>(null) }
    var failed by remember(token) { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(token, refresh, retry) {
        failed = false
        try { result = RiderApiClient.express(token, "performance") }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed = true }
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Express cancellation rate · 30 days", style = MaterialTheme.typography.titleMedium)
            val row = result
            when {
                failed -> TextButton(onClick = { retry++ }) { Text("Could not load · Retry") }
                row == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                else -> {
                    val total = row.optInt("total")
                    val cancelled = row.optInt("cancelled")
                    Text(if (total == 0) "No completed or cancelled jobs yet" else
                        String.format(Locale.US, "%.2f%% · %s", row.optDouble("rate"), row.optString("label")),
                        style = MaterialTheme.typography.titleLarge)
                    Text("$cancelled cancelled · ${total - cancelled} delivered")
                    Text(if (total < 20) "Rating starts at 20 outcomes. Declines and exempt cases are excluded."
                        else "Declines and exempt cases are excluded. Monitoring only.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
