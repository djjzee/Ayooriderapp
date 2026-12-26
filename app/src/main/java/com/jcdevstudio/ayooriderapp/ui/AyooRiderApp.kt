package com.jcdevstudio.ayooriderapp.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings as SettingsIcon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.jcdevstudio.ayooriderapp.R
import com.jcdevstudio.ayooriderapp.core.image.ImageUploadOptimizer
import com.jcdevstudio.ayooriderapp.core.config.AppEnvironment
import com.jcdevstudio.ayooriderapp.core.location.RiderLocationSyncState
import com.jcdevstudio.ayooriderapp.core.location.RiderLocationService
import com.jcdevstudio.ayooriderapp.core.location.rememberRiderLocationSync
import com.jcdevstudio.ayooriderapp.core.network.RiderApiClient
import com.jcdevstudio.ayooriderapp.core.network.RiderBookingType
import com.jcdevstudio.ayooriderapp.core.network.RiderBookingTypes
import com.jcdevstudio.ayooriderapp.core.network.RiderGoogleRegistrationRequired
import com.jcdevstudio.ayooriderapp.core.network.RiderOrderMessage
import com.jcdevstudio.ayooriderapp.core.network.ProfilePhotoClient
import com.jcdevstudio.ayooriderapp.core.notification.RiderPush
import com.jcdevstudio.ayooriderapp.data.session.RiderSessionManager
import com.jcdevstudio.ayooriderapp.ui.theme.AyooTheme
import com.jcdevstudio.ayooriderapp.ui.theme.AyooThemeMode
import com.jcdevstudio.ayooriderapp.model.RiderDashboard
import com.jcdevstudio.ayooriderapp.model.RiderFinanceData
import com.jcdevstudio.ayooriderapp.model.RiderOrder
import com.jcdevstudio.ayooriderapp.model.RiderPabiliJob
import com.jcdevstudio.ayooriderapp.model.RiderPharmacyJob
import org.maplibre.android.geometry.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

private val AyooPink: Color @Composable get() = MaterialTheme.colorScheme.primary
private val AyooPinkDeep: Color @Composable get() = MaterialTheme.colorScheme.primary
private val AyooPinkSoft: Color @Composable get() = MaterialTheme.colorScheme.primaryContainer
private val AyooPurple: Color @Composable get() = MaterialTheme.colorScheme.secondary
private val AyooPurpleDark: Color @Composable get() = MaterialTheme.colorScheme.onPrimaryContainer
private val AyooGreen: Color @Composable get() = AyooTheme.colors.success
private val AyooOrange: Color @Composable get() = AyooTheme.colors.warning
private val AyooSuccessFilled: Color @Composable get() = AyooTheme.colors.successFilled
private val AyooWarningFilled: Color @Composable get() = AyooTheme.colors.warningFilled
private val AyooDark: Color @Composable get() = MaterialTheme.colorScheme.onSurface
private val AyooMuted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val AyooOutline: Color @Composable get() = MaterialTheme.colorScheme.outline
private val AyooBackground: Color @Composable get() = MaterialTheme.colorScheme.background

@Composable
private fun ayooOutlinedTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = AyooTheme.colors.inputBackground,
    unfocusedContainerColor = AyooTheme.colors.inputBackground,
    disabledContainerColor = AyooTheme.colors.disabledBackground,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    disabledTextColor = AyooTheme.colors.disabledForeground,
    focusedBorderColor = AyooTheme.colors.inputFocusBorder,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    disabledBorderColor = MaterialTheme.colorScheme.outlineVariant,
    cursorColor = AyooTheme.colors.inputFocusBorder,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedPlaceholderColor = AyooTheme.colors.inputHint,
    unfocusedPlaceholderColor = AyooTheme.colors.inputHint
)

private enum class RiderTab(val label: String) {
    HOME("Home"),
    AVAILABLE("Deliveries"),
    ACTIVE("Active"),
    EARNINGS("Earnings"),
    ACCOUNT("Account")
}

private enum class RiderAccountPage(val title: String) {
    OVERVIEW("Account"), PROFILE("Personal information"), VEHICLES("Vehicles & Express"),
    SETTINGS("Settings"), DEVICE("Shopping device approval")
}

@Composable
fun AyooRiderApp(
    themeMode: AyooThemeMode,
    darkMode: Boolean,
    onThemeModeChanged: (AyooThemeMode) -> Unit
) {
    val context = LocalContext.current
    val session = remember { RiderSessionManager(context) }
    var showingSplash by remember { mutableStateOf(true) }
    var loggedIn by remember { mutableStateOf(session.isLoggedIn) }

    val updateCall by com.jcdevstudio.ayooriderapp.calling.CallEngine.view.collectAsState()
    com.jcdevstudio.ayooriderapp.core.update.AyooAppUpdates(
        screenSafe = !showingSplash && !updateCall.active && !updateCall.incoming && !updateCall.starting,
        verifyWorkSafe = {
            val token = session.token
            if (token == null) true else {
                val dashboard = RiderApiClient.loadDashboard(token)
                session.token == token && session.rider()?.onlineStatus == "offline" && com.jcdevstudio.ayooriderapp.core.update.UpdatePolicy.riderSafe(
                    dashboard.rider.onlineStatus, dashboard.stats.activeDeliveries
                )
            }
        }
    )

    val expiredToken by RiderApiClient.expiredSessionToken.collectAsState()
    LaunchedEffect(expiredToken) {
        if (expiredToken != null && expiredToken == session.token) {
            com.jcdevstudio.ayooriderapp.calling.CallEngine.end(message="Your rider session moved or expired.")
            session.clear(); loggedIn = false
            Toast.makeText(context, "Session ended. Another phone may have gone online with this rider account.", Toast.LENGTH_LONG).show()
        }
    }
    LaunchedEffect(loggedIn) {
        while (loggedIn) {
            val token = session.token ?: break
            runCatching { RiderApiClient.checkSession(token) }
            withContext(Dispatchers.IO) { RiderPush.pruneCompleted(context) }
            delay(5_000)
        }
    }
    LaunchedEffect(Unit) {
        delay(850)
        showingSplash = false
    }

    when {
        showingSplash -> RiderSplash()
        !loggedIn -> RiderLogin(session) { loggedIn = true }
        else -> RiderMain(session, themeMode, darkMode, onThemeModeChanged) { loggedIn = false }
    }
}

@Composable
private fun RiderSplash() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Supplied artwork is white on transparent; draw directly on the splash background.
            Image(
                painter = painterResource(R.drawable.ayoo_rider_splash_logo),
                contentDescription = "AYOO Rider",
                modifier = Modifier.size(240.dp),
                contentScale = ContentScale.Fit
            )
            Spacer(Modifier.height(18.dp))
            Text("AYOO RIDER", color = MaterialTheme.colorScheme.onPrimary, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Text("Deliver more. Worry less.", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = .84f), fontSize = 13.sp)
            Spacer(Modifier.height(20.dp))
            CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
        }
    }
}

@Composable
internal fun RiderLogin(session: RiderSessionManager, onLoggedIn: () -> Unit) {
    var registerMode by remember { mutableStateOf(false) }
    var googleRegistration by remember { mutableStateOf<RiderGoogleRegistrationRequired?>(null) }
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    com.jcdevstudio.ayooriderapp.core.update.DeferAppUpdates(registerMode)
    if (registerMode) {
        RiderRegister(onBack = { googleRegistration?.let { identifier = it.email }; registerMode = false; googleRegistration = null }, googleRegistration = googleRegistration)
        return
    }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    androidx.compose.runtime.DisposableEffect(context) {
        val activity = generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }
            .filterIsInstance<android.app.Activity>().firstOrNull()
        val window = activity?.window
        val previousMode = window?.attributes?.softInputMode
        window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
        onDispose { previousMode?.let { window?.setSoftInputMode(it) } }
    }
    var passwordVisible by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    com.jcdevstudio.ayooriderapp.core.update.DeferAppUpdates(loading)
    var error by remember { mutableStateOf<String?>(null) }

    val loginAction: () -> Unit = {
        if (identifier.isBlank() || password.isBlank()) {
            error = "Enter your rider email/phone and password."
        } else {
            loading = true
            scope.launch {
                try {
                    val result = RiderApiClient.login(identifier.trim(), password)
                    session.save(result)
                    error = null
                    onLoggedIn()
                } catch (e: Exception) {
                    error = riderFriendlyError(e)
                } finally {
                    loading = false
                }
            }
        }
        Unit
    }

    val googleLoginAction: () -> Unit = {
        loading = true
        scope.launch {
            try {
                val result = RiderApiClient.loginWithGoogle(ayooGoogleIdToken(context))
                session.save(result)
                error = null
                onLoggedIn()
            } catch (e: RiderGoogleRegistrationRequired) {
                googleRegistration = e
                error = null
                registerMode = true
            } catch (e: Exception) {
                error = riderFriendlyError(e)
            } finally {
                loading = false
            }
        }
    }
    RiderCustomerStyleLogin(
        identifier=identifier,onIdentifierChange={identifier=it;error=null},
        password=password,onPasswordChange={password=it;error=null},
        passwordVisible=passwordVisible,onPasswordVisibilityChange={passwordVisible=!passwordVisible},
        loading=loading,error=error,onLogin=loginAction,onGoogleLogin=googleLoginAction,
        onRegister={registerMode=true}
    )
    return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AyooBackground)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = (-125).dp, y = (-135).dp)
                .size(285.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = .48f),
                            MaterialTheme.colorScheme.primary.copy(alpha = .08f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 190.dp, y = (-90).dp)
                .size(380.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = .18f))
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 145.dp, y = 170.dp)
                .size(310.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = .24f))
        )

        BoxWithConstraints(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
        ) {
            val density = LocalDensity.current
            val availableHeight = maxHeight
            val compact = availableHeight < 760.dp
            // Keep the form anchored when the keyboard overlays the login screen.
            val allowScroll = density.fontScale > 1.3f || maxHeight < 500.dp
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier.fillMaxSize()
                    .then(if (allowScroll) Modifier.verticalScroll(scrollState) else Modifier)
                    .padding(horizontal = 24.dp, vertical = if (compact) 8.dp else 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (allowScroll) Arrangement.Top else Arrangement.Center
            ) {
                run {
                    if (availableHeight >= 640.dp || error == null) {
                        Image(
                            painter = painterResource(R.drawable.ayoo_launcher_art),
                            contentDescription = "AYOO Rider logo",
                            modifier = Modifier.size(if (availableHeight < 640.dp) 64.dp else 88.dp),
                            contentScale = ContentScale.Fit
                        )
                        Spacer(Modifier.height(if (compact) 8.dp else 16.dp))
                    }
                    Text(
                        "Log in to start receiving bookings.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(if (compact) 12.dp else 20.dp))
                }
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
            ) {
                OutlinedTextField(
                    value = identifier,
                    onValueChange = { identifier = it; error = null },
                    placeholder = { Text("Email or phone") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Email,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ayooOutlinedTextFieldColors()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    placeholder = { Text("Password") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                painterResource(
                                    if (passwordVisible) R.drawable.ic_ayoo_visibility
                                    else R.drawable.ic_ayoo_visibility_off
                                ),
                                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ayooOutlinedTextFieldColors()
                )
                TextButton(
                    onClick = {
                        error = "Password recovery is handled by AYOO Rider Support."
                    },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Forgot password?", color = AyooTheme.colors.promotional, fontWeight = FontWeight.Bold)
                }
                error?.let { message ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            message,
                            modifier = Modifier.fillMaxWidth().padding(13.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
                Button(
                    onClick = loginAction,
                    enabled = !loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = AyooTheme.colors.disabledBackground
                    )
                ) {
                    if (loading) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(21.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Log In", fontWeight = FontWeight.Black, fontSize = 17.sp)
                        Spacer(Modifier.size(8.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                    Text("OR", modifier = Modifier.padding(horizontal = 14.dp), color = AyooMuted, fontWeight = FontWeight.Bold)
                    HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                }

                OutlinedButton(
                    onClick = {
                        loading = true
                        scope.launch {
                            try {
                                val result = RiderApiClient.loginWithGoogle(ayooGoogleIdToken(context))
                                session.save(result)
                                error = null
                                onLoggedIn()
                            } catch (e: RiderGoogleRegistrationRequired) {
                                googleRegistration = e
                                error = null
                                registerMode = true
                            } catch (e: Exception) {
                                error = riderFriendlyError(e)
                            } finally {
                                loading = false
                            }
                        }
                    },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("G", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Black, fontSize = 21.sp)
                    Spacer(Modifier.size(12.dp))
                    Text("Continue with Google", fontWeight = FontWeight.SemiBold, color = AyooDark, fontSize = 15.sp)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("New to AYOO?", color = AyooMuted, fontSize = 14.sp)
                    TextButton(onClick = { registerMode = true }) {
                        Text("Register as Rider Partner", color = AyooTheme.colors.promotional, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }

                if (!AppEnvironment.isProduction) {
                    OutlinedButton(
                        onClick = {
                            identifier = "rider.demo@ayoo.local"
                            password = "AyooDemo123!"
                            error = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, AyooOutline),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Use local demo rider", color = AyooPurpleDark)
                    }
                    Text("Connected to AYOO online services", fontSize = 11.sp, color = AyooMuted)
                }
            }
            }
        }
    }
}

@Composable
private fun RiderCustomerStyleLogin(
    identifier:String,onIdentifierChange:(String)->Unit,
    password:String,onPasswordChange:(String)->Unit,
    passwordVisible:Boolean,onPasswordVisibilityChange:()->Unit,
    loading:Boolean,error:String?,onLogin:()->Unit,onGoogleLogin:()->Unit,onRegister:()->Unit
) {
    val scroll=rememberScrollState()
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFFF00A8),Color(0xFFB415D4))))) {
        Box(Modifier.align(Alignment.TopEnd).offset(x=82.dp,y=80.dp).size(190.dp).background(Color.White.copy(alpha=.08f),CircleShape))
        Box(Modifier.align(Alignment.BottomStart).offset(x=(-88).dp,y=105.dp).size(240.dp).background(Color.White.copy(alpha=.10f),CircleShape))
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(scroll).heightIn(min = maxHeight).padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(44.dp))
            Image(painterResource(R.drawable.ayoo_login_brand),"AYOO Delivery",Modifier.size(170.dp),contentScale=ContentScale.Fit)
            Text("Delivery",color=Color.White,fontSize=14.sp,fontWeight=FontWeight.Bold)
            Spacer(Modifier.height(24.dp))
            Card(Modifier.fillMaxWidth().widthIn(max=460.dp),shape=RoundedCornerShape(28.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFFFFFBFE)),elevation=CardDefaults.cardElevation(8.dp)) {
                Column(Modifier.padding(horizontal=22.dp,vertical=26.dp),verticalArrangement=Arrangement.spacedBy(14.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    OutlinedButton(
                        onClick=onGoogleLogin,
                        enabled=!loading,
                        modifier=Modifier.fillMaxWidth().height(50.dp),
                        shape=RoundedCornerShape(26.dp),
                        border=BorderStroke(1.dp,Color(0xFFD8D2DC)),
                        colors=ButtonDefaults.outlinedButtonColors(containerColor=Color.White,contentColor=Color(0xFFFF00A8),disabledContainerColor=Color.White,disabledContentColor=Color(0xFFFF00A8).copy(alpha=.55f))
                    ) {
                        Image(painterResource(R.drawable.google_g),null,Modifier.size(20.dp));Spacer(Modifier.size(10.dp));Text(if(loading)"Signing in…" else "Continue with Google",color=Color(0xFFFF00A8),fontWeight=FontWeight.Medium)
                    }
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){HorizontalDivider(Modifier.weight(1f),color=Color(0xFFE0DCE3));Text("or",Modifier.padding(horizontal=14.dp),color=Color(0xFF77717D));HorizontalDivider(Modifier.weight(1f),color=Color(0xFFE0DCE3))}
                    OutlinedTextField(identifier,onIdentifierChange,placeholder={Text("Email or mobile number")},leadingIcon={Icon(Icons.Default.Email,null,tint=Color(0xFF77717D))},modifier=Modifier.fillMaxWidth(),singleLine=true,shape=RoundedCornerShape(16.dp),colors=riderLoginFieldColors())
                    OutlinedTextField(password,onPasswordChange,placeholder={Text("Password")},leadingIcon={Icon(Icons.Default.Lock,null,tint=Color(0xFF77717D))},trailingIcon={IconButton(onClick=onPasswordVisibilityChange){Icon(painterResource(if(passwordVisible)R.drawable.ic_ayoo_visibility else R.drawable.ic_ayoo_visibility_off),if(passwordVisible)"Hide password" else "Show password",tint=Color(0xFF77717D))}},visualTransformation=if(passwordVisible)VisualTransformation.None else PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth(),singleLine=true,shape=RoundedCornerShape(16.dp),colors=riderLoginFieldColors())
                    Button(onClick=onLogin,enabled=!loading,modifier=Modifier.fillMaxWidth().height(52.dp),shape=RoundedCornerShape(16.dp),colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFFF00A8))){if(loading)CircularProgressIndicator(color=Color.White,modifier=Modifier.size(21.dp),strokeWidth=2.dp)else Text("Log in",fontWeight=FontWeight.Bold,fontSize=17.sp)}
                    error?.takeIf{it.isNotBlank()}?.let{Text(it,color=Color(0xFFB3261E),fontSize=11.sp)}
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){Text("New to AYOO? ",color=Color(0xFF77717D),fontSize=14.sp);Text("Register as Rider Partner",color=Color(0xFFFF00A8),fontWeight=FontWeight.Bold,fontSize=14.sp,modifier=Modifier.clickable(onClick=onRegister))}
                }
            }
            Spacer(Modifier.height(32.dp))
        }
        Text(
            text = "V${com.jcdevstudio.ayooriderapp.BuildConfig.VERSION_NAME.substringBefore('-').substringBefore('+')}",
            color = MaterialTheme.colorScheme.onPrimary,
            fontSize = 12.sp,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        }
        }
    }
}

