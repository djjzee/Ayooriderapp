package com.jcdevstudio.ayooriderapp.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jcdevstudio.ayooriderapp.R
import com.jcdevstudio.ayooriderapp.ui.theme.AyooBrandLogoPink
import com.jcdevstudio.ayooriderapp.ui.theme.AyooTheme

internal enum class RegistrationPage(val section: String, val title: String) {
    Welcome("", "Welcome sa AYOO!"),
    Services("Welcome", "Paano ka kikita?"),
    Agreement("Welcome", "Application terms"),
    Vehicle("Vehicle", "Ano ang sasakyan mo?"),
    Opportunities("Vehicle", "Mga booking para sa ’yo"),
    Affiliation("Vehicle", "Paano ka sasali?"),
    Personal("Details", "Personal details"),
    Account("Details", "Secure your account"),
    Address("Details", "Address and vehicle"),
    Records("Documents", "Verification"),
    Identity("Documents", "Driver’s license"),
    Photos("Documents", "Vehicle photos"),
    Review("Review", "Check your application")
}

// Display only. Preserve the registration API's vehicle codes, including crossover for SUV.
internal data class RegistrationVehicle(val code: String, @DrawableRes val icon: Int, val services: List<String>)

private val deliveries = listOf("Food", "Mart", "Pharmacy", "Pabili", "Express")
private val cargo = listOf("Express", "Marketplace")
internal val registrationVehicles = listOf(
    RegistrationVehicle("Motorcycle", R.drawable.ic_registration_motorcycle, deliveries + listOf("Ride", "Marketplace")),
    RegistrationVehicle("Bicycle", R.drawable.ic_registration_bicycle, deliveries + "Marketplace"),
    RegistrationVehicle("sedan", R.drawable.ic_registration_sedan, listOf("Express", "Ride")),
    RegistrationVehicle("crossover", R.drawable.ic_registration_suv, listOf("Express", "Ride")),
    RegistrationVehicle("minivan", R.drawable.ic_registration_minivan, cargo),
    RegistrationVehicle("pickup", R.drawable.ic_registration_pickup, listOf("Express")),
    RegistrationVehicle("cargo_van", R.drawable.ic_registration_cargo_van, cargo),
    RegistrationVehicle("long_van", R.drawable.ic_registration_long_van, cargo)
)

@Composable
private fun PartnerMark(size: Int) {
    Image(painterResource(R.drawable.ayoo_launcher_art), null,
        Modifier.size(size.dp).background(AyooBrandLogoPink, RoundedCornerShape((size / 4).dp)))
}

