package com.jcdevstudio.ayooriderapp.core.notification

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.jcdevstudio.ayooriderapp.MainActivity
import com.jcdevstudio.ayooriderapp.R
import com.jcdevstudio.ayooriderapp.core.network.RiderApiClient
import com.jcdevstudio.ayooriderapp.data.session.RiderSessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** Express IDs are independent of Smart Dispatch offer IDs. */
internal class ExpressOfferHistory {
    private val seen = linkedSetOf<Long>()
    private var riderId = 0L

    @Synchronized
    fun takeNew(rider: Long, ids: List<Long>): Long? {
        if (rider <= 0) return null
        if (riderId != rider) {
            riderId = rider
            seen.clear()
        }
        val first = ids.firstOrNull { it > 0 && it !in seen }
        seen.addAll(ids.filter { it > 0 })
        if (seen.size > 500) seen.retainAll(seen.takeLastIds() + ids)
        return first
    }

    private fun Set<Long>.takeLastIds() = toList().takeLast(300).toSet()
}

internal object ExpressOffers {
    @Volatile var foreground = false
    val history = ExpressOfferHistory()
    val rideHistory = ExpressOfferHistory()
    const val OPEN = "com.jcdevstudio.ayooriderapp.OPEN_EXPRESS"
    const val OPEN_RIDE = "com.jcdevstudio.ayooriderapp.OPEN_RIDE"
    private const val TAG = "ayoo_express"
    private const val ID = 2102
    private const val RIDE_ID = 2103

    fun clear(context: Context) {
        context.getSystemService(NotificationManager::class.java).cancel(TAG, ID)
        context.getSystemService(NotificationManager::class.java).cancel(TAG, RIDE_ID)
    }

    // Runs only in the existing online service. The visible app owns its own Jobs feed.
    suspend fun background(context: Context, session: RiderSessionManager) {
        while (currentCoroutineContext().isActive) {
            val token = session.token
            val rider = session.rider()
            if (!foreground && !token.isNullOrBlank() && rider?.onlineStatus == "online" &&
                NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                for (ride in listOf(false, true)) {
                    if (foreground || session.token != token || session.rider()?.onlineStatus != "online") break
                    try {
                        val jobs = if (ride) RiderApiClient.ride(token, "board").getJSONArray("offers")
                            else RiderApiClient.express(token, "jobs").getJSONArray("jobs")
                        if (foreground || session.token != token || session.rider()?.onlineStatus != "online") break
                        val ids = List(jobs.length()) { jobs.getJSONObject(it).getLong("id") }
                        val seen = if (ride) rideHistory else history
                        val notificationId = if (ride) RIDE_ID else ID
                        if (ids.isEmpty()) context.getSystemService(NotificationManager::class.java).cancel(TAG, notificationId)
                        else if (seen.takeNew(rider.riderId, ids) != null) notifyJobs(context, ride, notificationId)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // A failed request must not suppress the other service.
                    }
                }
            } else if (rider?.onlineStatus != "online") clear(context)
            delay(12_000)
        }
    }

    private fun notifyJobs(context: Context, ride: Boolean, notificationId: Int) {
        val intent = Intent(context, MainActivity::class.java).setAction(if (ride) OPEN_RIDE else OPEN)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val open = PendingIntent.getActivity(context, notificationId, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notice = NotificationCompat.Builder(context, "rider_booking_urgent")
            .setSmallIcon(R.drawable.ic_push_notification)
            .setContentTitle(if (ride) "New Ride booking" else "New Express booking")
            .setContentText(if (ride) "View nearby passenger requests" else "View nearby Express jobs")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open).setAutoCancel(true).setTimeoutAfter(60_000).build()
        context.getSystemService(NotificationManager::class.java).notify(TAG, notificationId, notice)
    }
}