@Composable
private fun riderLoginFieldColors()=OutlinedTextFieldDefaults.colors(
    focusedTextColor=Color(0xFF28242E),
    unfocusedTextColor=Color(0xFF28242E),
    disabledTextColor=Color(0xFF77717D),
    cursorColor=Color(0xFFFF00A8),
    focusedBorderColor=Color(0xFFFF00A8),
    unfocusedBorderColor=Color(0xFFD8D2DC),
    focusedContainerColor=Color.White,
    unfocusedContainerColor=Color.White,
    disabledContainerColor=Color.White,
    disabledPlaceholderColor=Color(0xFF77717D),
    focusedPlaceholderColor=Color(0xFF77717D),
    unfocusedPlaceholderColor=Color(0xFF77717D),
    focusedLeadingIconColor=Color(0xFF77717D),
    unfocusedLeadingIconColor=Color(0xFF77717D),
    focusedTrailingIconColor=Color(0xFF77717D),
    unfocusedTrailingIconColor=Color(0xFF77717D)
)



private fun riderFriendlyError(error: Exception): String {
    val raw = error.message.orEmpty()
    return when {
        raw.contains("failed to connect", ignoreCase = true) ||
            raw.contains("timed out", ignoreCase = true) ||
            raw.contains("timeout", ignoreCase = true) ||
            raw.contains("unable to resolve host", ignoreCase = true) ||
            raw.contains("connection refused", ignoreCase = true) ->
            "Can't reach the AYOO live server. Check your internet connection and make sure ayooph.8remixes.com is online, then try again."
        raw.isBlank() -> "Unable to log in right now. Please try again."
        else -> raw
    }
}

internal suspend fun resolveRiderRegistrationLocation(context: Context): Pair<Double, Double>? {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (!fine && !coarse) return null

    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val providers = buildList {
        if (runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) add(LocationManager.GPS_PROVIDER)
        if (runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) add(LocationManager.NETWORK_PROVIDER)
    }
    if (providers.isEmpty()) throw IllegalStateException("Turn on Location/GPS to verify your AYOO service city.")

    val last = providers.mapNotNull { provider ->
        try { manager.getLastKnownLocation(provider) } catch (_: SecurityException) { null }
    }.maxByOrNull { it.time }

    if (last != null && System.currentTimeMillis() - last.time <= 120_000L) {
        return last.latitude to last.longitude
    }

    val fresh = withTimeoutOrNull(15_000L) {
        suspendCancellableCoroutine<Pair<Double, Double>?> { continuation ->
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (continuation.isActive) {
                        runCatching { manager.removeUpdates(this) }
                        continuation.resume(location.latitude to location.longitude)
                    }
                }
            }
            continuation.invokeOnCancellation { runCatching { manager.removeUpdates(listener) } }
            try {
                providers.forEach { provider ->
                    manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
                }
            } catch (_: SecurityException) {
                runCatching { manager.removeUpdates(listener) }
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }
    return fresh
}

@Composable
internal fun RiderRegister(onBack: () -> Unit, googleRegistration: RiderGoogleRegistrationRequired? = null) {
    com.jcdevstudio.ayooriderapp.ui.theme.AyooriderappTheme(themeMode = AyooThemeMode.LIGHT) {
        RiderRegisterContent(onBack, googleRegistration)
    }
}

@Composable
private fun RiderRegisterContent(onBack: () -> Unit, googleRegistration: RiderGoogleRegistrationRequired?) {
    val draft = rememberRegistrationDraft(googleRegistration?.email?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty())
    val scope = rememberCoroutineScope()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var firstName by rememberDraftState(draft, "firstName", "")
    var lastName by rememberDraftState(draft, "lastName", "")
    var middleName by rememberDraftState(draft, "middleName", "")
    val name = listOf(firstName.trim(), middleName.trim(), lastName.trim()).filter { it.isNotBlank() }.joinToString(" ")

    var email by rememberDraftState(draft, "email", "")
    var phone by rememberDraftState(draft, "phone", "")
    var vehicleType by rememberDraftState(draft, "vehicleType", "")
    var vehiclePlate by rememberDraftState(draft, "vehiclePlate", "")
    var password by rememberDraftState(draft, "password", "")
    val passwordStrength = riderPasswordStrength(password)
    var confirmPassword by rememberDraftState(draft, "confirmPassword", "")
    var step by rememberDraftState(draft, "step", 0)
    var loading by remember { mutableStateOf(false) }
    var preparingPhotos by remember { mutableStateOf<Set<String>>(emptySet()) }
    var uploadProgress by remember { mutableStateOf(0f) }
    var address by rememberDraftState(draft, "address", "")
    var latitude by rememberDraftState<Double?>(draft, "latitude", null)
    var longitude by rememberDraftState<Double?>(draft, "longitude", null)
    var error by remember { mutableStateOf<String?>(null) }
    var success by remember { mutableStateOf<String?>(null) }
    var documents by rememberDraftState<Map<String, ByteArray>>(draft, "documents", emptyMap())
    LaunchedEffect(googleRegistration) {
        googleRegistration?.let {
            email = it.email
            if (it.firstName.isNotBlank()) firstName = it.firstName
            if (it.lastName.isNotBlank()) lastName = it.lastName
            step = 0
        }
    }
    var affiliation by rememberDraftState(draft, "affiliation", "direct")
    var operatorCode by rememberDraftState(draft, "operatorCode", "")
    var operatorLabel by rememberDraftState(draft, "operatorLabel", "")
    var selectionComplete by rememberDraftState(draft, "operatorSelectionComplete", false)
    var checkingOperator by remember { mutableStateOf(false) }
    if (vehicleType.isBlank() || !selectionComplete) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onBack, enabled = !checkingOperator) { Text("← Login", fontSize = 16.sp) }
                    Spacer(Modifier.weight(1f))
                    Text("AYOO RIDER", color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Rider registration", fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
                    Text("Vehicle type", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    listOf("Motorcycle", "Bicycle", "sedan", "crossover", "minivan", "pickup", "cargo_van", "long_van").forEach { type ->
                        RegistrationChoice(partnerVehicleLabel(type), vehicleType == type, !checkingOperator) {
                            if (vehicleType != type) { documents = emptyMap(); vehiclePlate = ""; step = 0 }
                            vehicleType = type; error = null
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Rider type", fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    listOf("direct" to "Direct AYOO Rider", "operator" to "Under an AYOO Operator").forEach { (value, label) ->
                        RegistrationChoice(label, affiliation == value, !checkingOperator) {
                            affiliation = value; error = null; operatorLabel = ""
                        }
                    }
                    if (affiliation == "operator") {
                        RegistrationFieldLabel("Operator referral code")
                        OutlinedTextField(operatorCode, { operatorCode = it.uppercase(Locale.ROOT).filter { ch -> ch.isLetterOrDigit() || ch == '-' }.take(20); operatorLabel = ""; error = null },
                            placeholder = { Text("Enter your referral code") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !checkingOperator,
                            shape = RoundedCornerShape(12.dp), colors = ayooOutlinedTextFieldColors(), textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp))
                        if (operatorLabel.isNotBlank()) Text(operatorLabel, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
                    }
                }
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp) }
                        Button(onClick = {
                            focusManager.clearFocus(force = true); keyboard?.hide(); error = null
                            if (affiliation == "direct") { operatorCode = ""; operatorLabel = ""; selectionComplete = true }
                            else if (operatorCode.isBlank()) { error = "Enter your operator referral code." }
                            else { checkingOperator = true; scope.launch {
                                try { operatorLabel = RiderApiClient.verifyOperator(operatorCode); selectionComplete = true }
                                catch (e: Exception) { error = e.message ?: "Unable to verify operator code." }
                                finally { checkingOperator = false }
                            } }
                        }, enabled = vehicleType.isNotBlank() && !checkingOperator, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(12.dp)) {
                            Text(if (checkingOperator) "Verifying operator…" else "Continue", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        return
    }
    val bicycle = vehicleType == "Bicycle"
    val groups = if (bicycle) listOf(
        listOf("profile_image" to "Your picture"),
        listOf("license_front_image" to "Government-issued valid ID · front", "license_back_image" to "Same ID · back", "license_selfie_image" to "Selfie holding your valid ID"),
        listOf("motor_front_image" to "Bicycle · front", "motor_back_image" to "Bicycle · back", "motor_side_image" to "Bicycle · side")
    ) else listOf(
        listOf("profile_image" to "Your picture", "or_image" to "Official Receipt (OR)", "cr_image" to "Certificate of Registration (CR)"),
        listOf("license_front_image" to "Driver’s license · front", "license_back_image" to "Driver’s license · back", "license_selfie_image" to "Selfie with your license"),
        listOf("motor_front_image" to "Vehicle · front", "motor_side_image" to "Vehicle · side", "motor_back_image" to "Vehicle · back")
    )
    val titles = listOf("Personal details", "Verification", if (bicycle) "Valid ID" else "Driver’s license", "Vehicle photos")
    val listState = rememberLazyListState()
    var showMap by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }
    if (showMap) {
        RiderNativeAddressPicker(
            initialAddress = if (address.isNotBlank() && latitude != null && longitude != null) RiderPickedAddress(address, latitude!!, longitude!!) else null,
            onBack = { showMap = false },
            onSelected = { picked ->
                address = picked.address
                latitude = picked.latitude
                longitude = picked.longitude
                error = null
                showMap = false
            }
        )
        return
    }
    fun validate(): Boolean {
        error = when {
            step == 0 && (firstName.isBlank() || lastName.isBlank() || email.isBlank() || phone.isBlank() || (!bicycle && vehiclePlate.isBlank())) -> "Complete your details."
            step == 0 && !android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches() -> "Enter a valid email address."
            step == 0 && name.length > 120 -> "Your combined name must be 120 characters or shorter."
            step == 0 && !Regex("9[0-9]{9}").matches(phone) -> "Enter 10 mobile digits starting with 9."
            step == 0 && password.length < 8 -> "Password must be at least 8 characters."
            step == 0 && password != confirmPassword -> "Passwords do not match."
            step == 0 && (address.isBlank() || latitude == null || longitude == null) -> "Pin and confirm your address before continuing."
            step > 0 && groups[step - 1].any { !documents.containsKey(it.first) } -> "Add all required photos to continue."
            else -> null
        }
        return error == null
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {
                    focusManager.clearFocus(force = true); keyboard?.hide()
                    if (success != null) onBack()
                    else if (step > 0) { step--; error = null; scope.launch { listState.scrollToItem(0) } }
                    else { selectionComplete = false; error = null }
                }, enabled = !loading && preparingPhotos.isEmpty()) { Text("← Back", fontSize = 16.sp) }
                Spacer(Modifier.weight(1f))
                Text("AYOO RIDER", fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
            }
            if (success == null) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Step ${step + 1} of 4", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        Text(partnerVehicleLabel(vehicleType), fontSize = 15.sp, color = AyooMuted)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(4) { index -> Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(4.dp)).background(if (index <= step) AyooPink else MaterialTheme.colorScheme.surfaceVariant)) }
                    }
                }
            }
            LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (success != null) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = AyooTheme.colors.success, modifier = Modifier.size(64.dp))
                            Text("Application submitted", fontSize = 27.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Text("Pending admin approval", fontSize = 17.sp, lineHeight = 25.sp, color = AyooMuted, textAlign = TextAlign.Center)
                            Button(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(12.dp)) { Text("Back to login", fontSize = 17.sp) }
                        }
                    }
                } else {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(titles[step], fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
                            if (step == 0) {
                                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
                                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(if (affiliation == "operator") operatorLabel else "Direct AYOO Rider", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        TextButton(onClick = { selectionComplete = false; error = null }, enabled = !loading) { Text("Change", fontSize = 15.sp) }
                                    }
                                }
                            }
                        }
                    }
                    if (step == 0) {
                        item { RegistrationInput("First name", firstName, { firstName = it.take(50) }, !loading) }
                        item { RegistrationInput("Last name", lastName, { lastName = it.take(50) }, !loading) }
                        item { RegistrationInput("Middle name (optional)", middleName, { middleName = it.take(50) }, !loading) }
                        item {
                            RegistrationInput("Email address", email, { email = it }, !loading, readOnly = googleRegistration != null, keyboardType = KeyboardType.Email, hint = if (googleRegistration != null) "Verified by Google" else null)
                        }
                        item {
                            RegistrationInput("Mobile number", phone, { phone = normalizeRiderMobile(it) }, !loading, keyboardType = KeyboardType.Phone, prefix = "+63 ")
                        }
                        if (!bicycle) item {
                            RegistrationInput("Plate number", vehiclePlate, { vehiclePlate = it.uppercase(Locale.ROOT).filter { char -> char in 'A'..'Z' || char in '0'..'9' }.take(24) }, !loading)
                        }
                        item {
                            RegistrationInput("Password", password, { password = it }, !loading, keyboardType = KeyboardType.Password, secret = !showPassword, toggleSecret = { showPassword = !showPassword }, toggleLabel = if (showPassword) "Hide" else "Show", hint = "8 characters minimum")
                            if (password.isNotEmpty()) {
                                val strengthColor = when (passwordStrength) { 4, 3 -> AyooTheme.colors.success; 2 -> AyooTheme.colors.warning; else -> MaterialTheme.colorScheme.error }
                                androidx.compose.material3.LinearProgressIndicator(progress = passwordStrength / 4f, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), color = strengthColor)
                                
                            }
                        }
                        item { RegistrationInput("Confirm password", confirmPassword, { confirmPassword = it }, !loading, keyboardType = KeyboardType.Password, secret = !showConfirmPassword, toggleSecret = { showConfirmPassword = !showConfirmPassword }, toggleLabel = if (showConfirmPassword) "Hide" else "Show") }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                RegistrationFieldLabel("Home address")
                                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (address.isNotBlank() && latitude != null && longitude != null) {
                                            Text(address, fontSize = 17.sp, lineHeight = 23.sp)
                                        }
                                        OutlinedButton(onClick = { focusManager.clearFocus(force = true); keyboard?.hide(); showMap = true }, enabled = !loading, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                                            Text(if (latitude != null && longitude != null) "Change location" else "Pin on map", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        groups[step - 1].forEach { (key, title) ->
                            item(key = key) {
                                RiderRegistrationDocumentPicker(title, "", documents.containsKey(key), enabled = !loading, onProcessingChanged = { preparing -> preparingPhotos = if (preparing) preparingPhotos + key else preparingPhotos - key }) { documents = documents + (key to it); error = null }
                            }
                        }
                    }
                }
            }
            if (success == null) {
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 15.sp, lineHeight = 20.sp) }
                        if (loading && step == 3) {
                            Text(if (uploadProgress >= 1f) "Processing application…" else "Uploading ${(uploadProgress * 100).toInt()}%", fontSize = 15.sp)
                            androidx.compose.material3.LinearProgressIndicator(progress = uploadProgress, modifier = Modifier.fillMaxWidth(), color = AyooTheme.colors.inputFocusBorder)
                        }
                        Button(enabled = !loading && preparingPhotos.isEmpty(), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(12.dp), onClick = {
                            focusManager.clearFocus(force = true); keyboard?.hide()
                            if (validate()) {
                                if (step < 3) { step++; error = null; scope.launch { listState.scrollToItem(0) } }
                                else {
                                    loading = true
                                    scope.launch {
                                        try {
                                            if (groups.flatten().any { !documents.containsKey(it.first) }) throw IllegalStateException("Add all required photos.")
                                            val lat = latitude ?: throw IllegalStateException("Confirm your address first.")
                                            val lng = longitude ?: throw IllegalStateException("Confirm your address first.")
                                            uploadProgress = 0f
                                            success = RiderApiClient.register(name, email.trim(), "+63$phone", password, vehicleType, if (bicycle) "" else vehiclePlate.trim(), documents.filterKeys { key -> groups.flatten().any { it.first == key } }, lat, lng, "", address, googleIdToken = googleRegistration?.idToken, googleRegistrationToken = googleRegistration?.registrationToken, operatorCode = if (affiliation == "operator") operatorCode else null) { progress -> scope.launch { uploadProgress = progress } }
                                            draft.clear()
                                            listState.scrollToItem(0)
                                        } catch (e: Exception) { error = e.message ?: "Unable to submit application." }
                                        finally { loading = false }
                                    }
                                }
                            }
                        }) {
                            Text(if (loading) "Submitting…" else if (step == 3) "Submit application" else "Continue", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegistrationChoice(title: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)) {
        Row(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).heightIn(min = 64.dp).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val textColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                Text(title, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold, color = textColor)
            }
            RadioButton(selected = selected, onClick = null, enabled = enabled, modifier = Modifier.padding(start = 12.dp))
        }
    }
}

@Composable
private fun RegistrationFieldLabel(label: String) {
    Text(label, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun RegistrationInput(label: String, value: String, onChange: (String) -> Unit, enabled: Boolean,
    readOnly: Boolean = false, keyboardType: KeyboardType = KeyboardType.Text, hint: String? = null,
    prefix: String? = null, secret: Boolean = false, toggleSecret: (() -> Unit)? = null, toggleLabel: String = "Show") {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RegistrationFieldLabel(label)
        OutlinedTextField(value = value, onValueChange = onChange, enabled = enabled, readOnly = readOnly,
            singleLine = true, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(12.dp),
            colors = ayooOutlinedTextFieldColors(), textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            prefix = if (prefix != null) { { Text(prefix, fontSize = 17.sp) } } else null,
            trailingIcon = if (toggleSecret != null) { { TextButton(onClick = toggleSecret, enabled = enabled) { Text(toggleLabel, fontSize = 14.sp) } } } else null,
            )
        hint?.let { Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = AyooMuted) }
    }
}

