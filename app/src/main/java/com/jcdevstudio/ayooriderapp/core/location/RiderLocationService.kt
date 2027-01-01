package com.jcdevstudio.ayooriderapp.core.location

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.jcdevstudio.ayooriderapp.MainActivity
import com.jcdevstudio.ayooriderapp.core.network.RiderApiClient
import com.jcdevstudio.ayooriderapp.core.notification.ExpressOffers
import com.jcdevstudio.ayooriderapp.data.session.RiderSessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Keeps authenticated Rider GPS uploads alive while Online/Busy. */
class RiderLocationService : Service(), LocationListener {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var locationManager: LocationManager
    private lateinit var session: RiderSessionManager
    private var lastAcceptedLocation: Location? = null
    private var lastUploadElapsedMillis: Long = 0L
    private var heartbeatJob: Job? = null
    private var expressJob: Job? = null
    @Volatile private var uploadInFlight = false

    override fun onCreate() {
        super.onCreate()
        session = RiderSessionManager(applicationContext)
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        createChannel()
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("AYOO Rider live tracking")
            .setContentText("Your route is visible in the AYOO Command Center")
            .setContentIntent(PendingIntent.getActivity(this, 2101, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP || !hasTrackableSession()) {
            stopSelf()
            return START_NOT_STICKY
        }
        startUpdates()
        startHeartbeat()
        if (expressJob?.isActive != true) {
            expressJob = serviceScope.launch { ExpressOffers.background(applicationContext, session) }
        }
        return START_STICKY
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun hasTrackableSession(): Boolean {
        val status=session.rider()?.onlineStatus
        return hasLocationPermission() && !session.token.isNullOrBlank() && status in listOf("online","busy")
    }

    private fun startUpdates() {
        runCatching { locationManager.removeUpdates(this) }
        try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 5_000L, 3f, this, Looper.getMainLooper())
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 10_000L, 10f, this, Looper.getMainLooper())
            }
        } catch (_: SecurityException) {
            markOfflineAndStop()
        }
    }

    override fun onLocationChanged(location: Location) {
        val now=android.os.SystemClock.elapsedRealtime()
        val previous=lastAcceptedLocation
        if(previous!==null && location.time<previous.time-2_000L)return
        if(lastUploadElapsedMillis>0L && now-lastUploadElapsedMillis<4_000L && (previous===null || location.accuracy>=previous.accuracy))return
        lastAcceptedLocation=location
        saveLocation(location)
        uploadLocation(location, false)
    }

    /**
     * Android may stop emitting callbacks while a rider is parked even though
     * Location is still enabled. Refresh the server timestamp from the last
     * valid system fix so the 24/7 Online state never expires just for being
     * stationary. New movement still arrives through onLocationChanged().
     */
    private fun startHeartbeat() {
        if (heartbeatJob?.isActive == true) return
        heartbeatJob = serviceScope.launch {
            while (isActive) {
                if (!hasTrackableSession()) {
                    stopSelf()
                    break
                }
                startUpdatesIfNeeded()
                bestKnownLocation()?.let { uploadLocation(it, true) }
                delay(25_000L)
            }
        }
    }

    @Suppress("MissingPermission")
    private fun bestKnownLocation(): Location? {
        // Once this service has received a live callback, the same fix is safe
        // for stationary heartbeats while Android Location remains enabled.
        lastAcceptedLocation?.let { return it }
        val known=mutableListOf<Location>()
        for(provider in listOf(LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER)) {
            runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()?.let(known::add)
        }
        val newestAllowed=System.currentTimeMillis()-1_800_000L
        return known.filter { it.time>=newestAllowed }
            .maxWithOrNull(compareBy<Location> { it.time }.thenBy { -it.accuracy })
            ?: cachedLocation(newestAllowed)
    }

    private fun saveLocation(location: Location) {
        getSharedPreferences(LOCATION_PREFS, Context.MODE_PRIVATE).edit()
            .putLong("saved_at", System.currentTimeMillis())
            .putLong("latitude", java.lang.Double.doubleToRawLongBits(location.latitude))
            .putLong("longitude", java.lang.Double.doubleToRawLongBits(location.longitude))
            .putFloat("accuracy", location.accuracy.takeIf { location.hasAccuracy() } ?: 100f)
            .apply()
    }

    private fun cachedLocation(newestAllowed: Long): Location? {
        val prefs=getSharedPreferences(LOCATION_PREFS, Context.MODE_PRIVATE)
        val savedAt=prefs.getLong("saved_at",0L)
        if(savedAt<newestAllowed)return null
        return Location("ayoo_cached").apply {
            latitude=java.lang.Double.longBitsToDouble(prefs.getLong("latitude",0L))
            longitude=java.lang.Double.longBitsToDouble(prefs.getLong("longitude",0L))
            accuracy=prefs.getFloat("accuracy",100f)
            time=savedAt
        }
    }

    private fun startUpdatesIfNeeded() {
        if(lastAcceptedLocation==null)startUpdates()
    }

    private fun uploadLocation(location: Location, force: Boolean) {
        val token = session.token ?: return
        val now=android.os.SystemClock.elapsedRealtime()
        if(!force && lastUploadElapsedMillis>0L && now-lastUploadElapsedMillis<4_000L)return
        if(uploadInFlight)return
        lastUploadElapsedMillis=now
        uploadInFlight=true
        serviceScope.launch {
            runCatching {
                RiderApiClient.updateLocation(
                    token,
                    location.latitude,
                    location.longitude,
                    location.accuracy.takeIf { location.hasAccuracy() },
                    System.currentTimeMillis() / 1000L
                )
            }
                .onSuccess { onlineStatus ->
                    if (!onlineStatus.isNullOrBlank()) {
                        session.updateOnlineStatus(onlineStatus)
                        if (onlineStatus == "offline") stopSelf()
                    }
                }
            uploadInFlight=false
        }
    }

    override fun onProviderDisabled(provider: String) {
        // Keep the foreground service alive. Android may briefly cycle a
        // provider; tracking resumes from onProviderEnabled without expiring.
    }

    override fun onProviderEnabled(provider: String) { startUpdates() }

    private fun markOfflineAndStop() {
        val token = session.token
        session.updateOnlineStatus("offline")
        if (token.isNullOrBlank()) {
            stopSelf()
        } else {
            serviceScope.launch {
                runCatching { RiderApiClient.setOnlineStatus(token, "offline") }
                stopSelf()
            }
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Rider live location", NotificationManager.IMPORTANCE_LOW)
            channel.description = "Required while an AYOO Rider is online"
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        runCatching { locationManager.removeUpdates(this) }
        heartbeatJob?.cancel()
        serviceScope.cancel()
        ExpressOffers.clear(this)
        super.onDestroy()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // The rider deliberately remains Online/Busy when another app is opened
        // or the AYOO task is removed. START_STICKY lets Android restore tracking.
        if(hasTrackableSession())startUpdates()
        super.onTaskRemoved(rootIntent)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "ayoo_rider_live_location"
        private const val NOTIFICATION_ID = 2101
        private const val LOCATION_PREFS = "ayoo_rider_location_heartbeat"
        private const val ACTION_STOP = "com.jcdevstudio.ayooriderapp.STOP_LOCATION"

        fun setRunning(context: Context, running: Boolean) {
            val intent = Intent(context, RiderLocationService::class.java)
            if (running) ContextCompat.startForegroundService(context, intent)
            else context.stopService(intent)
        }
    }
}
