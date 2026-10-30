package com.jcdevstudio.ayooriderapp.data.session

import android.content.Context
import com.jcdevstudio.ayooriderapp.core.network.RiderAuthResult
import com.jcdevstudio.ayooriderapp.model.RiderAccount
import com.jcdevstudio.ayooriderapp.model.RiderProfile
import com.jcdevstudio.ayooriderapp.core.notification.RiderPush

class RiderSessionManager(private val context: Context) {
    private val prefs = context.getSharedPreferences("ayoo_rider_session", Context.MODE_PRIVATE)

    val token: String? get() = prefs.getString("token", null)
    val isLoggedIn: Boolean get() = !token.isNullOrBlank()

    fun save(result: RiderAuthResult) {
        val rider = result.rider
        prefs.edit()
            .putString("token", result.token)
            .putLong("user_id", rider.userId)
            .putLong("rider_id", rider.riderId)
            .putString("name", rider.name)
            .putString("email", rider.email)
            .putString("phone", rider.phone)
            .putString("online_status", rider.onlineStatus)
            .putString("vehicle_type", rider.vehicleType)
            .putString("vehicle_plate", rider.vehiclePlate)
            .apply()
        RiderPush.scheduleRegistration(context)
    }

    fun updateOnlineStatus(status: String) {
        prefs.edit().putString("online_status", status).apply()
    }

    fun updateProfile(profile: RiderProfile) {
        prefs.edit()
            .putLong("user_id", profile.userId)
            .putLong("rider_id", profile.riderId)
            .putString("name", profile.name)
            .putString("email", profile.email)
            .putString("phone", profile.phone)
            .putString("online_status", profile.onlineStatus)
            .putString("vehicle_type", profile.vehicleType)
            .putString("vehicle_plate", profile.vehiclePlate)
            .apply()
    }

    fun rider(): RiderAccount? {
        if (!isLoggedIn) return null
        return RiderAccount(
            userId = prefs.getLong("user_id", 0L),
            riderId = prefs.getLong("rider_id", 0L),
            name = prefs.getString("name", "AYOO Rider") ?: "AYOO Rider",
            email = prefs.getString("email", null),
            phone = prefs.getString("phone", null),
            onlineStatus = prefs.getString("online_status", "offline") ?: "offline",
            vehicleType = prefs.getString("vehicle_type", null),
            vehiclePlate = prefs.getString("vehicle_plate", null)
        )
    }

    fun clear() = prefs.edit().clear().apply()
}