@Composable
private fun RiderMain(
    session: RiderSessionManager,
    themeMode: AyooThemeMode,
    darkMode: Boolean,
    onThemeModeChanged: (AyooThemeMode) -> Unit,
    onLoggedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(RiderTab.HOME) }
    var expressJobs by rememberSaveable { mutableStateOf(false) }
    var marketJobs by rememberSaveable { mutableStateOf(false) }
    val market = rememberMarketplaceBoard(session.token)
    var accountPage by rememberSaveable { mutableStateOf(RiderAccountPage.OVERVIEW) }
    fun openTab(target: RiderTab) {
        tab = target
        expressJobs = false
        marketJobs = false
        accountPage = RiderAccountPage.OVERVIEW
    }
    BackHandler(marketJobs) { marketJobs = false }
    BackHandler(expressJobs) { expressJobs = false }
    BackHandler(tab == RiderTab.ACCOUNT && accountPage != RiderAccountPage.OVERVIEW) { accountPage = RiderAccountPage.OVERVIEW }
    var refreshTick by remember { mutableStateOf(0) }
    var navProfilePhoto by remember { mutableStateOf<String?>(null) }
    val riderPreferences = remember { context.getSharedPreferences("ayoo_rider_preferences", Context.MODE_PRIVATE) }
    var autoAcceptEnabled by remember { mutableStateOf(riderPreferences.getBoolean("auto_accept_ready_orders", false)) }
    var bookingTypes by remember { mutableStateOf<RiderBookingTypes?>(null) }
    var bookingPreferencesSaving by remember { mutableStateOf(false) }
    var bookingPreferenceRevision by remember { mutableStateOf(0) }
    var expressEnabled by remember { mutableStateOf<Boolean?>(null) }
    val bookingsPaused = bookingTypes?.allDisabled == true && expressEnabled == false && !market.enabled
    LaunchedEffect(session.token, tab, accountPage) {
        if (tab == RiderTab.ACCOUNT && accountPage == RiderAccountPage.SETTINGS) {
            val token = session.token ?: return@LaunchedEffect
            val revision = bookingPreferenceRevision
            try {
                val saved = RiderApiClient.loadBookingPreferences(token)
                if (!bookingPreferencesSaving && revision == bookingPreferenceRevision) {
                    autoAcceptEnabled = saved.autoAcceptEnabled
                    bookingTypes = saved.bookingTypes
                    riderPreferences.edit().putBoolean("auto_accept_ready_orders", autoAcceptEnabled).apply()
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { /* The normal dispatch polling can retry. */ }
        }
    }
    LaunchedEffect(session.token, bookingTypes?.allDisabled, tab, refreshTick) {
        if (bookingTypes?.allDisabled == true && tab == RiderTab.HOME) {
            val token = session.token ?: return@LaunchedEffect
            expressEnabled = try {
                RiderApiClient.express(token, "profile").optJSONObject("profile")?.optInt("opted_in") == 1
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { null }
        }
    }
    var defaultNavigation by remember {
        val saved = riderPreferences.getString("default_navigation_mode_v3", null)
            ?: riderPreferences.getString("default_navigation_mode_v2", "ask")
            ?: "ask"
        mutableStateOf(if (saved in setOf("google", "waze")) saved else "ask")
    }
    var chatAlert by remember { mutableStateOf<Pair<RiderOrder, RiderOrderMessage>?>(null) }
    var chatTargetOrderId by remember { mutableStateOf<Long?>(null) }
    var showNotifications by remember { mutableStateOf(false) }
    var pushDialog by remember { mutableStateOf<com.jcdevstudio.ayooriderapp.core.notification.RiderPushRoute?>(null) }
    var watchedChatOrderId by remember { mutableStateOf<Long?>(null) }
    var lastCustomerMessageId by remember { mutableStateOf(0L) }
    val announcedBookingIds = remember { linkedSetOf<Long>() }
    val callReturn by com.jcdevstudio.ayooriderapp.calling.CallReturnNavigation.pending.collectAsState()
    LaunchedEffect(callReturn) {
        val target=callReturn ?: return@LaunchedEffect
        if(target.token==session.token && target.service in listOf("order","pabili","pharmacy") && target.bookingId>0) {
            showNotifications=false;pushDialog=null;chatAlert=null;chatTargetOrderId=null
            openTab(RiderTab.ACTIVE);refreshTick++
        }
        com.jcdevstudio.ayooriderapp.calling.CallReturnNavigation.consume(target)
    }
    val locationSync = rememberRiderLocationSync(session, refreshTick)
    com.jcdevstudio.ayooriderapp.core.update.DeferAppUpdates(tab != RiderTab.HOME || showNotifications || pushDialog != null || chatAlert != null)

    // Monitor new booking IDs at app level so the mandatory AYOO cue works on
    // every rider tab, not only while the Home incoming-booking modal is open.
    LaunchedEffect(session.token) {
        val token = session.token ?: return@LaunchedEffect
        while (true) {
            try {
                val revision = bookingPreferenceRevision
                val dispatch = RiderApiClient.loadDispatchState(token)
                if (!bookingPreferencesSaving && revision == bookingPreferenceRevision) {
                    autoAcceptEnabled = dispatch.autoAcceptEnabled
                    bookingTypes = dispatch.bookingTypes
                    riderPreferences.edit().putBoolean("auto_accept_ready_orders", autoAcceptEnabled).apply()
                }
                val offeredId = dispatch.offer?.id
                val signalId = offeredId ?: dispatch.latestAssignmentId?.let { -it }
                val newBooking = signalId?.takeIf { it !in announcedBookingIds }
                signalId?.let { announcedBookingIds.add(it) }
                if (announcedBookingIds.size > 500) {
                    val keep = announcedBookingIds.toList().takeLast(300).toSet()
                    announcedBookingIds.retainAll(keep)
                }

                // Polling is the reliable foreground fallback when FCM delivery or
                // the Android notification channel is delayed or muted by the OS.
                if (newBooking != null) runCatching {
                    com.jcdevstudio.ayooriderapp.core.notification.AyooBookingSound.play(context)
                }
            } catch (_: Exception) {
                // A temporary network/audio failure must not interrupt rider polling.
            }
            delay(5_000)
        }
    }

    LaunchedEffect(session.token) {
        val token = session.token ?: return@LaunchedEffect
        while (true) {
            try {
                val active = RiderApiClient.loadMyOrders(token).firstOrNull {
                    it.status in setOf("rider_assigned", "picked_up", "on_the_way")
                }
                if (active == null) {
                    watchedChatOrderId = null
                    lastCustomerMessageId = 0L
                } else {
                    val latest = RiderApiClient.loadOrderMessages(token, active.id)
                        .filter { it.senderRole == "customer" && !it.isMine }
                        .maxByOrNull { it.id }
                    if (watchedChatOrderId != active.id) {
                        watchedChatOrderId = active.id
                        lastCustomerMessageId = latest?.id ?: 0L
                    } else if (latest != null && latest.id > lastCustomerMessageId) {
                        lastCustomerMessageId = latest.id
                        chatAlert = active to latest
                    }
                }
            } catch (_: Exception) { }
            delay(3_000)
        }
    }

    LaunchedEffect(chatAlert?.second?.id) {
        val messageId = chatAlert?.second?.id ?: return@LaunchedEffect
        delay(10_000)
        if (chatAlert?.second?.id == messageId) chatAlert = null
    }

    LaunchedEffect(refreshTick) {
        val token = session.token
        if (!token.isNullOrBlank()) {
            try {
                navProfilePhoto = RiderApiClient.loadProfile(token).profilePhoto
            } catch (_: Exception) {
                // keep fallback icon if loading fails temporarily
            }
        }
    }

    LaunchedEffect(session.token) { RiderPush.scheduleRegistration(context);RiderPush.resumePending(context) }
    val pushedRoute=RiderPush.pendingRoute.value
    LaunchedEffect(pushedRoute) { pushedRoute?.let { route ->
        RiderPush.consumeRoute();pushDialog=route
        when(route.target){"booking_offer","booking_details"->openTab(RiderTab.HOME);"pickup","chat"->{openTab(RiderTab.ACTIVE);chatTargetOrderId=route.serviceId};"cod_allocation","earnings"->openTab(RiderTab.EARNINGS);"verification","account_status"->openTab(RiderTab.ACCOUNT)}
    }}

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (tab != RiderTab.HOME) {
                val title = when {
                    tab == RiderTab.ACCOUNT -> accountPage.title
                    marketJobs -> "Marketplace Delivery"
                    expressJobs -> if (tab == RiderTab.ACTIVE) "Express delivery" else "Express jobs"
                    tab == RiderTab.ACTIVE || tab == RiderTab.AVAILABLE -> RiderTab.AVAILABLE.label
                    else -> tab.label
                }
                val onBack: (() -> Unit)? = when {
                    tab == RiderTab.ACCOUNT && accountPage != RiderAccountPage.OVERVIEW -> ({ accountPage = RiderAccountPage.OVERVIEW })
                    marketJobs -> ({ marketJobs = false })
                    expressJobs -> ({ expressJobs = false })
                    else -> null
                }
                RiderPageHeader(title, onBack, onNotifications = { showNotifications = true })
            }
        },
        bottomBar = {
            if (tab != RiderTab.ACCOUNT || accountPage == RiderAccountPage.OVERVIEW) {
                RiderBottomNavigation(tab, navProfilePhoto, ::openTab)
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            when (tab) {
                RiderTab.HOME -> RiderMapHomeScreen(
                    session = session,
                    refreshTick = refreshTick,
                    locationSync = locationSync,
                    onRefresh = { refreshTick++ },
                    onOpenJobs = { openTab(RiderTab.AVAILABLE) },
                    onOpenNotifications = { showNotifications = true },
                    darkMode = darkMode,
                    autoAcceptEnabled = autoAcceptEnabled,
                    bookingsPaused = bookingsPaused
                )
                RiderTab.AVAILABLE, RiderTab.ACTIVE -> {
                    val showActive = tab == RiderTab.ACTIVE
                    val token = session.token
                    if (marketJobs && token != null) {
                        MarketJobs(market, showActive, onAccepted = { tab = RiderTab.ACTIVE },
                            onMap = { lat, lng, title -> openMapPoint(context, lat, lng, title) })
                    } else if (expressJobs && token != null) {
                        RiderExpressJobs(token, showActive,
                            onAccepted = { refreshTick++; tab = RiderTab.ACTIVE; expressJobs = true },
                            onNavigate = { lat, lng, label -> openMapPoint(context, lat, lng, label) })
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            TabRow(selectedTabIndex = if (showActive) 1 else 0, containerColor = MaterialTheme.colorScheme.surface) {
                                Tab(selected = !showActive, onClick = { openTab(RiderTab.AVAILABLE) }, text = { Text("Available") },
                                    selectedContentColor = AyooTheme.colors.navigationActive, unselectedContentColor = AyooTheme.colors.navigationInactive)
                                Tab(selected = showActive, onClick = { openTab(RiderTab.ACTIVE) }, text = { Text("Active") },
                                    selectedContentColor = AyooTheme.colors.navigationActive, unselectedContentColor = AyooTheme.colors.navigationInactive)
                            }
                            if (market.enabled || market.active != null || market.error != null) {
                                MarketShortcut(market, showActive) { marketJobs = true }
                            }
                            if (token != null) RiderExpressShortcut(token, showActive) { expressJobs = true }
                            Box(Modifier.weight(1f)) {
                                if (showActive) {
                                    ActiveDeliveryScreen(
                                        session = session,
                                        refreshTick = refreshTick,
                                        openChatOrderId = chatTargetOrderId,
                                        onChatOpened = { chatTargetOrderId = null },
                                        onChanged = { refreshTick++ }
                                    )
                                } else {
                                    AvailableOrdersScreen(session, refreshTick, locationSync, bookingsPaused) {
                                        refreshTick++
                                        openTab(RiderTab.HOME)
                                    }
                                }
                            }
                        }
                    }
                }
                RiderTab.EARNINGS -> if (marketJobs) {
                    MarketHistory(market)
                } else Column(Modifier.fillMaxSize()) {
                    TextButton(onClick = { marketJobs = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Marketplace · History & earnings")
                    }
                    Box(Modifier.weight(1f)) { EarningsScreen(session, refreshTick) }
                }
                RiderTab.ACCOUNT -> RiderAccountScreen(
                    session = session,
                    page = accountPage,
                    onPageChanged = { accountPage = it },
                    onOpenNotifications = { showNotifications = true },
                    themeMode = themeMode,
                    onThemeModeChanged = onThemeModeChanged,
                    autoAcceptEnabled = autoAcceptEnabled,
                    onAutoAcceptChanged = { enabled ->
                        if (!bookingPreferencesSaving) {
                            bookingPreferencesSaving = true
                            bookingPreferenceRevision++
                            scope.launch {
                                try {
                                    val saved = RiderApiClient.setAutoAccept(session.token!!, enabled)
                                    autoAcceptEnabled = saved
                                    riderPreferences.edit().putBoolean("auto_accept_ready_orders",saved).apply()
                                    refreshTick++
                                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                                catch (e: Exception) { Toast.makeText(context,e.message ?: "Unable to update Auto Accept.",Toast.LENGTH_SHORT).show() }
                                finally { bookingPreferenceRevision++; bookingPreferencesSaving = false }
                            }
                        }
                    },
                    bookingTypes = bookingTypes,
                    bookingPreferencesSaving = bookingPreferencesSaving,
                    onBookingTypeChanged = { type, enabled ->
                        if (!bookingPreferencesSaving) {
                            bookingPreferencesSaving = true
                            bookingPreferenceRevision++
                            scope.launch {
                                try {
                                    bookingTypes = RiderApiClient.setBookingType(session.token!!, type, enabled)
                                    refreshTick++
                                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                                catch (e: Exception) { Toast.makeText(context,e.message ?: "Unable to update booking preference.",Toast.LENGTH_LONG).show() }
                                finally { bookingPreferenceRevision++; bookingPreferencesSaving = false }
                            }
                        }
                    },
                    expressEnabled = expressEnabled,
                    onExpressStatusChanged = { expressEnabled = it },
                    market = market,
                    defaultNavigation = defaultNavigation,
                    onDefaultNavigationChanged = { navigation ->
                        defaultNavigation = navigation
                        riderPreferences.edit().putString("default_navigation_mode_v3", navigation).apply()
                    },
                    onLoggedOut = onLoggedOut
                )
            }
        }
    }

    if(showNotifications)RiderNotificationCenter{showNotifications=false}
    BackHandler(showNotifications) { showNotifications = false }
    pushDialog?.let{r->if(r.target=="announcement"||r.target=="test"||r.target=="account_status")AlertDialog(onDismissRequest={pushDialog=null},title={Text(r.title)},text={Text(r.message)},confirmButton={TextButton(onClick={pushDialog=null}){Text("OK")}})}

    chatAlert?.let { (order, message) ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(order.customer.name.ifBlank { "Customer message" }) },
            text = { Text(message.message.ifBlank { "Customer sent an image." }) },
            confirmButton = {
                Button(onClick = {
                    chatTargetOrderId = order.id
                    openTab(RiderTab.ACTIVE)
                    chatAlert = null
                }) { Text("Open message") }
            }
        )
    }

    if (session.rider()?.onlineStatus in listOf("online", "busy") && (!locationSync.permissionGranted || !locationSync.gpsEnabled)) {
        val permissionMissing = !locationSync.permissionGranted
        AlertDialog(
            onDismissRequest = {},
            title = { Text(if (permissionMissing) "Location permission required" else "Turn on Location/GPS") },
            text = {
                Text(
                    if (permissionMissing)
                        "AYOO Rider needs location access while the rider app is in use. Grant location permission to continue."
                    else
                        "Rider location must stay enabled while using AYOO Rider so deliveries and customer tracking remain accurate."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val intent = if (permissionMissing) {
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                        } else {
                            Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                        }
                        runCatching { context.startActivity(intent) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AyooPink)
                ) { Text(if (permissionMissing) "Open app settings" else "Turn on GPS") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            try { session.token?.let { RiderApiClient.logout(it) } } catch (_: Exception) { } finally {
                                RiderPush.unregister(context);session.clear()
                                onLoggedOut()
                            }
                        }
                    }
                ) { Text("Log out") }
            }
        )
    }


}

@Composable
private fun RiderBottomNavigation(tab: RiderTab, profilePhoto: String?, onOpen: (RiderTab) -> Unit) {
    Column {
        HorizontalDivider(color = AyooTheme.colors.divider)
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            RiderTab.entries.filter { it != RiderTab.ACTIVE }.forEach { item ->
                val selected = tab == item || (item == RiderTab.AVAILABLE && tab == RiderTab.ACTIVE)
                NavigationBarItem(
                    selected = selected,
                    onClick = { if (!selected) onOpen(item) },
                    icon = {
                        when (item) {
                            RiderTab.HOME -> Icon(Icons.Filled.Home, null)
                            RiderTab.AVAILABLE, RiderTab.ACTIVE -> Icon(Icons.AutoMirrored.Filled.List, null)
                            RiderTab.EARNINGS -> Icon(painterResource(R.drawable.ic_ayoo_wallet), null, Modifier.size(24.dp))
                            RiderTab.ACCOUNT -> if (!profilePhoto.isNullOrBlank()) AyooProfilePhoto(profilePhoto, 28.dp)
                                else Icon(Icons.Filled.Person, null)
                        }
                    },
                    label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedIconColor = AyooTheme.colors.navigationActive,
                        selectedTextColor = AyooTheme.colors.navigationActive,
                        unselectedIconColor = AyooTheme.colors.navigationInactive,
                        unselectedTextColor = AyooTheme.colors.navigationInactive
                    )
                )
            }
        }
    }
}

