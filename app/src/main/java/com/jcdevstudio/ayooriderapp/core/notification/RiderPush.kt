package com.jcdevstudio.ayooriderapp.core.notification

import android.Manifest
import android.app.*
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.*
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.jcdevstudio.ayooriderapp.BuildConfig
import com.jcdevstudio.ayooriderapp.MainActivity
import com.jcdevstudio.ayooriderapp.R
import com.jcdevstudio.ayooriderapp.data.session.RiderSessionManager
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class RiderPushRoute(val id: Long,val type: String,val target: String,val title: String,val message: String,val serviceId: Long?=null)

object RiderPush {
    private const val PREFS="ayoo_rider_push"
    val pendingRoute=mutableStateOf<RiderPushRoute?>(null)

    fun initialize(context: Context, notificationId: String?=null) {
        channels(context)
        notificationId?.toLongOrNull()?.let { open(context,it) }
        scheduleRegistration(context)
    }
    fun consumeRoute(): RiderPushRoute? = pendingRoute.value.also { pendingRoute.value=null }
    fun open(context: Context,id: Long) { context.getSharedPreferences(PREFS,0).edit().putLong("pending_id",id).apply(); resolve(context,id,true) }
    fun resumePending(context: Context) { val id=context.getSharedPreferences(PREFS,0).getLong("pending_id",0);if(id>0)resolve(context,id,true) }
    fun scheduleRegistration(context: Context) {
        val job=JobInfo.Builder(8301,ComponentName(context,RiderPushRegistrationJob::class.java)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setMinimumLatency(500).setOverrideDeadline(10_000).setPersisted(true).build()
        (context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler).schedule(job)
    }
    fun unregister(context: Context) { Thread { post(context,"unregister",JSONObject().put("installation_id",installation(context))) }.start() }
    fun register(context: Context,done:(()->Unit)?=null) {
        val session=RiderSessionManager(context);if(!session.isLoggedIn){done?.invoke();return}
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if(task.isSuccessful)Thread { post(context,"register",JSONObject().put("installation_id",installation(context)).put("fcm_token",task.result).put("permission_granted",permission(context)));done?.invoke() }.start() else done?.invoke()
        }
    }
    fun resolve(context: Context,id: Long,navigate: Boolean=false,display: Boolean=false) { Thread {
        val json=request(context,"notifications.php?action=resolve&notification_id=$id") ?: return@Thread
        val d=json.optJSONObject("data")?:return@Thread
        val route=RiderPushRoute(id,d.optString("type"),d.optString("target","notification_detail"),d.optString("title","AYOO Rider"),d.optString("message"),d.optString("service_id").toLongOrNull())
        if(navigate){context.getSharedPreferences(PREFS,0).edit().remove("pending_id").apply();pendingRoute.value=route}
        if(display)show(context,route)
    }.start() }
    fun history(context: Context): JSONObject? = request(context,"notifications.php")
    fun pruneCompleted(context: Context) {
        val ids=request(context,"notifications.php?action=active_ids")?.optJSONObject("data")?.optJSONArray("ids") ?: return
        val active=buildSet { for(i in 0 until ids.length())add(ids.optLong(i).toInt()) }
        val manager=context.getSystemService(NotificationManager::class.java)
        manager.activeNotifications.filter { it.tag=="ayoo_booking" && it.id !in active }.forEach { manager.cancel(it.tag,it.id) }
    }
    fun markRead(context: Context,id: Long) { post(context,"read",JSONObject().put("notification_id",id)) }
    private fun installation(c:Context):String { val p=c.getSharedPreferences(PREFS,0);return p.getString("installation_id",null)?:UUID.randomUUID().toString().also{p.edit().putString("installation_id",it).apply()} }
    private fun permission(c:Context)=Build.VERSION.SDK_INT<33||c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED
    private fun request(c:Context,path:String):JSONObject? = try { val token=RiderSessionManager(c).token?:return null;val h=URL(BuildConfig.API_BASE_URL+"rider/"+path).openConnection() as HttpURLConnection;h.setRequestProperty("Authorization","Bearer $token");h.connectTimeout=10000;h.readTimeout=10000;if(h.responseCode !in 200..299)null else h.inputStream.bufferedReader().use{JSONObject(it.readText())} }catch(_:Exception){null}
    private fun post(c:Context,action:String,body:JSONObject):JSONObject? = try { val token=RiderSessionManager(c).token?:return null;val h=URL(BuildConfig.API_BASE_URL+"rider/notifications.php").openConnection() as HttpURLConnection;h.requestMethod="POST";h.doOutput=true;h.setRequestProperty("Authorization","Bearer $token");h.setRequestProperty("Content-Type","application/json");h.outputStream.use{it.write(body.put("action",action).toString().toByteArray())};if(h.responseCode !in 200..299)null else h.inputStream.bufferedReader().use{JSONObject(it.readText())} }catch(_:Exception){null}
    private fun channels(c:Context) { if(Build.VERSION.SDK_INT<26)return;val n=c.getSystemService(NotificationManager::class.java);val urgent=NotificationChannel("rider_booking_urgent","Urgent booking offers",NotificationManager.IMPORTANCE_HIGH).apply{description="Time-sensitive AYOO booking offers";enableVibration(true);setSound(Uri.parse("android.resource://${c.packageName}/${R.raw.ayoo_booking}"),AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build())};n.createNotificationChannels(listOf(urgent,NotificationChannel("rider_updates","Booking and account updates",NotificationManager.IMPORTANCE_HIGH),NotificationChannel("rider_messages","Messages and earnings",NotificationManager.IMPORTANCE_DEFAULT),NotificationChannel("rider_announcements","AYOO Rider announcements",NotificationManager.IMPORTANCE_DEFAULT))) }
    private fun show(c:Context,r:RiderPushRoute) { if(!permission(c))return;val channel=when(r.type){"NEW_BOOKING_OFFER"->"rider_booking_urgent";"NEW_CHAT_MESSAGE","EARNINGS_PAYOUT_UPDATE"->"rider_messages";"AYOO_RIDER_ANNOUNCEMENT","TEST_PUSH"->"rider_announcements";else->"rider_updates"};val intent=Intent(c,MainActivity::class.java).putExtra("rider_notification_id",r.id.toString()).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP);val pi=PendingIntent.getActivity(c,r.id.toInt(),intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE);val b=NotificationCompat.Builder(c,channel).setSmallIcon(R.drawable.ic_push_notification).setContentTitle(r.title).setContentText(r.message).setStyle(NotificationCompat.BigTextStyle().bigText(r.message)).setAutoCancel(true).setContentIntent(pi).setPriority(if(channel=="rider_messages"||channel=="rider_announcements")NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH);NotificationManagerCompat.from(c).notify(if(r.type in setOf("NEW_BOOKING_OFFER","NEW_CHAT_MESSAGE","ORDER_READY_PICKUP","BOOKING_CANCELLED_REASSIGNED")) "ayoo_booking" else "ayoo_notice",r.id.toInt(),b.build()) }
}

class RiderFirebaseMessagingService: FirebaseMessagingService() {
    override fun onNewToken(token:String){RiderPush.scheduleRegistration(this)}
    override fun onMessageReceived(message:RemoteMessage){
        if (message.data["type"] == "AYOO_CALL") { message.data["call_id"]?.let { com.jcdevstudio.ayooriderapp.calling.CallApi.notify(this,it) }; return }
message.data["notification_id"]?.toLongOrNull()?.let{RiderPush.resolve(this,it,display=true)}}
}

class RiderPushRegistrationJob: JobService() {
    override fun onStartJob(params:JobParameters):Boolean { RiderPush.register(this){jobFinished(params,false)};return true }
    override fun onStopJob(params:JobParameters)=true
}