@Composable
internal fun RegistrationFrame(
    page: RegistrationPage, title: String, busy: Boolean, canAdvance: Boolean,
    action: String, error: String?, upload: Float?, onBack: () -> Unit, onNext: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val welcome = page == RegistrationPage.Welcome
    Surface(Modifier.fillMaxSize(), color = scheme.background, contentColor = scheme.onBackground) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().weight(1f)) {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, enabled = !busy) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, if (welcome) "Back to login" else "Back")
                    }
                    if (!welcome) {
                        PartnerMark(28)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("AYOO Partner", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (!welcome) Text("${page.ordinal} / ${RegistrationPage.Review.ordinal}",
                        style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                }
                if (!welcome) {
                    LinearProgressIndicator(progress = { page.ordinal.toFloat() / RegistrationPage.Review.ordinal },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        color = AyooTheme.colors.progressActive, trackColor = scheme.outlineVariant)
                }
                key(page) {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (welcome) PartnerMark(68)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (welcome) "RIDER & DRIVER PARTNERS" else page.section.uppercase(),
                                color = AyooTheme.colors.navigationActive, style = MaterialTheme.typography.labelLarge,
                                letterSpacing = 1.3.sp, fontWeight = FontWeight.Bold)
                            Text(title, fontSize = if (welcome) 32.sp else 26.sp, lineHeight = 34.sp,
                                fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                        }
                        content()
                    }
                }
            }
            Surface(color = scheme.surface) {
                Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    error?.let {
                        Text(it, color = scheme.error, style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.heightIn(max = 72.dp).verticalScroll(rememberScrollState())
                                .semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    upload?.let {
                        Text(if (it >= 1f) "Processing application…" else "Uploading ${(it * 100).toInt()}%")
                        LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth(), color = AyooTheme.colors.progressActive)
                    }
                    Button(onClick = onNext, enabled = !busy && canAdvance,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = MaterialTheme.shapes.medium) {
                        Text(action, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        if (!busy && page != RegistrationPage.Review) {
                            Spacer(Modifier.width(10.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RegistrationSummary(rows: List<Pair<String, String>>, numbered: Boolean = false) {
    Surface(shape = MaterialTheme.shapes.large, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            rows.forEachIndexed { index, (heading, detail) ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (numbered) {
                        Box(Modifier.size(34.dp).background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.small),
                            contentAlignment = Alignment.Center) {
                            Text("${index + 1}", color = AyooTheme.colors.navigationActive, fontWeight = FontWeight.Bold)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(heading, fontWeight = FontWeight.SemiBold)
                        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PartnerWelcome() {
    Text("Maghatid ng orders, magdala ng parcels o magsakay ng pasahero sa inyong lugar.")
    RegistrationSummary(listOf(
        "Piliin ang sasakyan" to "Alamin kung anong bookings ang puwede sa iyo.",
        "Ihanda ang requirements" to "Kunan ng litrato ang mga dokumento at sasakyan mo.",
        "Ipadala para sa review" to "Kapag approved na, piliin ang bookings mo sa Settings."
    ), numbered = true)
}

@Composable
internal fun PartnerServices() {
    Text("Mula sa maliliit na order hanggang sa malalaking padala, may iba’t ibang trabaho sa AYOO.")
    RegistrationSummary(listOf(
        "Food, Mart at Pharmacy" to "I-pick up ang pagkain, groceries o gamot sa tindahan at ihatid sa customer.",
        "Pabili" to "Mamalengke o bumili ng items para sa customer at ihatid ang mga ito.",
        "Express" to "Maghatid ng dokumento, parcel o kargang kasya sa sasakyan mo.",
        "Marketplace" to "I-deliver ang produkto mula sa seller papunta sa buyer.",
        "Ride" to "Magsakay ng pasahero mula pickup hanggang destination. Kailangan ng hiwalay na Ride approval."
    ))
    Text("Depende sa sasakyan, lugar at demand ang bookings at kita.", style = MaterialTheme.typography.bodyMedium)
}

@Composable
internal fun PartnerAgreement(accepted: Boolean, onChange: (Boolean) -> Unit) {
    Text("Basahin bago magpatuloy sa registration.")
    RegistrationSummary(listOf(
        "Tamang impormasyon" to "Totoo ang ibibigay kong detalye at may pahintulot akong gamitin ang sasakyang irerehistro ko.",
        "Pag-verify ng application" to "Gagamitin ng AYOO ang contact details, address pin, ID, mga larawan at dokumento ko para suriin ang application at i-verify ang aking pagkakakilanlan.",
        "Kaligtasan sa biyahe" to "Susundin ko ang mga patakaran sa kalsada at tatanggap lang ako ng bookings na aprubado para sa akin at sa sasakyan ko."
    ))
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) {
        Row(Modifier.fillMaxWidth().toggleable(accepted, role = Role.Checkbox, onValueChange = onChange)
            .heightIn(min = 56.dp).padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Checkbox(accepted, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary))
            Text("Nabasa ko at sumasang-ayon ako sa application terms at pag-verify ng mga detalye ko.",
                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun PartnerVehicles(selected: String, onSelect: (String) -> Unit) {
    Text("Pumili para makita ang puwedeng bookings.")
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        registrationVehicles.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { vehicle ->
                    val active = selected == vehicle.code
                    Surface(modifier = Modifier.weight(1f).fillMaxHeight(), shape = MaterialTheme.shapes.large,
                        color = if (active) scheme.primaryContainer else scheme.surface,
                        border = if (active) BorderStroke(2.dp, AyooTheme.colors.navigationActive)
                            else BorderStroke(1.dp, scheme.outlineVariant)) {
                        Column(Modifier.selectable(active, role = Role.RadioButton, onClick = { onSelect(vehicle.code) })
                            .padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween) {
                                Icon(painterResource(vehicle.icon), null, Modifier.size(40.dp, 29.dp),
                                    tint = if (active) AyooTheme.colors.navigationActive else scheme.onSurface)
                                RadioButton(active, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = AyooTheme.colors.navigationActive))
                            }
                            Text(partnerVehicleLabel(vehicle.code), fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PartnerOpportunities(vehicle: RegistrationVehicle) {
    val label = partnerVehicleLabel(vehicle.code)
    val seats = when (vehicle.code) {
        "Motorcycle" -> "1 pasahero"
        "sedan" -> "hanggang 4 na pasahero"
        else -> "hanggang 6 na pasahero"
    }
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(painterResource(vehicle.icon), null, tint = AyooTheme.colors.navigationActive)
            Column {
                Text(label, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(if (vehicle.code == "Bicycle") "Valid ID at litrato ng bisikleta. Walang OR/CR na kailangan."
                    else "Lisensya, OR/CR at litrato ng sasakyan", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        vehicle.services.forEach { service ->
            val detail = when (service) {
                "Food" -> "Pagkain at inumin"
                "Mart" -> "Groceries"
                "Pharmacy" -> "Order sa botika"
                "Pabili" -> "Bili at hatid"
                "Express" -> if (vehicle.code == "Bicycle") "Maliliit na padala" else "Parcel at padala"
                "Ride" -> "$seats, may hiwalay na approval"
                else -> "Produkto ng seller"
            }
            Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.CheckCircle, null, Modifier.size(20.dp), tint = AyooTheme.colors.success)
                Text(service, Modifier.weight(0.42f), fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(detail, Modifier.weight(0.58f), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    Text("Pagkatapos ma-approve, puwede mong i-on o i-off sa Settings ang mga serbisyong available sa lugar mo.",
        style = MaterialTheme.typography.bodyMedium)
}