@Composable
private fun RiderHomeScreen(
    session: RiderSessionManager,
    refreshTick: Int,
    locationSync: RiderLocationSyncState,
    onRefresh: () -> Unit,
    onOpenJobs: () -> Unit,
    onOpenActive: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var dashboard by remember { mutableStateOf<RiderDashboard?>(null) }
    var loading by remember { mutableStateOf(true) }
    var toggling by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        val token = session.token ?: return
        loading = true
        scope.launch {
            try {
                dashboard = RiderApiClient.loadDashboard(token)
                dashboard?.rider?.onlineStatus?.let(session::updateOnlineStatus)
                error = null
            } catch (e: Exception) {
                error = e.message
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(refreshTick) { refresh() }

    val data = dashboard
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(18.dp))
            Text("AYOO Rider", fontSize = 29.sp, fontWeight = FontWeight.Bold)
            Text("Hi, ${data?.rider?.name ?: session.rider()?.name ?: "Rider"}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            val status = data?.rider?.onlineStatus ?: session.rider()?.onlineStatus ?: "offline"
            val isOnline = status == "online" || status == "busy"
            val statusColor = if (status == "busy") AyooTheme.colors.warning else if (isOnline) AyooTheme.colors.success else MaterialTheme.colorScheme.onSurfaceVariant
            Card(
                colors = CardDefaults.cardColors(containerColor = if (isOnline) AyooTheme.colors.successSurface else MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = statusColor, modifier = Modifier.size(22.dp))
                        Text(if (status == "busy") "BUSY" else if (isOnline) "ONLINE" else "OFFLINE", color = statusColor, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                    Text(
                        if (status == "busy") "You have an active delivery."
                        else if (isOnline) "You can receive available deliveries."
                        else "Go online to accept delivery jobs."
                    )
                    if(locationSync.latitude != null)
                        Text("Live GPS active • Nationwide", fontSize = 14.sp, color = AyooGreen, fontWeight = FontWeight.Bold)
                    if (!locationSync.permissionGranted || !locationSync.gpsEnabled) {
                        TextButton(onClick = {
                            val intent = if (!locationSync.permissionGranted) Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")) else Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                            runCatching { context.startActivity(intent) }
                        }) { Text("Enable GPS for bookings") }
                    }
                    Button(
                        onClick = {
                            if (status == "busy") return@Button
                            val next = if (isOnline) "offline" else "online"
                            toggling = true
                            scope.launch {
                                try {
                                    var onlinePoint: Pair<Double, Double>? = null
                                    if (next == "online") {
                                        if (!locationSync.permissionGranted) throw IllegalStateException("Allow location access to go online.")
                                        onlinePoint = resolveRiderRegistrationLocation(context)
                                            ?: throw IllegalStateException("Waiting for a fresh GPS location. Turn on GPS and try again.")
                                    }
                                    val updated = RiderApiClient.setOnlineStatus(session.token!!, next, onlinePoint?.first, onlinePoint?.second)
                                    session.updateOnlineStatus(updated)
                                    error = null
                                    onRefresh()
                                } catch (e: Exception) {
                                    error = e.message
                                } finally {
                                    toggling = false
                                }
                            }
                        },
                        enabled = !toggling && status != "busy" && (isOnline || locationSync.permissionGranted && locationSync.gpsEnabled),
                        colors = ButtonDefaults.buttonColors(containerColor = if (isOnline) AyooDark else AyooGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (toggling) "Updating..." else if (isOnline) "Go offline" else "Go online")
                    }
                }
            }
        }
        error?.let { message ->
            item { ErrorCard(message) { refresh() } }
        }
        if (loading && data == null) {
            item { CenterLoading() }
        } else if (data != null) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("Available", data.stats.availableOrders.toString(), Modifier.weight(1f))
                    StatCard("Active", data.stats.activeDeliveries.toString(), Modifier.weight(1f))
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("Today", data.stats.todayDeliveries.toString(), Modifier.weight(1f))
                    StatCard("Today earnings", peso(data.stats.todayEarnings), Modifier.weight(1f))
                }
            }
            item {
                Button(onClick = onOpenJobs, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = AyooPink)) {
                    Text("View available deliveries (${data.stats.availableOrders})")
                }
            }
            if (data.stats.activeDeliveries > 0) {
                item {
                    OutlinedButton(onClick = onOpenActive, modifier = Modifier.fillMaxWidth()) {
                        Text("Open active delivery")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun AvailableOrdersScreen(
    session: RiderSessionManager,
    refreshTick: Int,
    locationSync: RiderLocationSyncState,
    bookingsPaused: Boolean,
    onAccepted: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var orders by remember { mutableStateOf<List<RiderOrder>>(emptyList()) }
    var availabilityMessage by remember { mutableStateOf<String?>(null) }
    var pabiliJobs by remember { mutableStateOf<List<RiderPabiliJob>>(emptyList()) }
    var pharmacyJobs by remember { mutableStateOf<List<RiderPharmacyJob>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var acceptingId by remember { mutableStateOf<Long?>(null) }
    var decliningId by remember { mutableStateOf<Long?>(null) }
    var acceptingPharmacyId by remember { mutableStateOf<Long?>(null) }
    var decliningPharmacyId by remember { mutableStateOf<Long?>(null) }
    var navigationTarget by remember { mutableStateOf<NavigationTarget?>(null) }
    var previewOrder by remember { mutableStateOf<RiderOrder?>(null) }
    var detailOrder by remember { mutableStateOf<RiderOrder?>(null) }

    navigationTarget?.let { target ->
        NavigationChooserDialog(target = target, onDismiss = { navigationTarget = null })
    }
    detailOrder?.let { order ->
        ReadyPickupDetailsDialog(
            order = order,
            loading = acceptingId == order.id,
            onDismiss = { detailOrder = null },
            onViewMap = { detailOrder = null; previewOrder = order },
            onAccept = {
                acceptingId = order.id
                scope.launch {
                    try { RiderApiClient.acceptOrder(session.token!!, order.id); session.updateOnlineStatus("busy"); detailOrder = null; error = null; onAccepted() }
                    catch (e: Exception) { error = e.message }
                    finally { acceptingId = null }
                }
            }
        )
    }
    previewOrder?.let { order ->
        val current = if (locationSync.latitude != null && locationSync.longitude != null) LatLng(locationSync.latitude, locationSync.longitude) else null
        RiderJobMapPreview(
            order = order,
            current = current,
            loading = acceptingId == order.id,
            title = "Delivery route preview",
            dismissLabel = "Close",
            onDismiss = { previewOrder = null },
            onAccept = {
                acceptingId = order.id
                scope.launch {
                    try { RiderApiClient.acceptOrder(session.token!!, order.id); session.updateOnlineStatus("busy"); previewOrder = null; error = null; onAccepted() }
                    catch (e: Exception) { error = e.message }
                    finally { acceptingId = null }
                }
            }
        )
    }

    suspend fun load() {
        val token = session.token ?: return
        try {
            val availability = RiderApiClient.loadAvailableOrdersWithStatus(token)
            orders = availability.orders.sortedWith(compareByDescending<RiderOrder> { it.createdAt }.thenByDescending { it.id })
            availabilityMessage = availability.message
            pabiliJobs = RiderApiClient.loadAvailablePabili(token)
            pharmacyJobs = RiderApiClient.loadAvailablePharmacy(token)
            error = null
        } catch (e: Exception) {
            val message=e.message.orEmpty()
            if(message.contains("GPS is expired",ignoreCase=true)||message.contains("GPS is unavailable",ignoreCase=true)||message.contains("fresh GPS",ignoreCase=true)) {
                // Location recovery is automatic and retried by the foreground
                // service; do not expose internal freshness wording to riders.
                RiderLocationService.setRunning(context,true)
                error=null
                availabilityMessage="Checking for nearby jobs…"
            } else error=e.message
        } finally {
            loading = false
        }
    }

    LaunchedEffect(refreshTick) { load() }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000)
            load()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { Text("Nearby jobs · within 5 km", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp) }
        error?.let { message -> item { ErrorCard(message) { scope.launch { load() } } } }
        if (loading) item { CenterLoading() }
        if (!loading && orders.isEmpty() && pabiliJobs.isEmpty() && pharmacyJobs.isEmpty()) {
            item { EmptyCard(if (bookingsPaused) "Bookings paused. Enable a service in Settings." else availabilityMessage ?: "No Ready for pickup jobs are available right now.") }
        }
        items(orders, key = { it.id }) { order ->
            ReadyPickupCompactCard(
                order = order,
                accepting = acceptingId == order.id,
                onDetails = { if (!order.canAccept) Toast.makeText(context, order.acceptBlockReason ?: "This job is currently unavailable.", Toast.LENGTH_LONG).show() else if (acceptingId == null) detailOrder = order },
                onAccept = {
                    acceptingId = order.id
                    scope.launch {
                        try { RiderApiClient.acceptOrder(session.token!!, order.id); session.updateOnlineStatus("busy"); error = null; onAccepted() }
                        catch (e: Exception) { load(); error = e.message; Toast.makeText(context, e.message ?: "This job could not be accepted.", Toast.LENGTH_LONG).show() }
                        finally { acceptingId = null }
                    }
                }
            )
        }
        if (pabiliJobs.isNotEmpty()) {
            item { Text("Pabili jobs", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = AyooPink) }
            items(pabiliJobs, key = { "pabili-${it.id}" }) { job ->
                PabiliJobCard(job) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                decliningId = -job.id
                                scope.launch {
                                    try { RiderApiClient.declinePabili(session.token!!, job.id); error = null; load() }
                                    catch (e: Exception) { error = e.message }
                                    finally { decliningId = null }
                                }
                            },
                            enabled = acceptingId == null && decliningId == null,
                            modifier = Modifier.weight(.36f)
                        ) { Text(if (decliningId == -job.id) "Skipping..." else "Skip") }
                        Button(
                            onClick = {
                                acceptingId = -job.id
                                scope.launch {
                                    try {
                                        RiderApiClient.acceptPabili(session.token!!, job.id)
                                        session.updateOnlineStatus("busy")
                                        error = null
                                        onAccepted()
                                    } catch (e: Exception) { load(); error = e.message; Toast.makeText(context, e.message ?: "This job could not be accepted.", Toast.LENGTH_LONG).show() }
                                    finally { acceptingId = null }
                                }
                            },
                            enabled = job.canAccept && acceptingId == null && decliningId == null,
                            modifier = Modifier.weight(.64f),
                            colors = ButtonDefaults.buttonColors(containerColor = AyooPink)
                        ) { Text(if (acceptingId == -job.id) "Accepting..." else "Accept Pabili • ${peso(job.deliveryFee)}") }
                    }
                }
            }
        }
        if (pharmacyJobs.isNotEmpty()) {
            item { Text("Pharmacy deliveries", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = AyooPink) }
            items(pharmacyJobs, key = { "pharmacy-${it.id}" }) { job ->
                PharmacyJobCard(job) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                decliningPharmacyId = job.id
                                scope.launch {
                                    try { RiderApiClient.declinePharmacy(session.token!!, job.id); error = null; load() }
                                    catch (e: Exception) { error = e.message }
                                    finally { decliningPharmacyId = null }
                                }
                            },
                            enabled = acceptingId == null && decliningId == null && acceptingPharmacyId == null && decliningPharmacyId == null,
                            modifier = Modifier.weight(.36f)
                        ) { Text(if (decliningPharmacyId == job.id) "Skipping..." else "Skip") }
                        Button(
                            onClick = {
                                acceptingPharmacyId = job.id
                                scope.launch {
                                    try {
                                        RiderApiClient.acceptPharmacy(session.token!!, job.id)
                                        session.updateOnlineStatus("busy")
                                        error = null
                                        onAccepted()
                                    } catch (e: Exception) { load(); error = e.message; Toast.makeText(context, e.message ?: "This job could not be accepted.", Toast.LENGTH_LONG).show() }
                                    finally { acceptingPharmacyId = null }
                                }
                            },
                            enabled = job.canAccept && acceptingId == null && decliningId == null && acceptingPharmacyId == null && decliningPharmacyId == null,
                            modifier = Modifier.weight(.64f),
                            colors = ButtonDefaults.buttonColors(containerColor = AyooPink)
                        ) { Text(if (acceptingPharmacyId == job.id) "Accepting..." else "Accept Rx • ${peso(job.deliveryFee)}") }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun ActiveDeliveryScreen(
    session: RiderSessionManager,
    refreshTick: Int,
    openChatOrderId: Long?,
    onChatOpened: () -> Unit,
    onChanged: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val navigateAddress = rememberRiderAddressNavigation()
    var orders by remember { mutableStateOf<List<RiderOrder>>(emptyList()) }
    var pabiliJobs by remember { mutableStateOf<List<RiderPabiliJob>>(emptyList()) }
    var pharmacyJobs by remember { mutableStateOf<List<RiderPharmacyJob>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var actionLoading by remember { mutableStateOf(false) }
    var arrivedRecorded by remember { mutableStateOf(false) }
    var pabiliActualAmount by remember { mutableStateOf("") }
    var pabiliReceiptBase64 by remember { mutableStateOf<String?>(null) }
    var pabiliReceiptSelected by remember { mutableStateOf(false) }
    var chatOrder by remember { mutableStateOf<RiderOrder?>(null) }
    var handoverWaitingOrderId by remember { mutableStateOf<Long?>(null) }
    var deliveryLocationError by remember { mutableStateOf<String?>(null) }
    var navigationTarget by remember { mutableStateOf<NavigationTarget?>(null) }
    var cancelReasonOrder by remember { mutableStateOf<RiderOrder?>(null) }
    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Unable to read receipt image.")
                require(bytes.size <= 12 * 1024 * 1024) { "Receipt image must be 12 MB or smaller before optimization." }
                val webp: ByteArray = ImageUploadOptimizer.toWebp(bytes, maxSide = 2000, quality = 82)
                pabiliReceiptBase64 = Base64.encodeToString(webp, Base64.NO_WRAP)
                pabiliReceiptSelected = true
                error = null
            }.onFailure { error = it.message ?: "Unable to attach receipt." }
        }
    }

    var sharedTrip by remember { mutableStateOf<org.json.JSONObject?>(null) }
    suspend fun load() {
        try {
            sharedTrip = RiderApiClient.loadSharedTrip(session.token!!)
            orders = RiderApiClient.loadMyOrders(session.token!!)
            if (handoverWaitingOrderId != null && orders.none { it.id == handoverWaitingOrderId && it.status == "rider_assigned" }) {
                handoverWaitingOrderId = null
            }
            pabiliJobs = RiderApiClient.loadMyPabili(session.token!!)
            pharmacyJobs = RiderApiClient.loadMyPharmacy(session.token!!)
            error = null
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    LaunchedEffect(refreshTick) { load() }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000)
            load()
        }
    }

    val active = orders.firstOrNull { it.status in setOf("rider_assigned", "picked_up", "on_the_way") }
    var shoppingOrderId by remember { mutableStateOf<Long?>(null) }
    shoppingOrderId?.let { shoppingId ->
        RiderShoppingDialog(session.token.orEmpty(), shoppingId, orders.firstOrNull { it.id == shoppingId }) {
            shoppingOrderId = null
        }
    }
    val activePabili = pabiliJobs.firstOrNull { it.status in setOf("rider_assigned", "arrived_at_shop", "purchased", "on_the_way") }
    val activePharmacy = pharmacyJobs.firstOrNull { it.status in setOf("rider_assigned", "arrived_at_pharmacy", "picked_up", "on_the_way") }

    LaunchedEffect(openChatOrderId, orders) {
        val targetId = openChatOrderId ?: return@LaunchedEffect
        orders.firstOrNull { it.id == targetId }?.let {
            chatOrder = it
            onChatOpened()
        }
    }

    if (handoverWaitingOrderId != null && active?.id == handoverWaitingOrderId) {
        val orderReference = active!!.orderNo.ayooOrderReference()
        AlertDialog(
            onDismissRequest = {},
            title = { Text("HANDED TO RIDER $orderReference", textAlign = TextAlign.Center) },
            text = { Text("The vendor has not tapped HANDED TO RIDER yet. Ask the vendor to confirm the handover, then tap PICKUP $orderReference again.", textAlign = TextAlign.Center) },
            confirmButton = {
                Button(
                    onClick = {
                        val waitingOrder = active ?: return@Button
                        actionLoading = true
                        scope.launch {
                            try {
                                RiderApiClient.updateOrderStatus(session.token!!, waitingOrder.id, "picked_up")
                                handoverWaitingOrderId = null
                                error = null
                                load(); onChanged()
                            } catch (e: Exception) {
                                load()
                                if (orders.any { it.id == waitingOrder.id && it.status == "rider_assigned" }) error = e.message
                                else handoverWaitingOrderId = null
                            } finally { actionLoading = false }
                        }
                    },
                    enabled = !actionLoading
                ) { Text(if (actionLoading) "Checking…" else "Check status") }
            }
        )
    }

    deliveryLocationError?.let { message ->
        AlertDialog(
            onDismissRequest = { deliveryLocationError = null },
            title = { Text("Delivery location required") },
            text = { Text(message) },
            confirmButton = { Button(onClick = { deliveryLocationError = null }) { Text("OK") } }
        )
    }

    chatOrder?.let { order ->
        RiderOrderChatScreen(token = session.token!!, order = order, onBack = { chatOrder = null })
        return
    }
    navigationTarget?.let { target -> NavigationChooserDialog(target = target, onDismiss = { navigationTarget = null }) }
    cancelReasonOrder?.let { order ->
        RiderCancelReasonDialog(
            onDismiss = { cancelReasonOrder = null },
            onConfirm = { reason ->
                cancelReasonOrder = null
                actionLoading = true
                scope.launch {
                    try {
                        RiderApiClient.cancelAssignedOrder(session.token!!, order.id, reason)
                        session.updateOnlineStatus(RiderApiClient.loadDashboard(session.token!!).rider.onlineStatus)
                        error = null; arrivedRecorded = false; load(); onChanged()
                    } catch (e: Exception) { error = e.message } finally { actionLoading = false }
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        sharedTrip?.let { trip -> item { RiderSharedTripOverview(trip, orders) } }
        error?.let { message -> item { ErrorCard(message) { scope.launch { load() } } } }
        if (loading) item { CenterLoading() }
        orders.filter {
            it.fulfillmentMode == "smart_pabili" && (it.shoppingNeedsReconciliation || it.status == "rider_assigned") &&
                !(it.id == active?.id && it.status == "rider_assigned")
        }.forEach { shoppingOrder ->
            item {
                OutlinedButton(
                    onClick = { shoppingOrderId = shoppingOrder.id },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Shop & Deliver · ${shoppingOrder.orderNo.ayooOrderReference()}") }
            }
        }
        if (!loading && active == null && activePabili == null && activePharmacy == null) item { EmptyCard("You don't have an active delivery.") }
        active?.let { order ->
            item {
                DeliveryCard(
                    order = order,
                    showItems = true,
                    onNavigatePickup = { navigateAddress("Pickup: ${order.store.name}", order.store.address, order.store.latitude, order.store.longitude) },
                    onNavigateDelivery = { navigateAddress("Deliver to customer", order.deliveryAddress, order.deliveryLatitude, order.deliveryLongitude) }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { chatOrder = order }, modifier = Modifier.weight(1f)) {
                                Text("💬  Message")
                            }
                            OutlinedButton(
                                onClick = { com.jcdevstudio.ayooriderapp.calling.CallApi.launch(context,"order",order.id.toString()) },
                                enabled = true,
                                modifier = Modifier.weight(1f)
                            ) { Text("Call Customer") }
                        }
                        when (order.status) {
                            "rider_assigned" -> Button(
                                onClick = {
                                    if (order.fulfillmentMode == "smart_pabili") { shoppingOrderId = order.id; return@Button }
                                    actionLoading = true
                                    scope.launch {
                                        try {
                                            RiderApiClient.updateOrderStatus(session.token!!, order.id, "picked_up")
                                            error = null
                                            load(); onChanged()
                                        } catch (e: Exception) {
                                            if (e.message?.contains("HANDED TO RIDER", ignoreCase = true) == true || e.message?.contains("handover", ignoreCase = true) == true) {
                                                handoverWaitingOrderId = order.id
                                                error = null
                                            } else error = e.message
                                        } finally { actionLoading = false }
                                    }
                                },
                                enabled = !actionLoading,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = AyooPink)
                            ) { Text(if (order.fulfillmentMode == "smart_pabili") "SHOP & DELIVER" else "PICKUP ${order.orderNo.ayooOrderReference()}") }
                            "picked_up", "on_the_way" -> Button(
                                onClick = {
                                    actionLoading = true
                                    scope.launch {
                                        try {
                                            RiderApiClient.updateOrderStatus(session.token!!, order.id, "delivered")
                                            session.updateOnlineStatus(RiderApiClient.loadDashboard(session.token!!).rider.onlineStatus)
                                            error = null
                                            load(); onChanged()
                                        } catch (e: Exception) {
                                            if (e.message?.contains("20 meters", ignoreCase = true) == true || e.message?.contains("delivery location", ignoreCase = true) == true) {
                                                deliveryLocationError = e.message ?: "You are not at the delivery location yet."
                                                error = null
                                            } else error = e.message
                                        } finally { actionLoading = false }
                                    }
                                },
                                enabled = !actionLoading,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = AyooSuccessFilled)
                            ) { Text("Delivered") }
                        }
                    }
                }
            }
        }
        activePabili?.let { job ->
            item {
                PabiliJobCard(job) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { navigateAddress("Pabili pickup", job.buyFrom, job.pickupLatitude, job.pickupLongitude) }, modifier = Modifier.weight(1f)) { Text("Map to shop") }
                            OutlinedButton(onClick = { navigateAddress("Deliver to customer", job.deliveryAddress, job.deliveryLatitude, job.deliveryLongitude) }, modifier = Modifier.weight(1f)) { Text("Map to customer") }
                        }
                        when (job.status) {
                            "rider_assigned" -> {
                                Button(
                                    onClick = { actionLoading = true; scope.launch { try { RiderApiClient.markPabiliArrived(session.token!!, job.id); error = null; load(); onChanged() } catch (e: Exception) { error = e.message } finally { actionLoading = false } } },
                                    enabled = !actionLoading,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = AyooWarningFilled)
                                ) { Text("I've arrived at the shop") }
                                TextButton(
                                    onClick = { actionLoading = true; scope.launch { try { RiderApiClient.releasePabili(session.token!!, job.id); session.updateOnlineStatus(RiderApiClient.loadDashboard(session.token!!).rider.onlineStatus); error = null; load(); onChanged() } catch (e: Exception) { error = e.message } finally { actionLoading = false } } },
                                    enabled = !actionLoading,
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Release Pabili before purchase") }
                            }
                            "arrived_at_shop" -> {
                                OutlinedTextField(
                                    value = pabiliActualAmount,
                                    onValueChange = { pabiliActualAmount = it.filter { ch -> ch.isDigit() || ch == '.' }; error = null },
                                    label = { Text("Actual receipt amount") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    colors = ayooOutlinedTextFieldColors()
                                )
                                OutlinedButton(onClick = { receiptPicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) { Text(if (pabiliReceiptSelected) "✓ Receipt selected" else "Upload actual store receipt") }
                                Button(
                                    onClick = {
                                        val amount = pabiliActualAmount.toDoubleOrNull()
                                        when {
                                            amount == null || amount <= 0 -> error = "Enter the actual amount on the receipt."
                                            pabiliReceiptBase64.isNullOrBlank() -> error = "Upload the actual store receipt."
                                            else -> {
                                                actionLoading = true
                                                scope.launch {
                                                    try {
                                                        RiderApiClient.confirmPabiliPurchase(session.token!!, job.id, amount, pabiliReceiptBase64!!)
                                                        pabiliActualAmount = ""; pabiliReceiptBase64 = null; pabiliReceiptSelected = false; error = null
                                                        load(); onChanged()
                                                    } catch (e: Exception) { error = e.message } finally { actionLoading = false }
                                                }
                                            }
                                        }
                                    },
                                    enabled = !actionLoading,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = AyooWarningFilled)
                                ) { Text("Confirm items purchased") }
                            }
                            "purchased" -> Button(
                                onClick = { actionLoading = true; scope.launch { try { RiderApiClient.updatePabiliStatus(session.token!!, job.id, "on_the_way"); error = null; load(); onChanged() } catch (e: Exception) { error = e.message } finally { actionLoading = false } } },
                                enabled = !actionLoading,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = AyooPink)
                            ) { Text("Start delivery • On the way") }
                            "on_the_way" -> Button(
                                onClick = { actionLoading = true; scope.launch { try { RiderApiClient.updatePabiliStatus(session.token!!, job.id, "delivered"); session.updateOnlineStatus(RiderApiClient.loadDashboard(session.token!!).rider.onlineStatus); error = null; load(); onChanged() } catch (e: Exception) { error = e.message } finally { actionLoading = false } } },
                                enabled = !actionLoading,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = AyooSuccessFilled)
                            ) { Text("Pabili delivered") }
                        }
                    }
                }
            }
        }
        activePharmacy?.let { job ->
            item {
                PharmacyJobCard(job) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    navigateAddress("Pharmacy pickup", job.pharmacyAddress.ifBlank { job.pharmacyName }, job.pharmacyLatitude, job.pharmacyLongitude)
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("Map to pharmacy") }
                            OutlinedButton(
                                onClick = { navigateAddress("Deliver to customer", job.deliveryAddress, job.deliveryLatitude, job.deliveryLongitude) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Map to customer") }
                        }
                        when (job.status) {
                            "rider_assigned" -> {
                                Button(
                                    onClick = { actionLoading = true; scope.launch { try { RiderApiClient.markPharmacyArrived(session.token!!, job.id); error = null; load(); onChanged() } catch (e: Exception) { error = e.message } finally { actionLoading = false } } },
                                    enabled = !actionLoading,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = AyooWarningFilled)
                                ) { Text("I've arrived at the pharmacy") }
                                TextButton(
                                    onClick = { actionLoading = true; scope.launch { try { RiderApiClient.releasePharmacy(session.token!!, job.id); session.updateOnlineStatus(RiderApiClient.loadDashboard(session.token!!).rider.onlineStatus); error = null; load(); onChanged() } catch (e: Exception) { error = e.message } finally { actionLoading = false } } },
                                    enabled = !actionLoading,
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Release pharmacy delivery before pickup") }
                            }
                            "arrived_at_pharmacy" -> Button(
                                onClick = { actionLoading = true; scope.launch { try { RiderApiClient.updatePharmacyStatus(session.token!!, job.id, "picked_up"); error = null; load(); onChanged() } catch (e: Exception) { error = e.message } finally { actionLoading = false } } },
                                enabled = !actionLoading,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = AyooWarningFilled)
                            ) { Text("Medicines picked up") }
                            "picked_up" -> Button(
                                onClick = { actionLoading = true; scope.launch { try { RiderApiClient.updatePharmacyStatus(session.token!!, job.id, "on_the_way"); error = null; load(); onChanged() } catch (e: Exception) { error = e.message } finally { actionLoading = false } } },
                                enabled = !actionLoading,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = AyooPink)
                            ) { Text("Start delivery • On the way") }
                            "on_the_way" -> Button(
                                onClick = { actionLoading = true; scope.launch { try { RiderApiClient.updatePharmacyStatus(session.token!!, job.id, "delivered"); session.updateOnlineStatus(RiderApiClient.loadDashboard(session.token!!).rider.onlineStatus); error = null; load(); onChanged() } catch (e: Exception) { error = e.message } finally { actionLoading = false } } },
                                enabled = !actionLoading,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = AyooSuccessFilled)
                            ) { Text("Medicines delivered") }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

private enum class FinanceSection(val label: String) {
    EARNINGS("Earnings"),
    BALANCE("COD"),
    PERFORMANCE("Stats"),
    RECENT("History")
}

@Composable
private fun EarningsScreen(session: RiderSessionManager, refreshTick: Int) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var finance by remember { mutableStateOf<RiderFinanceData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var success by remember { mutableStateOf<String?>(null) }
    var section by remember { mutableStateOf(FinanceSection.EARNINGS) }
    val financeScrollState = rememberLazyListState()
    LaunchedEffect(section) { financeScrollState.scrollToItem(0) }
    var payoutAmount by remember { mutableStateOf("") }
    var payoutNote by remember { mutableStateOf("") }
    var payoutSubmitting by remember { mutableStateOf(false) }
    var codRemittanceAmount by remember { mutableStateOf("") }
    var codRemittanceNote by remember { mutableStateOf("") }
    var codRemittanceKey by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var codRemittanceSubmitting by remember { mutableStateOf(false) }
    var topupDialogVisible by remember { mutableStateOf(false) }
    var topupSubmitting by remember { mutableStateOf(false) }
    var codPaymentPage by remember { mutableStateOf<String?>(null) }
    val codPaymentPrefs=remember { context.getSharedPreferences("ayoo_cod_payments",Context.MODE_PRIVATE) }
    val codOwnerKey="reference_${session.token.hashCode()}"
    var codTopupReference by remember { mutableStateOf(codPaymentPrefs.getString(codOwnerKey,"").orEmpty()) }
    var codRequestKey by remember { mutableStateOf(UUID.randomUUID().toString().replace("-","")) }
    var codPaymentAmount by remember { mutableStateOf("") }
    var codPaymentMethods by remember { mutableStateOf<List<String>>(emptyList()) }
    var codLastPaymentMethod by remember { mutableStateOf<String?>(null) }

    var recentFilter by remember { mutableStateOf("all") }

    suspend fun load() {
        try {
            if(codTopupReference.isNotBlank()) {
                val status=RiderApiClient.checkCodTopup(session.token!!,codTopupReference)
                if(status=="paid") {codTopupReference="";codPaymentPrefs.edit().remove(codOwnerKey).apply();codRequestKey=UUID.randomUUID().toString().replace("-","");success="COD balance payment confirmed. Your available capacity has been updated."}
            }
            finance = RiderApiClient.loadFinance(session.token!!)
            if(codPaymentMethods.isEmpty()) try { codPaymentMethods=RiderApiClient.loadCodPaymentMethods(session.token!!) } catch (_:Exception) { }
            error = null
        } catch (e: Exception) {
            error = if (e.message?.contains("Server error", ignoreCase = true) == true) {
                "Earnings are temporarily unavailable."
            } else {
                e.message ?: "Unable to load earnings."
            }
        } finally {
            loading = false
        }
    }
    LaunchedEffect(refreshTick) { load() }

    codPaymentPage?.let { destination -> WalletPaymentDialog(destination,onClose={codPaymentPage=null;scope.launch { load() }},onReturn={codPaymentPage=null;scope.launch { load() }}) }

    fun startCodTopup(method: String) {
        val creditSummary=finance?.summary
        if(creditSummary?.codCreditAllocation==true){val amount=codPaymentAmount.toDoubleOrNull();if(amount==null||amount<20.0||amount>creditSummary.requestableRemittance){error="Enter an amount from ₱20 up to ${peso(creditSummary.requestableRemittance)}.";return}}
        val paymentRequestKey=if(codLastPaymentMethod!=null&&codLastPaymentMethod!=method)UUID.randomUUID().toString().replace("-","") else codRequestKey
        codLastPaymentMethod=method;codRequestKey=paymentRequestKey
        topupSubmitting = true
        error = null
        scope.launch {
            try {
                val result = RiderApiClient.topUpCodAllocation(
                    session.token!!,
                    method,
                    paymentRequestKey,
                    if (finance?.summary?.codCreditAllocation == true) codPaymentAmount.toDoubleOrNull() else null
                )
                topupDialogVisible = false
                if (result.action == "completed") {
                    success = result.message.ifBlank { "COD balance updated successfully." }
                    load()
                } else {
                    val destination = result.url ?: if(result.action=="checkout") "" else throw IllegalStateException("Payment page is unavailable.")
                    val uri = Uri.parse(destination)
                    check(destination.isBlank() || paymentAuthorizationUrl(destination) || (result.action=="open_wallet" && (uri.scheme=="https" || !AppEnvironment.isProduction && uri.scheme=="http"))) { "Invalid payment destination." }
                    if(result.action=="checkout") {
                        codTopupReference=result.reference.orEmpty();codPaymentPrefs.edit().putString(codOwnerKey,codTopupReference).apply()
                        if(destination.isNotBlank()){check(paymentAuthorizationUrl(destination)){"Invalid payment destination."};codPaymentPage=destination}
                    } else context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                    success = if (result.action == "open_wallet") {
                        "Add funds to AYOO Pay, then return here and try again."
                    } else {
                        "Complete the exact payment. Your COD capacity updates only after PayMongo confirms it."
                    }
                }
            } catch (e: Exception) {
                error = e.message ?: "Unable to start the COD balance payment."
            } finally {
                topupSubmitting = false
            }
        }
    }

    val data = finance
    Column(Modifier.fillMaxSize()) {
        FinanceSectionTabs(section) { section = it; success = null }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = financeScrollState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            error?.let { message -> item { ErrorCard(message) { scope.launch { load() } } } }
            success?.let { message -> item { Surface(color = AyooTheme.colors.successSurface, shape = RoundedCornerShape(14.dp)) { Text(message, Modifier.padding(14.dp), color = AyooGreen, fontWeight = FontWeight.Bold) } } }
            if (loading && data == null) item { CenterLoading() }
            data?.let { f ->
                val s = f.summary
                when (section) {
                    FinanceSection.EARNINGS -> {
                        item {
                            FinanceHeroCard("Today's non-COD earnings", peso(s.todayWithdrawableEarnings), "${s.totalDeliveries} completed deliveries")
                        }
                        item {
                            val savedGcash = listOfNotNull(
                                f.gcashName?.takeIf { it.isNotBlank() },
                                f.gcashNumber?.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            Surface(color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .55f))) {
                                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text("Cashout to GCash", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    FinanceValueRow("Available cashout", peso(s.payoutAvailable), AyooGreen)
                                    FinanceValueRow("Minimum cashout", peso(s.minimumPayout))
                                    Text("COD cash kept appears in History. Only separately cleared funds are available for GCash cashout.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                    if (s.settlementPayoutMode) Text("TEST accounting earnings: ${peso(s.accountingEligibleEarnings)}. These are not yet cash-backed or available to withdraw.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                                    Text(
                                        if (savedGcash.isBlank()) "Save your GCash details in Account first."
                                        else "Destination: $savedGcash",
                                        color = if (savedGcash.isBlank()) MaterialTheme.colorScheme.error else AyooGreen,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedTextField(payoutAmount, { payoutAmount = it.filter { ch -> ch.isDigit() || ch == '.' }; error = null }, label = { Text("Cashout amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth(), colors = ayooOutlinedTextFieldColors())
                                    OutlinedTextField(payoutNote, { payoutNote = it.take(300) }, label = { Text("Note (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth(), colors = ayooOutlinedTextFieldColors())
                                    Button(
                                        onClick = {
                                            val amount = payoutAmount.toDoubleOrNull()
                                            when {
                                                amount == null || amount < s.minimumPayout -> error = "Enter a cashout amount of at least ${peso(s.minimumPayout)}."
                                                amount > s.payoutAvailable -> error = "Amount is higher than your available earnings."
                                                savedGcash.isBlank() -> error = "Save your GCash account in Account first."
                                                else -> {
                                                    payoutSubmitting = true
                                                    scope.launch {
                                                        try {
                                                            RiderApiClient.submitPayout(session.token!!, amount, payoutNote)
                                                            payoutAmount = ""; payoutNote = ""; success = "Cashout request sent to your saved GCash account."; load()
                                                        } catch (e: Exception) { error = e.message ?: "Unable to request cashout." }
                                                        finally { payoutSubmitting = false }
                                                    }
                                                }
                                            }
                                        },
                                        enabled = !payoutSubmitting && s.payoutAvailable >= s.minimumPayout && savedGcash.isNotBlank(),
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = AyooPinkDeep)
                                    ) { Text(if (payoutSubmitting) "Submitting…" else "Withdraw to GCash", fontWeight = FontWeight.Bold) }
                                    WalletLaunchButton(session.token, "Secure cashout")
                                }
                            }
                        }
                        s.expressEarnings?.let { express ->
                            item {
                                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .45f))) {
                                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("AYOO Express earnings", style = MaterialTheme.typography.titleMedium)
                                        Text(peso(express.earningsCents / 100.0), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                        Text("${express.deliveries} completed deliveries", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        FinanceValueRow("Cash earnings", peso(express.cashEarningsCents / 100.0))
                                        FinanceValueRow("Prepaid earnings", peso(express.prepaidEarningsCents / 100.0))
                                        FinanceValueRow("Commission settled from earnings", peso(express.commissionOffsetCents / 100.0))
                                        HorizontalDivider()
                                        FinanceValueRow("Commission due", peso(express.commissionDueCents / 100.0), if (express.commissionDueCents > 0) AyooOrange else AyooGreen)
                                        if (express.commissionDueCents > 0) Text("Future prepaid Express fare earnings will settle this balance.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .45f))
                            ) {
                                Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text("My Cash Advances",fontSize = 18.sp,fontWeight = FontWeight.Bold)
                                    Text("Personal money used to pay stores. Reimbursement is separate from earnings and GCash cashout.",fontSize = 14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                    FinanceValueRow("Pending receipt / Finance review",peso(f.cashAdvances.pendingCents/100.0),AyooOrange)
                                    FinanceValueRow("Approved, awaiting payout",peso(f.cashAdvances.approvedCents/100.0),AyooPinkDeep)
                                    FinanceValueRow("Recovered from customer COD",peso(f.cashAdvances.codOffsetCents/100.0),AyooGreen)
                                    FinanceValueRow("AYOO reimbursements paid",peso(f.cashAdvances.reimbursedCents/100.0),AyooGreen)
                                    Text("Cash retained from COD and cash advance reimbursements do not increase withdrawable earnings.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if(f.cashAdvances.claims.isNotEmpty()) {
                                        HorizontalDivider(color=MaterialTheme.colorScheme.outline.copy(alpha=.3f))
                                        f.cashAdvances.claims.take(5).forEach { claim ->
                                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
                                                Text("Order #${claim.orderId}",modifier=Modifier.weight(1f),color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize = 14.sp)
                                                Text(claim.status.replace('_',' ').replaceFirstChar{it.uppercase()},fontSize = 14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1)
                                                Text(peso(claim.amountCents/100.0),fontSize = 14.sp,fontWeight=FontWeight.Bold,maxLines=1,softWrap=false)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FinanceMetricCard("Week non-COD", peso(s.weekWithdrawableEarnings), Modifier.weight(1f))
                                FinanceMetricCard("Month non-COD", peso(s.monthWithdrawableEarnings), Modifier.weight(1f))
                            }
                        }
                    }
                    FinanceSection.BALANCE -> {
                        item {
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, AyooGreen.copy(alpha = .35f))) {
                                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text("Available COD capacity", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(peso(s.availableCodCapacity), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = AyooGreen)
                                    if (!s.codCreditAllocation) FinanceValueRow("Funded COD reserve", peso(s.fundedCodReserve))
                                    if (s.codReserveGap > 0) FinanceValueRow("Reserve still to refill", peso(s.codReserveGap), AyooOrange)
                                    FinanceValueRow("COD limit", peso(s.codLimit))
                                    FinanceValueRow("Used COD capacity", peso(s.activeCodExposure))
                                    FinanceValueRow("Reserved for active deliveries", peso(s.reservedCodExposure))
                                    FinanceValueRow("Collected cash to return", peso(s.cashOnHand))
                                    FinanceValueRow("COD earnings retained / applied", peso(s.totalEarningsAppliedToCod), AyooGreen)
                                    if (s.legacyUnreconciledCod > 0) FinanceValueRow("Unreconciled previous COD", peso(s.legacyUnreconciledCod), AyooOrange)
                                    if (s.codRestricted) Text(s.codRestrictionReason ?: "COD is restricted pending admin review.", color = MaterialTheme.colorScheme.error, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text("Accept COD jobs only within your available balance.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                        if (s.codCreditAllocation) item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Pay COD Balance", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    FinanceValueRow("Payable collected COD", peso(s.requestableRemittance))
                                    if (s.codPending > 0) FinanceValueRow("Awaiting receipt confirmation", peso(s.codPending))
                                    Text("Pay the full balance or enter a smaller amount. Capacity returns only after PayMongo confirms the payment.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                                    Button(onClick = { codPaymentAmount = String.format(Locale.US,"%.2f",s.requestableRemittance);codRequestKey=UUID.randomUUID().toString().replace("-","");topupDialogVisible = true }, enabled = !topupSubmitting && s.requestableRemittance >= 20.0, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = AyooPinkDeep)) {
                                        Text(if (s.requestableRemittance > 0) "Pay COD Balance" else "COD balance is paid", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    }
                                    if (s.requestableRemittance in 0.01..19.99) Text("PayMongo minimum is ₱20. This small balance will remain visible until it can be combined with another COD payment or settled through AYOO support.", color = AyooOrange, fontSize = 14.sp)
                                }
                            }
                        } else item {
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, AyooOrange.copy(alpha = .4f))) {
                                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text("Top up COD allocation", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(peso(s.codReserveGap), fontSize = 38.sp, fontWeight = FontWeight.Bold, color = AyooTheme.colors.warning)
                                    Text("Exact amount needed to restore your ${peso(s.codLimit)} COD allocation.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                    FinanceValueRow("COD cash on hand", peso(s.cashOnHand))
                                    Text("Collected ${peso(s.codCollected)} • Remitted ${peso(s.codRemitted)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                                    if (s.codPending > 0) Text("Pending confirmation: ${peso(s.codPending)}", color = AyooOrange, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Button(
                                        onClick = { topupDialogVisible = true },
                                        enabled = !topupSubmitting && s.codReserveGap > 0,
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                    ) { Text(if (s.codReserveGap > 0) "Top up ${peso(s.codReserveGap)}" else "COD allocation is full", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                    FinanceSection.PERFORMANCE -> {
                        item { FinanceHeroCard("Completed deliveries", s.totalDeliveries.toString(), "All completed AYOO jobs") }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FinanceMetricCard("Rider rating", "★ ${String.format(Locale.US, "%.1f", s.riderRating)}", Modifier.weight(1f))
                                FinanceMetricCard("Customer ratings", s.ratingCount.toString(), Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FinanceMetricCard("Acceptance", String.format(Locale.US, "%.1f%%", s.acceptanceRate), Modifier.weight(1f))
                                FinanceMetricCard("Accepted", s.acceptedJobs.toString(), Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FinanceMetricCard("Skipped", s.declinedJobs.toString(), Modifier.weight(1f))
                                FinanceMetricCard("Released", s.cancelledJobs.toString(), Modifier.weight(1f))
                            }
                        }
                    }
                    FinanceSection.RECENT -> {
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("all" to "All", "wallet" to "Wallet", "cod" to "COD").forEach { (key, label) ->
                                    val selected = recentFilter == key
                                    Surface(
                                        modifier = Modifier.weight(1f).clickable { recentFilter = key },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) AyooPinkDeep else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, if (selected) AyooPinkDeep else AyooOutline)
                                    ) { Text(label, Modifier.padding(vertical = 11.dp), textAlign = TextAlign.Center, color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                        val shown = f.deliveries.filter {
                            recentFilter == "all" || (recentFilter == "cod" && it.paymentMethod.equals("cod", true)) || (recentFilter == "wallet" && !it.paymentMethod.equals("cod", true))
                        }
                        if (shown.isEmpty()) item { EmptyCard("No matching completed deliveries yet.") }
                        items(shown, key = { "delivery-${it.orderNo}" }) { delivery -> FinanceDeliveryRow(delivery) }
                        if (f.payouts.isNotEmpty()) {
                            item { Text("Cashout history", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                            items(f.payouts, key = { "payout-${it.id}" }) { payout ->
                                FinanceHistoryRow("GCash cashout", payout.requestedAt, peso(payout.amount), payout.status)
                            }
                        }
                        if (f.remittances.isNotEmpty()) {
                            item { Text("COD remittance history", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                            items(f.remittances, key = { "remittance-${it.id}" }) { remittance ->
                                FinanceHistoryRow("Remittance #${remittance.id}", remittance.submittedAt, peso(remittance.amount), remittance.status)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(14.dp)) }
        }

    }

    if (topupDialogVisible && data != null) {
        AlertDialog(
            onDismissRequest = { if (!topupSubmitting) topupDialogVisible = false },
            title = { Text(if(data.summary.codCreditAllocation) "Pay COD Balance" else "Top up COD allocation", fontSize = 22.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if(data.summary.codCreditAllocation) {
                        Text("Remaining balance ${peso(data.summary.requestableRemittance)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                        OutlinedTextField(codPaymentAmount,{ value -> codPaymentAmount=value.filter { it.isDigit()||it=='.' }.take(12);codRequestKey=UUID.randomUUID().toString().replace("-","") },label={Text("Amount to pay")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),singleLine=true,modifier=Modifier.fillMaxWidth())
                        TextButton(onClick={codPaymentAmount=String.format(Locale.US,"%.2f",data.summary.requestableRemittance);codRequestKey=UUID.randomUUID().toString().replace("-","")}){Text("Pay full balance ${peso(data.summary.requestableRemittance)}",fontWeight=FontWeight.Bold)}
                        Text("Choose payment method", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        val paymentLabels=mapOf("gcash" to "GCash","paymaya" to "Maya","qrph" to "QR Ph","card" to "Debit / Credit Card","grab_pay" to "GrabPay","shopee_pay" to "ShopeePay","dob" to "BPI Online","dob_ubp" to "UnionBank Online")
                        if(codPaymentMethods.isEmpty()) Text("Payment methods are temporarily unavailable. Refresh and try again.",color=MaterialTheme.colorScheme.error,fontSize = 14.sp)
                        codPaymentMethods.forEachIndexed { index, method ->
                            if(index==0) Button(onClick={startCodTopup(method)},enabled=!topupSubmitting,modifier=Modifier.fillMaxWidth().height(50.dp)){Text(paymentLabels[method]?:method,fontSize=16.sp,fontWeight=FontWeight.Bold)}
                            else OutlinedButton(onClick={startCodTopup(method)},enabled=!topupSubmitting,modifier=Modifier.fillMaxWidth().height(50.dp)){Text(paymentLabels[method]?:method,fontSize=16.sp,fontWeight=FontWeight.Bold)}
                        }
                    } else {
                        Text("Amount needed", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                        Text(peso(data.summary.codReserveGap), color = MaterialTheme.colorScheme.primary, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                        Text("Choose how to fund your COD allocation.", fontSize = 15.sp)
                        Button(onClick = { startCodTopup("ayoo_pay") }, enabled = !topupSubmitting, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("AYOO Pay", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                        OutlinedButton(onClick = { startCodTopup("gcash") }, enabled = !topupSubmitting, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("GCash", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    }
                    if (topupSubmitting) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator(Modifier.size(28.dp)) }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { topupDialogVisible = false }, enabled = !topupSubmitting) { Text("Cancel") } }
        )
    }
}

@Composable
private fun FinanceSectionTabs(selected: FinanceSection, onSelected: (FinanceSection) -> Unit) {
    TabRow(selectedTabIndex = selected.ordinal, containerColor = MaterialTheme.colorScheme.surface) {
        FinanceSection.entries.forEach { item ->
            Tab(selected = item == selected, onClick = { onSelected(item) },
                text = { Text(item.label) }, selectedContentColor = AyooTheme.colors.navigationActive,
                unselectedContentColor = AyooTheme.colors.navigationInactive)
        }
    }
}

@Composable
private fun FinanceHeroCard(title: String, value: String, subtitle: String) {
    RiderSectionCard {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Text(value, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun FinanceMetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .55f))) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            Text(value, color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FinanceValueRow(label: String, value: String, valueColor: Color? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The label gets the flexible space; long text wraps instead of squeezing
        // the peso value into single-character vertical lines on narrow phones.
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            modifier = Modifier.widthIn(min = 80.dp),
            color = valueColor ?: MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun FinanceDeliveryRow(delivery: com.jcdevstudio.ayooriderapp.model.RiderFinanceDelivery) {
    Surface(color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .55f))) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            if (!delivery.storeLogoUrl.isNullOrBlank()) RiderRemoteImage(delivery.storeLogoUrl, Modifier.size(46.dp).clip(CircleShape))
            else Surface(Modifier.size(46.dp), shape = CircleShape, color = AyooPinkSoft) { Box(contentAlignment = Alignment.Center) { Text(delivery.storeName.take(2).uppercase(), color = AyooPinkDeep, fontWeight = FontWeight.Bold) } }
            Column(Modifier.weight(1f)) {
                Text(delivery.orderNo, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                Text(delivery.storeName, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(delivery.paymentMethod.uppercase(Locale.getDefault()) + if (delivery.codCollected > 0) " • ${peso(delivery.codCollected)}" else "", color = if (delivery.paymentMethod.equals("cod", true)) AyooPinkDeep else AyooPurple, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("+${peso(delivery.deliveryFee)} gross", color = AyooGreen, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                if (delivery.earningsAppliedToCod > 0) Text(if (delivery.paymentMethod.equals("cod", true)) "${peso(delivery.earningsAppliedToCod)} kept from COD cash" else "${peso(delivery.earningsAppliedToCod)} paid to old COD", color = AyooPinkDeep, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("${peso(delivery.withdrawableEarning)} available", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(delivery.deliveredAt, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun FinanceHistoryRow(title: String, date: String, amount: String, status: String) {
    Surface(color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Row(Modifier.fillMaxWidth().padding(13.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) { Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold); Text(date, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp) }
            Column(horizontalAlignment = Alignment.End) { Text(amount, fontWeight = FontWeight.Bold); Text(status.uppercase(Locale.getDefault()), color = if (status in listOf("paid", "confirmed")) AyooGreen else AyooOrange, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun LegacyEarningsScreen(session: RiderSessionManager, refreshTick: Int) {
    val scope = rememberCoroutineScope()
    var finance by remember { mutableStateOf<RiderFinanceData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var success by remember { mutableStateOf<String?>(null) }
    var remittanceAmount by remember { mutableStateOf("") }
    var remittanceNote by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var payoutAmount by remember { mutableStateOf("") }
    var payoutNote by remember { mutableStateOf("") }
    var payoutSubmitting by remember { mutableStateOf(false) }

    suspend fun load() {
        try {
            finance = RiderApiClient.loadFinance(session.token!!)
            error = null
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }
    LaunchedEffect(refreshTick) { load() }

    val data = finance
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(18.dp))
            Text("Earnings & COD", fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("Delivery earnings, performance and cash remittance.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        error?.let { message -> item { ErrorCard(message) { scope.launch { load() } } } }
        success?.let { message -> item { Card(colors = CardDefaults.cardColors(containerColor = AyooTheme.colors.successSurface)) { Text(message, Modifier.padding(14.dp), color = AyooGreen, fontWeight = FontWeight.Bold) } } }
        if (loading && data == null) item { CenterLoading() }
        data?.let { f ->
            val s = f.summary
            item {
                Card(colors = CardDefaults.cardColors(containerColor = AyooPinkSoft), shape = RoundedCornerShape(8.dp)) {
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Text("Today's earnings", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(peso(s.todayEarnings), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = AyooPink)
                        Text("${s.totalDeliveries} total completed deliveries")
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("This week", peso(s.weekEarnings), Modifier.weight(1f))
                    StatCard("This month", peso(s.monthEarnings), Modifier.weight(1f))
                }
            }
            item { StatCard("All-time delivery earnings", peso(s.totalEarnings), Modifier.fillMaxWidth()) }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = AyooPinkSoft), shape = RoundedCornerShape(8.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Earnings cashout", fontWeight = FontWeight.Bold)
                        Text("Available ${peso(s.payoutAvailable)} • minimum ${peso(s.minimumPayout)}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (s.payoutReserved > 0) Text("Pending / approved: ${peso(s.payoutReserved)}", fontSize = 14.sp, color = AyooOrange)
                        val savedGcash = listOfNotNull(f.gcashName?.takeIf { it.isNotBlank() }, f.gcashNumber?.takeIf { it.isNotBlank() }).joinToString(" • ")
                        if (savedGcash.isBlank()) {
                            Text("Save your GCash account first in Account → Cashout GCash.", fontSize = 14.sp, color = MaterialTheme.colorScheme.error)
                        } else {
                            Text("Cashout destination: $savedGcash", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AyooGreen)
                        }
                        OutlinedTextField(payoutAmount, { payoutAmount = it.filter { ch -> ch.isDigit() || ch == '.' }; error = null; success = null }, label = { Text("Cashout amount") }, supportingText = { Text("Minimum ${peso(s.minimumPayout)} up to your available earnings.") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth(), colors = ayooOutlinedTextFieldColors())
                        OutlinedTextField(payoutNote, { payoutNote = it.take(300) }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth(), colors = ayooOutlinedTextFieldColors())
                        Button(
                            enabled = !payoutSubmitting && s.payoutAvailable >= s.minimumPayout && savedGcash.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = AyooPink),
                            onClick = {
                                val amount = payoutAmount.toDoubleOrNull()
                                when {
                                    amount == null || amount < s.minimumPayout -> error = "Enter a cashout amount of at least ${peso(s.minimumPayout)}."
                                    amount > s.payoutAvailable -> error = "Amount is higher than your available earnings."
                                    savedGcash.isBlank() -> error = "Save your GCash account in Account first."
                                    else -> {
                                        payoutSubmitting = true
                                        scope.launch {
                                            try {
                                                RiderApiClient.submitPayout(session.token!!, amount, payoutNote)
                                                payoutAmount = ""; payoutNote = ""; success = "Cashout request submitted to your saved GCash account."; load()
                                            } catch (e: Exception) { error = e.message ?: "Unable to request cashout." } finally { payoutSubmitting = false }
                                        }
                                    }
                                }
                            }
                        ) { Text(if (payoutSubmitting) "Submitting..." else "Cash out to GCash") }
                        WalletLaunchButton(session.token, "Secure cashout")
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = if(s.codRestricted) AyooTheme.colors.errorSurface else AyooTheme.colors.successSurface), shape = RoundedCornerShape(8.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Available COD balance", fontWeight = FontWeight.Bold)
                        Text(peso(s.availableCodCapacity), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = if(s.codRestricted)MaterialTheme.colorScheme.error else AyooGreen)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                            Text("Funded COD reserve",fontSize = 14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(peso(s.fundedCodReserve),fontSize = 14.sp,fontWeight=FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                            Text("COD limit",fontSize = 14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(peso(s.codLimit),fontSize = 14.sp,fontWeight=FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                            Text("Active COD exposure",fontSize = 14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(peso(s.activeCodExposure),fontSize = 14.sp,fontWeight=FontWeight.Bold)
                        }
                        if(s.codRestricted)Text("COD restricted: ${s.codRestrictionReason ?: "Admin review required"}",fontSize = 14.sp,color=MaterialTheme.colorScheme.error,fontWeight=FontWeight.Bold)
                        if(s.overdueCodAmount>0)Text("Overdue remittance: ${peso(s.overdueCodAmount)}",fontSize = 14.sp,color=MaterialTheme.colorScheme.error)
                        if(s.legacyUnreconciledCod>0)Text("Unreconciled previous COD: ${peso(s.legacyUnreconciledCod)}",fontSize = 14.sp,color=AyooOrange)
                        Text("A COD job can be accepted only when its total is within this available balance.",fontSize = 13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = AyooTheme.colors.warningSurface), shape = RoundedCornerShape(8.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("COD cash on hand", fontWeight = FontWeight.Bold)
                        Text(peso(s.cashOnHand), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = AyooOrange)
                        Text("Collected ${peso(s.codCollected)} • Confirmed remitted ${peso(s.codRemitted)}", fontSize = 14.sp)
                        if (s.codPending > 0) Text("Pending admin confirmation: ${peso(s.codPending)}", fontSize = 14.sp, color = AyooOrange)
                        if (s.requestableRemittance > 0) {
                            HorizontalDivider()
                            Text("Submit COD remittance", fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = remittanceAmount,
                                onValueChange = { remittanceAmount = it.filter { ch -> ch.isDigit() || ch == '.' }; error = null; success = null },
                                label = { Text("Amount (max ${peso(s.requestableRemittance)})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ayooOutlinedTextFieldColors()
                            )
                            OutlinedTextField(
                                value = remittanceNote,
                                onValueChange = { remittanceNote = it.take(200) },
                                label = { Text("Reference / note (optional)") },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ayooOutlinedTextFieldColors()
                            )
                            Button(
                                onClick = {
                                    val amount = remittanceAmount.toDoubleOrNull()
                                    if (amount == null || amount <= 0) {
                                        error = "Enter a valid remittance amount."
                                    } else {
                                        submitting = true
                                        scope.launch {
                                            try {
                                                RiderApiClient.submitRemittance(session.token!!, amount, remittanceNote.trim())
                                                remittanceAmount = ""
                                                remittanceNote = ""
                                                success = "Remittance submitted. Wait for admin confirmation."
                                                load()
                                            } catch (e: Exception) { error = e.message } finally { submitting = false }
                                        }
                                    }
                                },
                                enabled = !submitting,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = AyooWarningFilled)
                            ) { Text(if (submitting) "Submitting..." else "Submit remittance") }
                        }
                    }
                }
            }
            item {
                Text("Performance", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("Acceptance", String.format(Locale.US, "%.1f%%", s.acceptanceRate), Modifier.weight(1f))
                    StatCard("Accepted", s.acceptedJobs.toString(), Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("Skipped", s.declinedJobs.toString(), Modifier.weight(1f))
                    StatCard("Released", s.cancelledJobs.toString(), Modifier.weight(1f))
                }
            }
            item { Text("Completed delivery history", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            if (f.deliveries.isEmpty()) item { EmptyCard("No completed deliveries yet.") }
            items(f.deliveries, key = { it.orderNo }) { d ->
                Card(shape = RoundedCornerShape(10.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(d.orderNo, fontWeight = FontWeight.Bold)
                            Text(d.storeName, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(d.paymentMethod.uppercase(Locale.getDefault()) + if (d.codCollected > 0) " • COD ${peso(d.codCollected)}" else "", fontSize = 14.sp)
                        }
                        Text("+${peso(d.deliveryFee)}", fontWeight = FontWeight.Bold, color = AyooGreen)
                    }
                }
            }
            if (f.payouts.isNotEmpty()) {
                item { Text("Earnings payout history", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                items(f.payouts, key = { "payout-${it.id}" }) { r ->
                    Card(shape = RoundedCornerShape(10.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text("${r.payoutMethod} • ${r.payoutAccount}", fontWeight = FontWeight.Bold)
                                Text(r.requestedAt, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                r.adminNote?.let { Text(it, fontSize = 14.sp) }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(peso(r.amount), fontWeight = FontWeight.Bold)
                                Text(r.status.uppercase(Locale.getDefault()), fontSize = 13.sp, color = if (r.status == "paid") AyooGreen else if (r.status == "rejected") MaterialTheme.colorScheme.error else AyooOrange)
                            }
                        }
                    }
                }
            }
            if (f.remittances.isNotEmpty()) {
                item { Text("COD remittance history", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                items(f.remittances, key = { "remit-${it.id}" }) { r ->
                    Card(shape = RoundedCornerShape(10.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text("Remittance #${r.id}", fontWeight = FontWeight.Bold)
                                Text(r.submittedAt, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                r.adminNote?.let { Text(it, fontSize = 14.sp) }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(peso(r.amount), fontWeight = FontWeight.Bold)
                                Text(r.status.uppercase(Locale.getDefault()), fontSize = 13.sp, color = if (r.status == "confirmed") AyooGreen else if (r.status == "rejected") MaterialTheme.colorScheme.error else AyooOrange)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun RiderAccountScreen(
    session: RiderSessionManager,
    page: RiderAccountPage,
    onPageChanged: (RiderAccountPage) -> Unit,
    onOpenNotifications: () -> Unit,
    themeMode: AyooThemeMode,
    onThemeModeChanged: (AyooThemeMode) -> Unit,
    autoAcceptEnabled: Boolean,
    onAutoAcceptChanged: (Boolean) -> Unit,
    bookingTypes: RiderBookingTypes?,
    bookingPreferencesSaving: Boolean,
    onBookingTypeChanged: (RiderBookingType, Boolean) -> Unit,
    expressEnabled: Boolean?,
    onExpressStatusChanged: (Boolean?) -> Unit,
    market: MarketplaceBoard,
    defaultNavigation: String,
    onDefaultNavigationChanged: (String) -> Unit,
    onLoggedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(session.rider()?.name ?: "") }
    var email by remember { mutableStateOf(session.rider()?.email ?: "") }
    var phone by remember { mutableStateOf(session.rider()?.phone ?: "") }
    var vehicleType by remember { mutableStateOf(session.rider()?.vehicleType ?: "Motorcycle") }
    var vehiclePlate by remember { mutableStateOf(session.rider()?.vehiclePlate ?: "") }
    var profilePhoto by remember { mutableStateOf<String?>(null) }
    var riderRating by remember { mutableStateOf(5.0) }
    var ratingCount by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        try {
            val profile = RiderApiClient.loadProfile(session.token!!)
            name = profile.name
            email = profile.email ?: ""
            phone = profile.phone ?: ""
            vehicleType = profile.vehicleType ?: "Motorcycle"
            vehiclePlate = profile.vehiclePlate ?: ""
            profilePhoto = profile.profilePhoto
            riderRating = profile.rating
            ratingCount = profile.ratingCount
            session.updateProfile(profile)
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    if (page == RiderAccountPage.SETTINGS) {
        RiderSettingsScreen(themeMode, onThemeModeChanged, autoAcceptEnabled, onAutoAcceptChanged,
            bookingTypes, bookingPreferencesSaving, onBookingTypeChanged, session.token,
            expressEnabled, onExpressStatusChanged, market, onManageVehicles = { onPageChanged(RiderAccountPage.VEHICLES) },
            defaultNavigation, onDefaultNavigationChanged)
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        when (page) {
            RiderAccountPage.OVERVIEW -> {
                item {
                    RiderSectionCard {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AyooProfilePhoto(profilePhoto, 56.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(name.ifBlank { "AYOO Rider" }, style = MaterialTheme.typography.titleLarge)
                                if (!loading) Text("★ ${String.format(Locale.US, "%.1f", riderRating)} · $ratingCount ratings",
                                    color = AyooTheme.colors.navigationActive, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if (loading) item { CenterLoading() }
                error?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
                item {
                    RiderAccountGroup("My account") {
                        RiderAccountRow("Personal information", Icons.Filled.Person) { onPageChanged(RiderAccountPage.PROFILE) }
                        HorizontalDivider(color = AyooTheme.colors.divider)
                        RiderAccountRow("Vehicles & Express", Icons.Filled.Build) { onPageChanged(RiderAccountPage.VEHICLES) }
                        HorizontalDivider(color = AyooTheme.colors.divider)
                        RiderAccountRow("Shopping device approval", Icons.Filled.Lock) { onPageChanged(RiderAccountPage.DEVICE) }
                    }
                }
                item {
                    RiderAccountGroup("Preferences") {
                        RiderAccountRow("Settings", Icons.Filled.SettingsIcon, "Appearance, bookings and navigation") { onPageChanged(RiderAccountPage.SETTINGS) }
                        HorizontalDivider(color = AyooTheme.colors.divider)
                        RiderAccountRow("Notifications", Icons.Filled.Notifications, onClick = onOpenNotifications)
                    }
                }
                item {
                    TextButton(onClick = {
                        scope.launch {
                            try { session.token?.let { RiderApiClient.logout(it) } } catch (_: Exception) { } finally {
                                RiderPush.unregister(context);session.clear()
                                onLoggedOut()
                            }
                        }
                    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Log out", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            RiderAccountPage.PROFILE -> {
                if (loading) item { CenterLoading() }
                error?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
                item {
                    RiderSectionCard {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            AyooProfilePhoto(profilePhoto, 64.dp)
                            RiderAccountDetail("Full name", name.ifBlank { "—" })
                            HorizontalDivider(color = AyooTheme.colors.divider)
                            RiderAccountDetail("Email", email.ifBlank { "—" })
                            HorizontalDivider(color = AyooTheme.colors.divider)
                            RiderAccountDetail("Cellphone", phone.ifBlank { "—" })
                        }
                    }
                }
            }
            RiderAccountPage.VEHICLES -> {
                item {
                    RiderSectionCard {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            RiderAccountDetail("Vehicle", vehicleType.ifBlank { "—" })
                            HorizontalDivider(color = AyooTheme.colors.divider)
                            RiderAccountDetail("Plate number", vehiclePlate.ifBlank { "—" })
                        }
                    }
                }
                session.token?.let { token -> item { RiderExpressSettings(token, onExpressStatusChanged) } }
            }
            RiderAccountPage.DEVICE -> item {
                RiderSectionCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Share this code with AYOO Admin for device approval.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = {
                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("AYOO shopping device approval", securePabiliDevice(context)))
                            Toast.makeText(context, "Device code copied", Toast.LENGTH_SHORT).show()
                        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = MaterialTheme.shapes.medium) { Text("Copy device code") }
                    }
                }
            }
            RiderAccountPage.SETTINGS -> Unit
        }
    }
}

@Composable
private fun RiderSettingsScreen(
    themeMode: AyooThemeMode,
    onThemeModeChanged: (AyooThemeMode) -> Unit,
    autoAcceptEnabled: Boolean,
    onAutoAcceptChanged: (Boolean) -> Unit,
    bookingTypes: RiderBookingTypes?,
    bookingPreferencesSaving: Boolean,
    onBookingTypeChanged: (RiderBookingType, Boolean) -> Unit,
    token: String?,
    expressEnabled: Boolean?,
    onExpressStatusChanged: (Boolean?) -> Unit,
    market: MarketplaceBoard,
    onManageVehicles: () -> Unit,
    defaultNavigation: String,
    onDefaultNavigationChanged: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            RiderAccountGroup("Appearance") {
                Column(Modifier.selectableGroup()) {
                    listOf(
                        AyooThemeMode.LIGHT to "Light",
                        AyooThemeMode.DARK to "Dark",
                        AyooThemeMode.SYSTEM to "System Default"
                    ).forEach { option ->
                        RiderPreferenceChoice(option.second, themeMode == option.first) { onThemeModeChanged(option.first) }
                    }
                }
            }
        }
        item {
            RiderAccountGroup("Bookings") {
                RiderBookingSwitchRow("Auto Accept", "Automatically accept eligible bookings", autoAcceptEnabled,
                    enabled = !bookingPreferencesSaving && bookingTypes != null, onChanged = onAutoAcceptChanged)
                HorizontalDivider(color = AyooTheme.colors.divider)
                val options = listOf(
                    Triple(RiderBookingType.FOOD, "Food", "Prepared food pickup"),
                    Triple(RiderBookingType.MART, "Mart & Stores", "Prepared grocery and retail pickup"),
                    Triple(RiderBookingType.PHARMACY, "Pharmacy", "Prepared medicine pickup"),
                    Triple(RiderBookingType.PABILI, "Pabili", "Shop & deliver, including food and groceries")
                )
                options.forEach { (type, title, subtitle) ->
                    RiderBookingSwitchRow(title, subtitle, bookingTypes?.enabled?.contains(type) == true,
                        enabled = bookingTypes?.supported == true && !bookingPreferencesSaving) { onBookingTypeChanged(type, it) }
                    HorizontalDivider(color = AyooTheme.colors.divider)
                }
                MarketplacePreference(market)
                HorizontalDivider(color = AyooTheme.colors.divider)
                if (token != null) RiderExpressBookingPreference(token, bookingTypes?.supported == true, onExpressStatusChanged, onManageVehicles)
                if (bookingTypes == null) Text("Loading booking preferences…", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else if (!bookingTypes.supported) Text("Booking preferences are temporarily unavailable.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else if (bookingTypes.allDisabled && expressEnabled == false && !market.enabled) Text("Bookings paused", Modifier.padding(16.dp), color = AyooTheme.colors.warning, fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            RiderAccountGroup("Default map") {
                Column(Modifier.selectableGroup()) {
                    listOf("ask" to "Ask me each time", "google" to "Google Maps", "waze" to "Waze").forEach { option ->
                        RiderPreferenceChoice(option.second, defaultNavigation == option.first) { onDefaultNavigationChanged(option.first) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RiderPreferenceChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).selectable(selected, role = Role.RadioButton, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RadioButton(selected, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = AyooTheme.colors.switchChecked))
        Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun DeliveryCard(
    order: RiderOrder,
    showItems: Boolean,
    onNavigatePickup: () -> Unit,
    onNavigateDelivery: () -> Unit,
    actions: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(order.orderNo, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(order.statusLabel, color = AyooPink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Earn ${peso(order.riderEarning)}", fontWeight = FontWeight.Bold, color = AyooGreen, fontSize = 17.sp)
                }
            }
            OutlinedCard(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
                RiderRouteAddress(
                    label = "Pickup",
                    name = order.store.name,
                    address = order.store.address,
                    onNavigate = onNavigatePickup,
                    distance = order.riderToStoreKm?.let(::formatCompactKm)
                )
                HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
                RiderRouteAddress(
                    label = "Drop-off",
                    name = order.customer.name,
                    address = order.deliveryAddress,
                    onNavigate = onNavigateDelivery,
                    distance = order.storeToCustomerKm?.let(::formatCompactKm)
                )
            }
            order.totalRouteKm?.let {
                Text("Total route · ${formatCompactKm(it)}", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                "${order.paymentMethod.uppercase(Locale.getDefault())} • ${order.mergedOrderCount} order${if (order.mergedOrderCount > 1) "s" else ""} • Total ${peso(order.total)}",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            if (order.paymentMethod == "cod") {
                Surface(color = AyooTheme.colors.warningSurface, contentColor = AyooTheme.colors.warning, shape = RoundedCornerShape(10.dp)) {
                    Text("Collect ${peso(order.codCollectAmount)} from customer", modifier = Modifier.padding(11.dp), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
            riderDeliveryNote(order.notes)?.let { Text("Note: $it", fontSize = 15.sp) }
            if (showItems && order.items.isNotEmpty()) {
                HorizontalDivider()
                Text("Items", fontWeight = FontWeight.Bold)
                order.items.forEach { item ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier=Modifier.weight(1f)){Text("${item.quantityDecimal ?: item.quantity.toDouble()}× ${item.name}",fontSize=15.sp);item.configurationSummary?.let{Text(it,fontSize = 13.sp,color=Color.Gray)}}
                        Text(peso(item.lineTotal), fontSize = 15.sp)
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            actions()
        }
    }
}

@Composable
private fun ReadyPickupCompactCard(order: RiderOrder, accepting: Boolean, onDetails: () -> Unit, onAccept: () -> Unit) {
    val navigateAddress = rememberRiderAddressNavigation()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Your earnings", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    Text(peso(order.riderEarning), color = MaterialTheme.colorScheme.onSurface, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
                val cod = order.paymentMethod.equals("cod", true)
                Surface(color = if (cod) AyooTheme.colors.warningSurface else AyooTheme.colors.successSurface, shape = RoundedCornerShape(8.dp)) {
                    Text(if (cod) "COD " + peso(order.codCollectAmount) else "Paid", modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), color = if (cod) AyooTheme.colors.warning else AyooGreen, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Pickup", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val logo = order.store.logoUrl
                if (logo != null) RiderRemoteImage(logo, Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)))
                Column(Modifier.weight(1f)) {
                    ReadyPickupRouteLine(AyooGreen, order.store.name, order.store.address.ifBlank { "Store address not set" }, formatCompactKm(order.riderToStoreKm)) {
                        navigateAddress("Pickup: ${order.store.name}", order.store.address, order.store.latitude, order.store.longitude)
                    }
                }
            }
            Text("Drop-off", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            ReadyPickupRouteLine(AyooPurple, order.customer.name.ifBlank { "Customer" }, order.deliveryAddress, formatCompactKm(order.storeToCustomerKm)) {
                navigateAddress("Deliver to customer", order.deliveryAddress, order.deliveryLatitude, order.deliveryLongitude)
            }
            order.acceptBlockReason?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
            if (order.mergedOrderCount > 1) Text("${order.mergedOrderCount} orders · one delivery", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDetails, enabled = !accepting, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shape = RoundedCornerShape(10.dp)) { Text("Details", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                Button(onClick = onAccept, enabled = !accepting && order.canAccept, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shape = RoundedCornerShape(10.dp)) { Text(if (accepting) "Wait…" else "Accept", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun ReadyPickupRouteLine(color: Color, title: String, address: String, distance: String, onNavigate: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 5.dp).size(10.dp).clip(CircleShape).background(color))
        Column(Modifier.padding(start = 8.dp).weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(address + if(onNavigate!=null) "  ↗" else "", color = if(onNavigate!=null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if(onNavigate!=null) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = if(onNavigate!=null) Modifier.clickable(onClick=onNavigate) else Modifier,
                    fontSize = 16.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        Text(distance, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun ReadyPickupDetailsDialog(order: RiderOrder, loading: Boolean, onDismiss: () -> Unit, onViewMap: () -> Unit, onAccept: () -> Unit) {
    val navigateAddress = rememberRiderAddressNavigation()
    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        shape = RoundedCornerShape(12.dp),
        title = {
            Column {
                Text("AYOO • READY FOR PICKUP", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(order.orderNo, color = MaterialTheme.colorScheme.onSurface, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ReadyPickupRouteLine(AyooPinkDeep, order.store.name, order.store.address.ifBlank { "Store address not set" }, "${formatCompactKm(order.riderToStoreKm)} from you",
                    onNavigate = { navigateAddress("Pickup: ${order.store.name}", order.store.address, order.store.latitude, order.store.longitude) })
                ReadyPickupRouteLine(AyooPurple, order.customer.name.ifBlank { "Customer" }, order.deliveryAddress, "${formatCompactKm(order.storeToCustomerKm)} from pickup",
                    onNavigate = { navigateAddress("Deliver to customer", order.deliveryAddress, order.deliveryLatitude, order.deliveryLongitude) })
                Surface(color = if (order.paymentMethod == "cod") AyooTheme.colors.warningSurface else AyooTheme.colors.successSurface, shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column { Text(if (order.paymentMethod == "cod") "CASH ON DELIVERY" else "PAID ORDER", fontSize = 13.sp, fontWeight = FontWeight.Bold); Text(if (order.paymentMethod == "cod") "Collect from customer" else "No cash collection", color = AyooMuted, fontSize = 13.sp) }
                        Text(if (order.paymentMethod == "cod") peso(order.codCollectAmount) else "PAID", color = if (order.paymentMethod == "cod") AyooTheme.colors.warning else AyooGreen, fontWeight = FontWeight.Bold)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("You will earn", fontWeight = FontWeight.Bold); Text(peso(order.riderEarning), color = AyooPinkDeep, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                if (order.mergedOrderCount > 1) Text("${order.mergedOrderCount} customer orders merged into this one delivery.", color = AyooPurple, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                if (order.items.isNotEmpty()) {
                    HorizontalDivider(color = AyooOutline)
                    Text("Customer order", fontWeight = FontWeight.Bold)
                    order.items.forEach { item -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Column(Modifier.weight(1f)){Text("${item.quantityDecimal ?: item.quantity.toDouble()}× ${item.name}",fontSize = 14.sp);item.configurationSummary?.let{Text(it,fontSize = 13.sp,color=Color.Gray)}}; Text(peso(item.lineTotal), fontSize = 14.sp, fontWeight = FontWeight.Bold) } }
                }
                riderDeliveryNote(order.notes)?.let { Text("Customer note: $it", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp) }
            }
        },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onViewMap, enabled = !loading, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp)) { Text("View map", color = AyooPurple, fontWeight = FontWeight.Bold) }
                Button(onClick = onAccept, enabled = !loading && order.canAccept, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = AyooPinkDeep)) { Text(if (loading) "Accepting…" else "Accept delivery • Earn ${peso(order.riderEarning)}", fontWeight = FontWeight.Bold) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !loading) { Text("Close") } }
    )
}

private fun formatCompactKm(value: Double?): String = value?.let { String.format(Locale.US, "%.1f km", it) } ?: "— km"

@Composable
private fun PharmacyJobCard(job: RiderPharmacyJob, actions: @Composable () -> Unit) {
    val context = LocalContext.current
    val navigateAddress = rememberRiderAddressNavigation()
    Card(modifier = Modifier.fillMaxWidth().clickable(enabled = !job.canAccept) { Toast.makeText(context, job.acceptBlockReason ?: "This job is currently unavailable.", Toast.LENGTH_LONG).show() }, shape = RoundedCornerShape(10.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("💊 ${job.requestNo}", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(job.statusLabel, color = AyooPink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Text(peso(job.deliveryFee), color = AyooGreen, fontWeight = FontWeight.Bold)
            }
            Text(job.pharmacyName, fontWeight = FontWeight.Bold)
            if(job.status in setOf("rider_assigned","arrived_at_pharmacy","picked_up","on_the_way")) com.jcdevstudio.ayooriderapp.calling.InternetCallButton("pharmacy",job.id.toString(),"Call Customer")
            Text(job.pharmacyAddress.ifBlank { "Tap to navigate to pharmacy" }, fontSize = 14.sp,
                color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { navigateAddress("Pharmacy pickup", job.pharmacyAddress.ifBlank { job.pharmacyName }, job.pharmacyLatitude, job.pharmacyLongitude) })
            HorizontalDivider()
            Text("Medicines", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(job.requestedItems, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            job.availabilityNotes?.let { Text("Pharmacy note: $it", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            job.customerNotes?.let { Text("Customer note: $it", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text("Customer: ${job.customerName}", fontSize = 14.sp)
            Text("Deliver to: ${job.deliveryAddress}  ↗", fontSize = 14.sp,
                color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { navigateAddress("Deliver to customer", job.deliveryAddress, job.deliveryLatitude, job.deliveryLongitude) })
            Text("Payment: ${job.paymentMethod.uppercase()} • Total ${peso(job.total)}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            job.acceptBlockReason?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
            actions()
        }
    }
}

@Composable
private fun PabiliJobCard(job: RiderPabiliJob, actions: @Composable () -> Unit) {
    val context = LocalContext.current
    val navigateAddress = rememberRiderAddressNavigation()
    Card(
        modifier = Modifier.fillMaxWidth().clickable(enabled = !job.canAccept) { Toast.makeText(context, job.acceptBlockReason ?: "This job is currently unavailable.", Toast.LENGTH_LONG).show() },
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("PABILI • ${job.requestNo}", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = AyooPink)
                    Text(job.statusLabel, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Text(peso(job.deliveryFee), fontWeight = FontWeight.Bold, color = AyooGreen, fontSize = 18.sp)
            }
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(painterResource(R.drawable.ic_ayoo_store), contentDescription = null, modifier = Modifier.size(20.dp))
                Text("Buy from", fontWeight = FontWeight.Bold)
            }
            Text(job.buyFrom + "  ↗", fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.clickable { navigateAddress("Pabili pickup", job.buyFrom, job.pickupLatitude, job.pickupLongitude) })
            if(job.status in setOf("rider_assigned","arrived_at_shop","purchased","on_the_way")) com.jcdevstudio.ayooriderapp.calling.InternetCallButton("pabili",job.id.toString(),"Call Customer")
            Text("Shopping list", fontWeight = FontWeight.Bold)
            Text(job.itemList, fontSize = 14.sp)
            if (job.referenceImageUrl != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(painterResource(R.drawable.ic_ayoo_image), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text("Customer attached a reference photo", color = AyooPink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(painterResource(R.drawable.ic_ayoo_location), contentDescription = null, modifier = Modifier.size(20.dp))
                Text("Deliver to", fontWeight = FontWeight.Bold)
            }
            Text(job.customerName, fontWeight = FontWeight.SemiBold)
            Text(job.deliveryAddress + "  ↗", fontSize = 14.sp, color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { navigateAddress("Deliver to customer", job.deliveryAddress, job.deliveryLatitude, job.deliveryLongitude) })
            job.notes?.let { Text("Note: $it", fontSize = 14.sp) }
            Surface(color = AyooTheme.colors.warningSurface, shape = RoundedCornerShape(10.dp)) {
                Column(Modifier.fillMaxWidth().padding(10.dp)) {
                    Text("Estimated item budget: ${peso(job.estimatedBudget)}", fontWeight = FontWeight.Bold)
                    if (job.actualPurchaseAmount != null) Text("Actual purchase: ${peso(job.actualPurchaseAmount)}", fontWeight = FontWeight.Bold, color = AyooOrange)
                    Text("Current total: ${peso(job.total)} • ${job.paymentMethod.uppercase(Locale.getDefault())}", fontSize = 14.sp)
                    if (job.paymentMethod == "cod" && job.status == "on_the_way") Text("Collect ${peso(job.total)} from customer", fontWeight = FontWeight.Bold, color = AyooOrange)
                    if (job.receiptImageUrl != null) Text("✓ Receipt uploaded", color = AyooGreen, fontSize = 14.sp)
                }
            }
            job.acceptBlockReason?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
            actions()
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(10.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(title, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Text(message, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = onRetry) { Text("Retry", fontSize = 15.sp) }
        }
    }
}

@Composable
private fun EmptyCard(message: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(10.dp)) {
        Text(message, modifier = Modifier.fillMaxWidth().padding(18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
    }
}

@Composable
private fun CenterLoading() {
    Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = AyooPink)
    }
}

@Composable
private fun RiderOrderChatScreen(token: String, order: RiderOrder, onBack: () -> Unit) {
    RiderCallOrderChat(token, order.id, order.customer.name, order.orderNo, onBack)
}

@Composable
internal fun RiderCallOrderChat(token: String, orderId: Long, otherName: String, orderNo: String = orderId.toString(), onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val messages = remember(orderId) { mutableStateListOf<RiderOrderMessage>() }
    val listState = rememberLazyListState()
    var text by remember(orderId) { mutableStateOf("") }
    var loading by remember(orderId) { mutableStateOf(true) }
    var sending by remember(orderId) { mutableStateOf(false) }
    var error by remember(orderId) { mutableStateOf<String?>(null) }
    BackHandler(onBack = onBack)

    fun replaceMessages(fresh: List<RiderOrderMessage>) {
        messages.clear(); messages.addAll(fresh)
    }
    fun sendImage(rawBytes: ByteArray) {
        if (sending) return
        sending = true
        scope.launch {
            runCatching {
                val webp = withContext(Dispatchers.Default) { ImageUploadOptimizer.toWebp(rawBytes, maxSide = 1600, quality = 78) }
                RiderApiClient.sendOrderImageMessage(token, orderId, webp, text.trim())
            }.onSuccess { fresh -> replaceMessages(fresh); text = ""; error = null }
                .onFailure { error = it.message ?: "Unable to send image." }
            sending = false
        }
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Unable to read image.") } }
                .onSuccess(::sendImage).onFailure { error = it.message ?: "Unable to open image." }
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap: Bitmap? ->
        if (bitmap != null) runCatching { ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray() }
            .onSuccess(::sendImage).onFailure { error = it.message ?: "Unable to prepare camera image." }
    }
    LaunchedEffect(orderId) {
        while (true) {
            runCatching { RiderApiClient.loadOrderMessages(token, orderId) }
                .onSuccess { fresh -> replaceMessages(fresh); error = null }
                .onFailure { error = it.message ?: "Unable to load messages." }
            loading = false
            delay(3_000)
        }
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onBack) { Text("‹", fontSize = 32.sp, color = AyooPurple) }
                    Surface(shape = androidx.compose.foundation.shape.CircleShape, color = AyooPinkSoft, modifier = Modifier.size(42.dp)) {
                        Box(contentAlignment = Alignment.Center) { Text(otherName.take(1).uppercase(), color = AyooPink, fontWeight = FontWeight.Bold) }
                    }
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(otherName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Order $orderNo • Active now", color = AyooGreen, fontSize = 13.sp)
                    }
                }
            }
            if (loading) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = AyooPink) }
            else LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 14.dp)
            ) {
                if (messages.isEmpty()) item { Text("Order updates and messages will appear here.", color = AyooMuted, fontSize = 14.sp) }
                items(messages, key = { it.id }) { message ->
                    val system = message.senderRole == "system"
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (system) Arrangement.Center else if (message.isMine) Arrangement.End else Arrangement.Start) {
                        Surface(
                            shape = RoundedCornerShape(if (message.isMine) 18.dp else 16.dp),
                            color = when { system -> MaterialTheme.colorScheme.surfaceVariant; message.isMine -> MaterialTheme.colorScheme.primary; else -> MaterialTheme.colorScheme.surface },
                            shadowElevation = if (message.isMine || system) 0.dp else 1.dp
                        ) {
                            Column(Modifier.fillMaxWidth(if (system) .86f else .78f).padding(horizontal = 12.dp, vertical = 9.dp)) {
                                if (!system && !message.isMine) Text(message.senderName, color = AyooPurple, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                message.imageUrl?.let { RiderRemoteImage(it, Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp))) }
                                if (message.message.isNotBlank()) Text(message.message, color = if (message.isMine) MaterialTheme.colorScheme.onPrimary else AyooDark, fontSize = 14.sp, textAlign = if (system) TextAlign.Center else TextAlign.Start)
                                Text(message.createdAt, color = if (message.isMine) MaterialTheme.colorScheme.onPrimary.copy(alpha=.72f) else AyooMuted, fontSize = 12.sp, modifier = Modifier.align(Alignment.End))
                            }
                        }
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)) }
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp) {
                Row(Modifier.fillMaxWidth().padding(7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = { cameraLauncher.launch(null) }, enabled = !sending) { Icon(painterResource(R.drawable.ic_ayoo_camera), contentDescription = "Take photo", tint = AyooTheme.colors.iconSecondary) }
                    TextButton(onClick = { galleryLauncher.launch("image/*") }, enabled = !sending) { Icon(painterResource(R.drawable.ic_ayoo_image), contentDescription = "Choose image", tint = AyooTheme.colors.iconSecondary) }
                    OutlinedTextField(value=text,onValueChange={text=it.take(1000)},placeholder={Text("Message...")},modifier=Modifier.weight(1f),maxLines=3,shape=RoundedCornerShape(12.dp),colors=ayooOutlinedTextFieldColors())
                    Button(
                        onClick = {
                            val outgoing=text.trim(); if(outgoing.isNotEmpty()&&!sending){sending=true;scope.launch{runCatching{RiderApiClient.sendOrderMessage(token,orderId,outgoing)}.onSuccess{fresh->replaceMessages(fresh);text="";error=null}.onFailure{error=it.message?:"Unable to send message."};sending=false}}
                        },
                        enabled=text.isNotBlank()&&!sending,
                        colors=ButtonDefaults.buttonColors(containerColor=AyooPurple),
                        shape=RoundedCornerShape(12.dp)
                    ){Text("Send")}
                }
            }
        }
    }
}

/**
 * Shared Rider navigation opener. Reads current phone Settings on each tap and
 * launches a standalone Google Maps or Waze app without a billable AYOO Routes API.
 */
@Composable
internal fun rememberRiderAddressNavigation(): (String, String, Double?, Double?) -> Unit {
    val context = LocalContext.current
    var chooser by remember { mutableStateOf<NavigationTarget?>(null) }
    chooser?.let { target ->
        NavigationChooserDialog(target = target, onDismiss = { chooser = null })
    }
    return { title, address, latitude, longitude ->
        val hasPin = latitude != null && longitude != null &&
            latitude.isFinite() && longitude.isFinite() &&
            latitude in 4.0..22.0 && longitude in 116.0..127.0
        val lat = latitude.takeIf { hasPin }
        val lng = longitude.takeIf { hasPin }
        if (!hasPin && address.isBlank()) {
            Toast.makeText(context, "Location is missing. Ask the customer or store to confirm their pin.", Toast.LENGTH_SHORT).show()
        } else {
            val prefs = context.getSharedPreferences("ayoo_rider_preferences", Context.MODE_PRIVATE)
            val mode = prefs.getString("default_navigation_mode_v3", null)
                ?: prefs.getString("default_navigation_mode_v2", "ask") ?: "ask"
            when (mode) {
                "google" -> if (!openGoogleMapsNavigation(context, lat, lng, address))
                    Toast.makeText(context, "Google Maps could not open.", Toast.LENGTH_SHORT).show()
                "waze" -> if (!openWazeNavigation(context, lat, lng, address))
                    Toast.makeText(context, "Waze could not open.", Toast.LENGTH_SHORT).show()
                else -> chooser = NavigationTarget(title, title, address, lat, lng)
            }
        }
    }
}

private data class NavigationTarget(
    val title: String,
    val name: String,
    val address: String,
    val latitude: Double?,
    val longitude: Double?
)

private fun RiderOrder.pickupNavigationTarget() = NavigationTarget("Navigate to pickup", store.name, store.address, store.latitude, store.longitude)
private fun RiderOrder.customerNavigationTarget() = NavigationTarget("Navigate to customer", customer.name, deliveryAddress, deliveryLatitude, deliveryLongitude)

@Composable
private fun NavigationChooserDialog(target: NavigationTarget, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(target.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(target.name, fontWeight = FontWeight.Bold)
                Text(target.address, color = AyooMuted, fontSize = 14.sp)
                Text("Choose navigation app:", fontWeight = FontWeight.SemiBold)
                Button(onClick={if(!openGoogleMapsNavigation(context,target.latitude,target.longitude,target.address))Toast.makeText(context,"Google Maps is not installed.",Toast.LENGTH_SHORT).show() else onDismiss()},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=AyooPink)){Text("Google Maps")}
                OutlinedButton(onClick={if(!openWazeNavigation(context,target.latitude,target.longitude,target.address))Toast.makeText(context,"Waze is not installed.",Toast.LENGTH_SHORT).show() else onDismiss()},modifier=Modifier.fillMaxWidth()){Text("Waze")}
            }
        }, confirmButton = {}, dismissButton = { TextButton(onClick=onDismiss){Text("Cancel")} }
    )
}

@Composable
private fun RiderCancelReasonDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val reasons = listOf("Motorcycle/vehicle problem", "Emergency", "Heavy traffic / road blocked", "Store delay is too long", "Unsafe or inaccessible route", "Wrong pickup information", "Other")
    var selected by remember { mutableStateOf(reasons.first()) }
    var other by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Release booking?") },
        text = { Column(verticalArrangement=Arrangement.spacedBy(5.dp)) { Text("The booking will search for another rider. Reserved COD allocation is released. After store purchase or payment starts, contact AYOO for review.",color=AyooMuted,fontSize = 14.sp); reasons.forEach { reason -> Surface(modifier=Modifier.fillMaxWidth().clickable{selected=reason},shape=RoundedCornerShape(8.dp),color=if(selected==reason)AyooPinkSoft else Color.Transparent){Text((if(selected==reason)"✓ " else "")+reason,modifier=Modifier.padding(10.dp),fontWeight=if(selected==reason)FontWeight.Bold else FontWeight.Normal)} }; if(selected=="Other")OutlinedTextField(other,{other=it.take(180)},label={Text("Reason")},modifier=Modifier.fillMaxWidth(),colors=ayooOutlinedTextFieldColors()) } },
        confirmButton={Button(onClick={val r=if(selected=="Other")other.trim() else selected;if(r.isNotBlank())onConfirm(r)},colors=ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error)){Text("Release booking")}},
        dismissButton={TextButton(onClick=onDismiss){Text("Keep delivery")}}
    )
}

private fun openGoogleMapsNavigation(
    context: android.content.Context,
    latitude: Double?,
    longitude: Double?,
    address: String
): Boolean {
    val destination = if (latitude != null && longitude != null) "$latitude,$longitude" else Uri.encode(address)
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$destination&mode=l")).apply {
        setPackage("com.google.android.apps.maps")
    }
    val native=runCatching { context.startActivity(intent); true }.getOrDefault(false)
    if(native)return true
    val web=if(latitude!=null&&longitude!=null)Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude&travelmode=two-wheeler&dir_action=navigate") else Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(address)}&travelmode=two-wheeler&dir_action=navigate")
    return runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,web));true}.getOrDefault(false)
}

private fun openWazeNavigation(
    context: android.content.Context,
    latitude: Double?,
    longitude: Double?,
    address: String
): Boolean {
    val uri = if (latitude != null && longitude != null) {
        Uri.parse("https://waze.com/ul?ll=$latitude,$longitude&navigate=yes")
    } else {
        Uri.parse("https://waze.com/ul?q=${Uri.encode(address)}&navigate=yes")
    }
    val intent = Intent(Intent.ACTION_VIEW, uri).apply { setPackage("com.waze") }
    val native=runCatching { context.startActivity(intent); true }.getOrDefault(false)
    return native||runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,uri));true}.getOrDefault(false)
}

private fun peso(value: Double): String = "₱" + String.format(Locale.US, "%,.2f", value)

private fun openMap(context: android.content.Context, address: String) {
    if (address.isBlank()) return
    val encoded = URLEncoder.encode(address, StandardCharsets.UTF_8.name())
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$encoded"))
    context.startActivity(intent)
}

private fun openMapPoint(context: android.content.Context, latitude: Double, longitude: Double, label: String) {
    val encodedLabel = Uri.encode(label.ifBlank { "AYOO location" })
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)"))
    runCatching { context.startActivity(intent) }.onFailure { openMap(context, label) }
}

