package com.jcdevstudio.ayooriderapp.core.network

import android.util.Base64
import com.jcdevstudio.ayooriderapp.core.config.AppEnvironment
import com.jcdevstudio.ayooriderapp.model.RiderAccount
import com.jcdevstudio.ayooriderapp.model.RiderCustomer
import com.jcdevstudio.ayooriderapp.model.RiderDashboard
import com.jcdevstudio.ayooriderapp.model.RiderCashAdvance
import com.jcdevstudio.ayooriderapp.model.RiderCashAdvanceSummary
import com.jcdevstudio.ayooriderapp.model.RiderFinanceData
import com.jcdevstudio.ayooriderapp.model.RiderFinanceDelivery
import com.jcdevstudio.ayooriderapp.model.RiderFinanceSummary
import com.jcdevstudio.ayooriderapp.model.RiderOrder
import com.jcdevstudio.ayooriderapp.model.RiderOrderItem
import com.jcdevstudio.ayooriderapp.model.RiderProfile
import com.jcdevstudio.ayooriderapp.model.RiderPayout
import com.jcdevstudio.ayooriderapp.model.RiderPabiliJob
import com.jcdevstudio.ayooriderapp.model.RiderPharmacyJob
import com.jcdevstudio.ayooriderapp.model.RiderRemittance
import com.jcdevstudio.ayooriderapp.model.RiderStats
import com.jcdevstudio.ayooriderapp.model.RiderStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class RiderApiException(message: String) : Exception(message)
class RiderGoogleRegistrationRequired(val idToken: String, val email: String, val firstName: String, val lastName: String, val registrationToken: String? = null) : Exception("Rider registration required")

data class RiderAuthResult(
    val token: String,
    val rider: RiderAccount
)

data class RiderServiceAreaCheck(
    val available: Boolean,
    val cityName: String?,
    val provinceName: String?,
    val message: String
)

data class RiderOrderMessage(
    val id: Long,
    val senderName: String,
    val senderRole: String,
    val message: String,
    val createdAt: String,
    val isMine: Boolean,
    val imageUrl: String? = null
)

data class RiderAvailableOrdersResult(
    val orders: List<RiderOrder>,
    val message: String?
)

data class RiderDispatchBooking(
    val service: String,
    val id: Long,
    val referenceNo: String,
    val serviceLabel: String,
    val pickupName: String,
    val pickupAddress: String,
    val pickupLatitude: Double?,
    val pickupLongitude: Double?,
    val dropoffName: String,
    val dropoffAddress: String,
    val dropoffLatitude: Double?,
    val dropoffLongitude: Double?,
    val paymentMethod: String,
    val total: Double,
    val pickupEtaSeconds: Int?,
    val riderToPickupKm: Double?,
    val pickupToDropoffKm: Double?,
    val totalRouteKm: Double?,
    val riderEarning: Double
)

data class RiderDispatchOffer(
    val id: Long,
    val targetState: String,
    val secondsRemaining: Int,
    val booking: RiderDispatchBooking,
    val sharedTripSummary: String? = null
)

data class RiderDispatchState(
    val autoAcceptEnabled: Boolean,
    val offer: RiderDispatchOffer?,
    val queuedBooking: RiderDispatchBooking?,
    val latestAssignmentId: Long?,
    val bookingTypes: RiderBookingTypes
)

enum class RiderBookingType(val apiKey: String) {
    FOOD("food"), MART("mart"), PHARMACY("pharmacy"), PABILI("pabili")
}

data class RiderBookingTypes(val supported: Boolean, val enabled: Set<RiderBookingType>) {
    val allDisabled: Boolean get() = supported && enabled.isEmpty()
}

data class RiderBookingPreferences(val autoAcceptEnabled: Boolean, val bookingTypes: RiderBookingTypes)

internal fun parseRiderBookingTypes(data: JSONObject): RiderBookingTypes {
    val values = data.optJSONObject("booking_types")
    val supported = data.optBoolean("booking_types_supported") && values != null &&
        RiderBookingType.entries.all { values.has(it.apiKey) }
    return RiderBookingTypes(supported, RiderBookingType.entries.filter { values?.optBoolean(it.apiKey, true) != false }.toSet())
}

data class RiderIdentityChallenge(
    val challengeId: String?,
    val mode: String,
    val steps: List<String>,
    val verifiedToday: Boolean
)

data class RiderCodTopupResult(
    val action: String,
    val reference: String? = null,
    val amountCents: Long,
    val message: String,
    val url: String? = null
)

data class RiderLiveRoutePoint(val latitude: Double, val longitude: Double)

data class RiderLiveRoute(
    val points: List<RiderLiveRoutePoint>,
    val phase: String,
    val routeVersion: String,
    val routeToken: String?,
    val distanceMeters: Int,
    val durationSeconds: Int
)

data class RiderDemandPoint(
    val latitude: Double,
    val longitude: Double,
    val bookingCount: Int,
    val demandScore: Int,
    val label: String
)

object RiderApiClient {
    internal suspend fun ride(token: String, action: String, body: JSONObject? = null): JSONObject =
        withContext(Dispatchers.IO) {
        val fresh = if (action == "board" && body == null) "&fresh=${System.currentTimeMillis()}" else ""
        request(if (body == null) "GET" else "POST", "ride/index.php?action=$action$fresh", body, token).getJSONObject("data")
        }

    internal suspend fun marketplace(token: String, action: String, body: JSONObject? = null, before: Long = 0): JSONObject =
        withContext(Dispatchers.IO) {
            request(if (body == null) "GET" else "POST", "marketplace/index.php?action=$action&before=$before",
                body?.put("action", action), token).getJSONObject("data")
        }

    internal suspend fun express(token: String, action: String, body: JSONObject? = null): JSONObject =
        withContext(Dispatchers.IO) {
        val fresh = if (action == "jobs" && body == null) "&fresh=${System.currentTimeMillis()}" else ""
        request(if (body == null) "GET" else "POST", "express/index.php?action=$action&express_v2=1&express_commission=1$fresh", body, token).getJSONObject("data")
        }

    internal suspend fun partnerVehicles(token: String): JSONObject =
        withContext(Dispatchers.IO) {
            request("GET", "rider/vehicles/index.php", token = token).getJSONObject("data")
        }

    internal suspend fun registerPartnerVehicle(token: String, body: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            request("POST", "rider/vehicles/register.php", body, token).getJSONObject("data")
        }

    val expiredSessionToken = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    suspend fun checkSession(token: String) = withContext(Dispatchers.IO) { request("GET", "rider/auth/session.php", token=token); Unit }
    suspend fun loadSharedTrip(token: String): JSONObject? = withContext(Dispatchers.IO) {
        request("GET", "rider/dispatch/trip.php", token=token).optJSONObject("data")?.optJSONObject("shared_trip")
    }

    private var storeLogoCache: Map<Long, String> = emptyMap()
    private var storeLogoNameCache: Map<String, String> = emptyMap()
    private var storeLogoCacheAt: Long = 0L

    suspend fun loadActiveServiceCities(): List<String> = withContext(Dispatchers.IO) {
        val json = request("GET", "service-areas.php?role=rider&fresh=${System.currentTimeMillis()}")
        val data = json.optJSONObject("data") ?: JSONObject()
        val cities = data.optJSONArray("cities")
        buildList {
            if (cities != null) {
                for (i in 0 until cities.length()) {
                    val city = cities.optJSONObject(i) ?: continue
                    val name = city.optString("city_name").trim()
                    val province = city.optString("province_name").trim()
                    if (name.isNotBlank()) add(if (province.isNotBlank()) "$name, $province" else name)
                }
            }
        }
    }

    suspend fun checkServiceArea(latitude: Double, longitude: Double): RiderServiceAreaCheck = withContext(Dispatchers.IO) {
        val json = request(
            "GET",
            "service-areas.php?role=rider&lat=$latitude&lng=$longitude&fresh=${System.currentTimeMillis()}"
        )
        val data = json.optJSONObject("data") ?: JSONObject()
        val city = data.optJSONObject("city")
        RiderServiceAreaCheck(
            available = data.optBoolean("available", false),
            cityName = city?.optString("city_name")?.takeIf { it.isNotBlank() && it != "null" },
            provinceName = city?.optString("province_name")?.takeIf { it.isNotBlank() && it != "null" },
            message = data.optString("message", "AYOO Rider is not available at this location yet.")
        )
    }

    suspend fun register(
        name: String,
        email: String,
        phone: String,
        password: String,
        vehicleType: String,
        vehiclePlate: String,
        verificationImages: Map<String, ByteArray>,
        serviceLatitude: Double,
        serviceLongitude: Double,
        serviceCity: String,
        address: String,
        googleIdToken: String? = null,
        googleRegistrationToken: String? = null,
        operatorCode: String? = null,
        onProgress: (Float) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        val verification = JSONObject()
        verificationImages.forEach { (key, bytes) ->
            verification.put(key, Base64.encodeToString(bytes, Base64.NO_WRAP))
        }
        val body = JSONObject()
            .put("name", name)
            .put("email", email)
            .put("phone", phone)
            .put("password", password)
            .put("vehicle_type", vehicleType)
            .put("vehicle_plate", vehiclePlate)
            .put("service_latitude", serviceLatitude)
            .put("service_longitude", serviceLongitude)
            .put("service_city", serviceCity)
            .put("address", address)
            .put("verification", verification)
            .put("affiliation", if(operatorCode.isNullOrBlank()) "direct" else "operator")
            .put("operator_code", operatorCode.orEmpty())
        if (!googleRegistrationToken.isNullOrBlank()) body.put("google_registration_token", googleRegistrationToken)
        else googleIdToken?.let { body.put("google_id_token", it) }
        val json = requestRegistration(body, onProgress)
        json.optString("message", "Rider application submitted.")
    }

    suspend fun verifyOperator(code: String): String = withContext(Dispatchers.IO) {
        val response = request("POST", "rider/auth/operator_code.php", JSONObject().put("operator_code", code))
        val data = response.optJSONObject("data") ?: throw RiderApiException("Operator verification failed.")
        val name = data.optString("display_name")
        if(name.isBlank()) throw RiderApiException("Operator verification failed.")
        listOf(name,data.optString("city")).filter { it.isNotBlank() }.joinToString(" · ")
    }

    suspend fun login(identifier: String, password: String): RiderAuthResult = withContext(Dispatchers.IO) {
        val json = request(
            method = "POST",
            path = "rider/auth/login.php",
            body = JSONObject().put("identifier", identifier).put("password", password)
        )
        val data = json.optJSONObject("data") ?: throw RiderApiException("Invalid server response.")
        val rider = data.optJSONObject("rider") ?: throw RiderApiException("Rider data is missing.")
        RiderAuthResult(
            token = data.optString("token"),
            rider = rider.toAccount()
        )
    }

    suspend fun loginWithGoogle(idToken: String): RiderAuthResult = withContext(Dispatchers.IO) {
        val json = request("POST", "auth/google/android.php", JSONObject().put("id_token", idToken).put("role", "rider"))
        val data = json.optJSONObject("data") ?: throw RiderApiException("Invalid Google sign-in response.")
        if (data.optBoolean("registration_required")) throw RiderGoogleRegistrationRequired(idToken, data.optString("email"), data.optString("first_name"), data.optString("last_name"), data.optString("google_registration_token").takeIf { it.matches(Regex("[a-f0-9]{64}")) })
        val rider = data.optJSONObject("rider") ?: throw RiderApiException("Rider account is missing.")
        RiderAuthResult(token = data.optString("token"), rider = rider.toAccount())
    }

    suspend fun logout(token: String) = withContext(Dispatchers.IO) {
        request("POST", "auth/logout.php", JSONObject(), token)
        Unit
    }

    suspend fun loadDashboard(token: String): RiderDashboard = withContext(Dispatchers.IO) {
        val json = request("GET", "rider/dashboard.php", token = token)
        val data = json.optJSONObject("data") ?: throw RiderApiException("Dashboard data is missing.")
        val rider = data.optJSONObject("rider") ?: JSONObject()
        val stats = data.optJSONObject("stats") ?: JSONObject()
        RiderDashboard(
            rider = rider.toAccount(),
            stats = RiderStats(
                availableOrders = stats.optInt("available_orders"),
                activeDeliveries = stats.optInt("active_deliveries"),
                todayDeliveries = stats.optInt("today_deliveries"),
                todayEarnings = stats.optDouble("today_earnings"),
                totalDeliveries = stats.optInt("total_deliveries"),
                totalEarnings = stats.optDouble("total_earnings")
            ),
            faceRecognitionEnabled = data.optBoolean("face_recognition_enabled", true)
        )
    }

    suspend fun loadProfile(token: String): RiderProfile = withContext(Dispatchers.IO) {
        val json = request("GET", "rider/profile/index.php", token = token)
        parseProfile(json.optJSONObject("data")?.optJSONObject("profile") ?: throw RiderApiException("Profile data is missing."))
    }

    suspend fun updateProfile(
        token: String,
        name: String,
        email: String,
        phone: String,
        vehicleType: String,
        vehiclePlate: String,
        gcashName: String,
        gcashNumber: String
    ): RiderProfile = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("gcash_name", gcashName.trim())
            .put("gcash_number", gcashNumber.trim())
        val json = request("POST", "rider/profile/index.php", body, token)
        parseProfile(json.optJSONObject("data")?.optJSONObject("profile") ?: throw RiderApiException("Updated profile is missing."))
    }

    suspend fun loadFinance(token: String): RiderFinanceData = withContext(Dispatchers.IO) {
        val json = request("GET", "rider/finance/index.php", token = token)
        val data = json.optJSONObject("data") ?: throw RiderApiException("Finance data is missing.")
        val s = data.optJSONObject("summary") ?: JSONObject()
        val cod = s.optJSONObject("phase5_cod") ?: JSONObject()
        val deliveriesJson = data.optJSONArray("deliveries")
        val storeLogos = loadStoreLogoLookup()
        val remittancesJson = data.optJSONArray("remittances")
        val deliveries = buildList {
            if (deliveriesJson != null) for (i in 0 until deliveriesJson.length()) {
                val d = deliveriesJson.optJSONObject(i) ?: continue
                add(
                    RiderFinanceDelivery(
                        service = d.optString("service", "order"),
                        id = d.optLong("id"),
                        orderNo = d.optString("order_no"),
                        vendorId = if (d.isNull("vendor_id")) null else d.optLong("vendor_id"),
                        storeName = d.optString("store_name"),
                        storeLogoUrl = d.optString("store_logo_url").cleanNullable()
                            ?: storeLogos[d.optLong("vendor_id")]
                            ?: storeLogoNameCache[d.optString("store_name").trim().lowercase(Locale.US)],
                        deliveryFee = d.optDouble("delivery_fee"),
                        orderTotal = d.optDouble("order_total"),
                        paymentMethod = d.optString("payment_method"),
                        paymentStatus = d.optString("payment_status"),
                        codCollected = d.optDouble("cod_collected"),
                        earningsAppliedToCod = d.optDouble("earnings_applied_to_cod"),
                        withdrawableEarning = d.optDouble("withdrawable_earning", d.optDouble("delivery_fee")),
                        deliveredAt = d.optString("delivered_at")
                    )
                )
            }
        }
        val remittances = buildList {
            if (remittancesJson != null) for (i in 0 until remittancesJson.length()) {
                val r = remittancesJson.optJSONObject(i) ?: continue
                add(
                    RiderRemittance(
                        id = r.optLong("id"),
                        amount = r.optDouble("amount"),
                        status = r.optString("status"),
                        riderNote = r.optString("rider_note").cleanNullable(),
                        adminNote = r.optString("admin_note").cleanNullable(),
                        submittedAt = r.optString("submitted_at"),
                        reviewedAt = r.optString("reviewed_at").cleanNullable()
                    )
                )
            }
        }
        val payoutsJson = data.optJSONArray("payouts")
        val payouts = buildList {
            if (payoutsJson != null) for (i in 0 until payoutsJson.length()) {
                val r = payoutsJson.optJSONObject(i) ?: continue
                add(RiderPayout(
                    id = r.optLong("id"), amount = r.optDouble("amount"),
                    payoutMethod = r.optString("payout_method"), payoutAccount = r.optString("payout_account"),
                    status = r.optString("status", "pending"), adminNote = r.optString("admin_note").cleanNullable(),
                    requestedAt = r.optString("requested_at"), paidAt = r.optString("paid_at").cleanNullable()
                ))
            }
        }
        val cashAdvancesJson = data.optJSONObject("cash_advances") ?: JSONObject()
        val cashRows = cashAdvancesJson.optJSONArray("rows")
        val cashClaims = buildList {
            if (cashRows != null) for (i in 0 until cashRows.length()) {
                val row = cashRows.optJSONObject(i) ?: continue
                add(RiderCashAdvance(
                    orderId = row.optLong("order_id"),
                    amountCents = row.optLong("amount_cents"),
                    status = row.optString("status")
                ))
            }
        }
        RiderFinanceData(
            summary = RiderFinanceSummary(
                todayEarnings = s.optDouble("today_earnings"),
                weekEarnings = s.optDouble("week_earnings"),
                monthEarnings = s.optDouble("month_earnings"),
                totalEarnings = s.optDouble("total_earnings"),
                todayEarningsAppliedToCod = s.optDouble("today_earnings_applied_to_cod"),
                weekEarningsAppliedToCod = s.optDouble("week_earnings_applied_to_cod"),
                monthEarningsAppliedToCod = s.optDouble("month_earnings_applied_to_cod"),
                totalEarningsAppliedToCod = s.optDouble("total_earnings_applied_to_cod"),
                todayWithdrawableEarnings = s.optDouble("today_withdrawable_earnings", s.optDouble("today_earnings")),
                weekWithdrawableEarnings = s.optDouble("week_withdrawable_earnings", s.optDouble("week_earnings")),
                monthWithdrawableEarnings = s.optDouble("month_withdrawable_earnings", s.optDouble("month_earnings")),
                totalWithdrawableEarnings = s.optDouble("total_withdrawable_earnings", s.optDouble("total_earnings")),
                totalDeliveries = s.optInt("total_deliveries"),
                riderRating = s.optDouble("rider_rating", 5.0),
                ratingCount = s.optInt("rating_count"),
                acceptedJobs = s.optInt("accepted_jobs"),
                declinedJobs = s.optInt("declined_jobs"),
                cancelledJobs = s.optInt("cancelled_jobs"),
                acceptanceRate = s.optDouble("acceptance_rate"),
                codCollected = s.optDouble("cod_collected"),
                codRemitted = s.optDouble("cod_remitted"),
                codPending = s.optDouble("cod_pending"),
                cashOnHand = s.optDouble("cash_on_hand"),
                requestableRemittance = s.optDouble("requestable_remittance"),
                codLimit = cod.optDouble("cod_limit"),
                fundedCodReserve = cod.optDouble("funded_cod_reserve"),
                codCreditAllocation = cod.optString("allocation_mode") == "credit_limit",
                codReserveGap = cod.optDouble("cod_reserve_gap"),
                activeCodExposure = cod.optDouble("active_cod_exposure"),
                reservedCodExposure = cod.optDouble("reserved_cod_exposure"),
                availableCodCapacity = cod.optDouble("available_cod_capacity"),
                overdueCodAmount = cod.optDouble("overdue_amount"),
                codRestricted = cod.optBoolean("cod_restricted",false),
                codRestrictionReason = cod.optString("restriction_reason").cleanNullable(),
                legacyUnreconciledCod = cod.optDouble("legacy_unreconciled_cod"),
                payoutAvailable = s.optDouble("payout_available"),
                payoutPaid = s.optDouble("payout_paid"),
                payoutReserved = s.optDouble("payout_reserved"),
                minimumPayout = s.optDouble("minimum_payout", 500.0),
                settlementPayoutMode = s.optJSONObject("phase6_settlement") != null,
                accountingEligibleEarnings = s.optJSONObject("phase6_settlement")?.optDouble("accounting_eligible_amount") ?: 0.0,
                expressEarnings = s.optJSONObject("express_earnings")?.let { express ->
                    com.jcdevstudio.ayooriderapp.model.ExpressEarningsSummary(
                        deliveries = express.optInt("deliveries"),
                        earningsCents = express.optLong("earnings_cents"),
                        cashEarningsCents = express.optLong("cash_earnings_cents"),
                        prepaidEarningsCents = express.optLong("prepaid_earnings_cents"),
                        commissionCents = express.optLong("commission_cents"),
                        commissionDueCents = express.optLong("commission_due_cents"),
                        commissionOffsetCents = express.optLong("commission_offset_cents")
                    )
                }
            ),
            deliveries = deliveries,
            remittances = remittances,
            payouts = payouts,
            gcashName = data.optString("gcash_name").cleanNullable(),
            gcashNumber = data.optString("gcash_number").cleanNullable(),
            cashAdvances = RiderCashAdvanceSummary(
                pendingCents = cashAdvancesJson.optLong("pending_cents"),
                approvedCents = cashAdvancesJson.optLong("approved_cents"),
                reimbursedCents = cashAdvancesJson.optLong("reimbursed_cents"),
                codOffsetCents = cashAdvancesJson.optLong("cod_offset_cents"),
                claims = cashClaims
            )
        )
    }

    suspend fun submitPayout(token: String, amount: Double, note: String) = withContext(Dispatchers.IO) {
        request(
            "POST",
            "rider/finance/payout.php",
            JSONObject().put("amount", amount).put("note", note.trim()),
            token
        )
        Unit
    }

    suspend fun submitRemittance(token: String, amount: Double, note: String, requestKey: String? = null) = withContext(Dispatchers.IO) {
        request(
            "POST",
            "rider/finance/remittance.php",
            JSONObject().put("amount", amount).put("note", note).apply { requestKey?.let { put("request_key", it) } },
            token
        )
        Unit
    }

    suspend fun checkCodTopup(token:String,reference:String):String = withContext(Dispatchers.IO) {
        request("GET","wallet/status.php?reference="+java.net.URLEncoder.encode(reference,"UTF-8"),token=token).getJSONObject("data").getString("status")
    }

    suspend fun loadCodPaymentMethods(token:String):List<String> = withContext(Dispatchers.IO) {
        val data=request("GET","wallet/methods.php",token=token).optJSONObject("data") ?: JSONObject()
        val methods=data.optJSONArray("topup_methods") ?: return@withContext emptyList()
        buildList { for(i in 0 until methods.length()) methods.optString(i).takeIf { it.isNotBlank() }?.let(::add) }
    }

    suspend fun topUpCodAllocation(token: String, paymentMethod: String, requestKey: String, amount: Double? = null): RiderCodTopupResult = withContext(Dispatchers.IO) {
        val json = request(
            "POST",
            "rider/finance/cod-topup.php",
            JSONObject().put("payment_method", paymentMethod).put("request_key", requestKey).apply { amount?.let { put("amount", it) } },
            token
        )
        val data = json.optJSONObject("data") ?: JSONObject()
        RiderCodTopupResult(
            action = data.optString("action"),
            reference = data.optString("reference").cleanNullable(),
            amountCents = data.optLong("amount_cents"),
            message = data.optString("message"),
            url = data.optString("url").cleanNullable()
        )
    }

    suspend fun setOnlineStatus(token: String, status: String, latitude: Double? = null, longitude: Double? = null): String = withContext(Dispatchers.IO) {
        val json = request(
            "POST",
            "rider/status/toggle.php",
            JSONObject().put("online_status", status).apply {
                if (latitude != null && longitude != null) { put("latitude", latitude); put("longitude", longitude) }
            },
            token
        )
        json.optJSONObject("data")?.optString("online_status", status) ?: status
    }

    suspend fun startIdentityChallenge(token: String): RiderIdentityChallenge = withContext(Dispatchers.IO) {
        val json = request("POST", "rider/identity/challenge.php", JSONObject(), token)
        val data = json.optJSONObject("data") ?: JSONObject()
        val identity = data.optJSONObject("identity")
        val stepsJson = data.optJSONArray("steps")
        val steps = buildList {
            if (stepsJson != null) for (i in 0 until stepsJson.length()) {
                stepsJson.optString(i).takeIf(String::isNotBlank)?.let(::add)
            }
        }
        val challengeId = data.optString("challenge_id").cleanNullable()
        RiderIdentityChallenge(
            challengeId = challengeId,
            mode = data.optString("mode", "verify"),
            steps = steps.ifEmpty { listOf("up", "down") },
            verifiedToday = challengeId == null && data.optBoolean("verified_today", identity?.optBoolean("verified_today", false) ?: false)
        )
    }

    suspend fun completeIdentityChallenge(
        token: String,
        challengeId: String,
        steps: List<String>,
        durationMs: Long,
        identityEmbedding: List<Double>,
        enrollmentImages: Map<String, String> = emptyMap()
    ) = withContext(Dispatchers.IO) {
        val enrollmentImagesJson = JSONObject()
        enrollmentImages.forEach { (pose, image) -> enrollmentImagesJson.put(pose, image) }
        request(
            "POST",
            "rider/identity/complete.php",
            JSONObject()
                .put("challenge_id", challengeId)
                .put("completed_steps", JSONArray(steps))
                .put("duration_ms", durationMs)
                .put("identity_embedding", JSONArray(identityEmbedding))
                .put("embedding_version", 3)
                .put("enrollment_images", enrollmentImagesJson),
            token
        )
        Unit
    }

    suspend fun updateLocation(token: String, latitude: Double, longitude: Double, accuracyMeters: Float? = null, recordedAtSeconds: Long = System.currentTimeMillis() / 1000L): String? = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("latitude", latitude)
            .put("longitude", longitude)
            .put("recorded_at", recordedAtSeconds)
        if (accuracyMeters != null && accuracyMeters > 0f) payload.put("accuracy_meters", accuracyMeters.toDouble())
        val json = request(
            "POST",
            "rider/location/update.php",
            payload,
            token
        )
        json.optJSONObject("data")?.optString("online_status")?.cleanNullable()
            ?: json.optString("online_status").cleanNullable()
    }

    suspend fun loadDispatchState(token: String): RiderDispatchState = withContext(Dispatchers.IO) {
        val data = request("GET", "rider/dispatch/index.php?fresh=${System.currentTimeMillis()}", token = token).optJSONObject("data") ?: JSONObject()
        val offerJson = data.optJSONObject("offer")
        val queuedJson = data.optJSONObject("queued_booking")
        RiderDispatchState(
            autoAcceptEnabled = data.optBoolean("auto_accept_enabled", false),
            offer = offerJson?.optJSONObject("booking")?.let { booking ->
                RiderDispatchOffer(
                    id = offerJson.optLong("id"),
                    targetState = offerJson.optString("target_state", "active"),
                    secondsRemaining = offerJson.optInt("seconds_remaining", data.optInt("offer_timeout_seconds", 15)),
                    booking = parseDispatchBooking(booking, offerJson.optInt("pickup_eta_seconds").takeIf { offerJson.has("pickup_eta_seconds") && !offerJson.isNull("pickup_eta_seconds") }),
                    sharedTripSummary = offerJson.optJSONObject("score_breakdown")?.optJSONObject("shared_trip")?.let { extra ->
                        "Additional delivery · +${kotlin.math.ceil(extra.optInt("extra_trip_seconds") / 60.0).toInt()} min total · +${"%.1f".format(extra.optInt("extra_trip_meters") / 1000.0)} km · first customer +${kotlin.math.ceil(extra.optInt("delay_a_seconds") / 60.0).toInt()} min"
                    }
                )
            },
            queuedBooking = queuedJson?.optJSONObject("booking")?.let { booking ->
                parseDispatchBooking(booking, queuedJson.optInt("pickup_eta_seconds").takeIf { queuedJson.has("pickup_eta_seconds") && !queuedJson.isNull("pickup_eta_seconds") })
            },
            latestAssignmentId = if(data.has("latest_assignment_id")&&!data.isNull("latest_assignment_id")) data.optLong("latest_assignment_id") else null,
            bookingTypes = parseRiderBookingTypes(data)
        )
    }

    suspend fun loadDemandHeatmap(token: String): List<RiderDemandPoint> = withContext(Dispatchers.IO) {
        val arr = request("GET", "rider/demand/heatmap.php?fresh=${System.currentTimeMillis()}", token = token)
            .optJSONObject("data")?.optJSONArray("points") ?: JSONArray()
        buildList {
            for (i in 0 until arr.length()) {
                val point = arr.optJSONObject(i) ?: continue
                val latitude = point.optDouble("latitude", Double.NaN)
                val longitude = point.optDouble("longitude", Double.NaN)
                if (!latitude.isFinite() || !longitude.isFinite()) continue
                add(RiderDemandPoint(
                    latitude = latitude,
                    longitude = longitude,
                    bookingCount = point.optInt("booking_count"),
                    demandScore = point.optInt("demand_score"),
                    label = point.optString("label", "Demand area")
                ))
            }
        }
    }

    suspend fun setAutoAccept(token: String, enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        val data = request("POST", "rider/dispatch/preference.php", JSONObject().put("auto_accept_enabled", enabled), token).optJSONObject("data")
        data?.optBoolean("auto_accept_enabled", enabled) ?: enabled
    }

    suspend fun setBookingType(token: String, type: RiderBookingType, enabled: Boolean): RiderBookingTypes = withContext(Dispatchers.IO) {
        val body = JSONObject().put("booking_types", JSONObject().put(type.apiKey, enabled))
        val data = request("POST", "rider/dispatch/preference.php", body, token).optJSONObject("data")
            ?: throw RiderApiException("Booking preferences could not be saved.")
        val preferences = parseRiderBookingTypes(data)
        if (!preferences.supported || (type in preferences.enabled) != enabled) {
            throw RiderApiException("Booking preference was not saved. Refresh and try again.")
        }
        preferences
    }

    suspend fun loadBookingPreferences(token: String): RiderBookingPreferences = withContext(Dispatchers.IO) {
        val data = request("GET", "rider/dispatch/preference.php", token = token).optJSONObject("data")
            ?: throw RiderApiException("Unable to load booking preferences.")
        RiderBookingPreferences(data.optBoolean("auto_accept_enabled"), parseRiderBookingTypes(data))
    }

    suspend fun acceptDispatchOffer(token: String, offerId: Long) = withContext(Dispatchers.IO) {
        request("POST", "rider/dispatch/accept.php", JSONObject().put("offer_id", offerId), token); Unit
    }

    suspend fun declineDispatchOffer(token: String, offerId: Long) = withContext(Dispatchers.IO) {
        request("POST", "rider/dispatch/decline.php", JSONObject().put("offer_id", offerId), token); Unit
    }

    private fun parseDispatchBooking(value: JSONObject, pickupEtaSeconds: Int?): RiderDispatchBooking = RiderDispatchBooking(
        service = value.optString("service"),
        id = value.optLong("id"),
        referenceNo = value.optString("reference_no"),
        serviceLabel = value.optString("service_label", value.optString("service")),
        pickupName = value.optString("pickup_name", "Pickup"),
        pickupAddress = value.optString("pickup_address", value.optString("pickup_name", "Pickup")),
        pickupLatitude = value.optNullableDouble("pickup_latitude"),
        pickupLongitude = value.optNullableDouble("pickup_longitude"),
        dropoffName = value.optString("dropoff_name", "Customer"),
        dropoffAddress = value.optString("dropoff_address", "Drop-off"),
        dropoffLatitude = value.optNullableDouble("delivery_latitude"),
        dropoffLongitude = value.optNullableDouble("delivery_longitude"),
        paymentMethod = value.optString("payment_method"),
        total = value.optDouble("total"),
        pickupEtaSeconds = pickupEtaSeconds,
        riderToPickupKm = value.optNullableDouble("rider_to_pickup_km"),
        pickupToDropoffKm = value.optNullableDouble("pickup_to_dropoff_km"),
        totalRouteKm = value.optNullableDouble("total_route_km"),
        riderEarning = value.optDouble("rider_earning")
    )

    suspend fun loadAvailablePharmacy(token: String): List<RiderPharmacyJob> = withContext(Dispatchers.IO) {
        parsePharmacy(request("GET", "rider/pharmacy/available.php", token = token))
    }

    suspend fun loadMyPharmacy(token: String): List<RiderPharmacyJob> = withContext(Dispatchers.IO) {
        parsePharmacy(request("GET", "rider/pharmacy/index.php", token = token))
    }

    suspend fun acceptPharmacy(token: String, id: Long) = withContext(Dispatchers.IO) {
        val offer=loadDispatchState(token).offer
        if(offer?.booking?.service=="pharmacy"&&offer.booking.id==id)acceptDispatchOffer(token,offer.id)
        else request("POST", "rider/pharmacy/accept.php", JSONObject().put("id", id), token)
        Unit
    }

    suspend fun declinePharmacy(token: String, id: Long) = withContext(Dispatchers.IO) {
        val offer=loadDispatchState(token).offer
        if(offer?.booking?.service=="pharmacy"&&offer.booking.id==id)declineDispatchOffer(token,offer.id)
        else request("POST", "rider/pharmacy/decline.php", JSONObject().put("id", id), token)
        Unit
    }

    suspend fun markPharmacyArrived(token: String, id: Long) = withContext(Dispatchers.IO) {
        request("POST", "rider/pharmacy/arrived.php", JSONObject().put("id", id), token); Unit
    }

    suspend fun updatePharmacyStatus(token: String, id: Long, status: String) = withContext(Dispatchers.IO) {
        request("POST", "rider/pharmacy/status.php", JSONObject().put("id", id).put("status", status), token); Unit
    }

    suspend fun releasePharmacy(token: String, id: Long) = withContext(Dispatchers.IO) {
        request("POST", "rider/pharmacy/release.php", JSONObject().put("id", id), token); Unit
    }

    suspend fun loadAvailablePabili(token: String): List<RiderPabiliJob> = withContext(Dispatchers.IO) {
        parsePabili(request("GET", "rider/pabili/available.php", token = token))
    }

    suspend fun loadMyPabili(token: String): List<RiderPabiliJob> = withContext(Dispatchers.IO) {
        parsePabili(request("GET", "rider/pabili/index.php", token = token))
    }

    suspend fun acceptPabili(token: String, id: Long) = withContext(Dispatchers.IO) {
        val offer=loadDispatchState(token).offer
        if(offer?.booking?.service=="pabili"&&offer.booking.id==id)acceptDispatchOffer(token,offer.id)
        else request("POST", "rider/pabili/accept.php", JSONObject().put("id", id), token)
        Unit
    }

    suspend fun declinePabili(token: String, id: Long) = withContext(Dispatchers.IO) {
        val offer=loadDispatchState(token).offer
        if(offer?.booking?.service=="pabili"&&offer.booking.id==id)declineDispatchOffer(token,offer.id)
        else request("POST", "rider/pabili/decline.php", JSONObject().put("id", id), token)
        Unit
    }

    suspend fun markPabiliArrived(token: String, id: Long) = withContext(Dispatchers.IO) {
        request("POST", "rider/pabili/arrived.php", JSONObject().put("id", id), token); Unit
    }

    suspend fun confirmPabiliPurchase(token: String, id: Long, actualAmount: Double, receiptImageBase64: String) = withContext(Dispatchers.IO) {
        request("POST", "rider/pabili/purchase.php", JSONObject().put("id", id).put("actual_amount", actualAmount).put("receipt_image_base64", receiptImageBase64), token); Unit
    }

    suspend fun updatePabiliStatus(token: String, id: Long, status: String) = withContext(Dispatchers.IO) {
        request("POST", "rider/pabili/status.php", JSONObject().put("id", id).put("status", status), token); Unit
    }

    suspend fun releasePabili(token: String, id: Long) = withContext(Dispatchers.IO) {
        request("POST", "rider/pabili/release.php", JSONObject().put("id", id), token); Unit
    }

    suspend fun loadAvailableOrdersWithStatus(token: String): RiderAvailableOrdersResult = withContext(Dispatchers.IO) {
        val response = request("GET", "rider/orders/available.php", token = token)
        val message = response.optJSONObject("data")?.optString("availability_message")
            ?.takeIf { it.isNotBlank() && it != "null" }
        RiderAvailableOrdersResult(orders = parseOrders(response, loadStoreLogoLookup()), message = message)
    }

    // Compatibility for the existing screens; no API contract changes.
    suspend fun loadAvailableOrders(token: String): List<RiderOrder> = loadAvailableOrdersWithStatus(token).orders

    suspend fun loadMyOrders(token: String): List<RiderOrder> = withContext(Dispatchers.IO) {
        parseOrders(request("GET", "rider/orders/index.php", token = token), loadStoreLogoLookup())
    }

    suspend fun loadSyncedLiveRoute(token: String, service: String, id: Long): RiderLiveRoute = withContext(Dispatchers.IO) {
        val json = request("GET", "rider/routes/active.php?service=$service&id=$id&fresh=${System.currentTimeMillis()}", token = token)
        val route = json.optJSONObject("data")?.optJSONObject("route") ?: throw RiderApiException("Live route is unavailable.")
        val encoded = route.optString("encoded_polyline")
        val points = decodeGooglePolyline(encoded)
        if (points.size < 2) throw RiderApiException("Live route geometry is unavailable.")
        RiderLiveRoute(
            points = points,
            phase = route.optString("phase"),
            routeVersion = route.optString("route_version"),
            routeToken = route.optString("route_token").takeIf { it.isNotBlank() && it != "null" },
            distanceMeters = route.optInt("distance_meters"),
            durationSeconds = route.optInt("duration_seconds")
        )
    }

    private fun decodeGooglePolyline(encoded: String): List<RiderLiveRoutePoint> {
        if (encoded.isBlank()) return emptyList()
        val points = mutableListOf<RiderLiveRoutePoint>()
        var index = 0
        var latitude = 0
        var longitude = 0
        fun nextDelta(): Int {
            var result = 0
            var shift = 0
            var value: Int
            do {
                if (index >= encoded.length) throw RiderApiException("Invalid live route geometry.")
                value = encoded[index++].code - 63
                result = result or ((value and 0x1f) shl shift)
                shift += 5
            } while (value >= 0x20)
            return if ((result and 1) != 0) (result shr 1).inv() else result shr 1
        }
        while (index < encoded.length) {
            latitude += nextDelta()
            longitude += nextDelta()
            points += RiderLiveRoutePoint(latitude / 1e5, longitude / 1e5)
        }
        return points
    }

    suspend fun acceptOrder(token: String, orderId: Long) = withContext(Dispatchers.IO) {
        val offer=loadDispatchState(token).offer
        if(offer?.booking?.service=="order"&&offer.booking.id==orderId)acceptDispatchOffer(token,offer.id)
        else request("POST", "rider/orders/accept.php", JSONObject().put("order_id", orderId), token)
        Unit
    }

    suspend fun declineOrder(token: String, orderId: Long, reason: String = "") = withContext(Dispatchers.IO) {
        val offer=loadDispatchState(token).offer
        if(offer?.booking?.service=="order"&&offer.booking.id==orderId)declineDispatchOffer(token,offer.id)
        else request("POST", "rider/orders/decline.php", JSONObject().put("order_id", orderId).put("reason", reason), token)
        Unit
    }

    suspend fun cancelAssignedOrder(token: String, orderId: Long, reason: String = "") = withContext(Dispatchers.IO) {
        request("POST", "rider/orders/cancel.php", JSONObject().put("order_id", orderId).put("reason", reason), token)
        Unit
    }

    suspend fun markArrivedAtStore(token: String, orderId: Long) = withContext(Dispatchers.IO) {
        request("POST", "rider/orders/arrived.php", JSONObject().put("order_id", orderId), token)
        Unit
    }

    suspend fun updateOrderStatus(token: String, orderId: Long, status: String, codAmount: Double? = null, customerCredit: Boolean = false) = withContext(Dispatchers.IO) {
        val body = JSONObject().put("order_id", orderId).put("status", status)
        codAmount?.let { body.put("cod_amount", it) }
        if(customerCredit)body.put("customer_credit",true)
        request(
            "POST",
            "rider/orders/status.php",
            body,
            token
        )
        Unit
    }

    suspend fun confirmCodReceived(token: String, orderId: Long, amount: Double) = withContext(Dispatchers.IO) {
        request("POST", "rider/orders/cod-received.php", JSONObject().put("order_id", orderId).put("amount", amount), token)
        Unit
    }

    suspend fun loadOrderMessages(token: String, orderId: Long): List<RiderOrderMessage> = withContext(Dispatchers.IO) {
        val json = request("GET", "orders/messages.php?order_id=$orderId", token = token)
        parseOrderMessages(json)
    }

    suspend fun sendOrderMessage(token: String, orderId: Long, message: String): List<RiderOrderMessage> = withContext(Dispatchers.IO) {
        val json = request(
            "POST",
            "orders/messages.php",
            JSONObject().put("order_id", orderId).put("message", message.trim()),
            token
        )
        parseOrderMessages(json)
    }

    suspend fun sendOrderImageMessage(
        token: String,
        orderId: Long,
        webpBytes: ByteArray,
        caption: String = ""
    ): List<RiderOrderMessage> = withContext(Dispatchers.IO) {
        val json = request(
            "POST",
            "orders/messages.php",
            JSONObject()
                .put("order_id", orderId)
                .put("message", caption.trim())
                .put("image_webp_base64", Base64.encodeToString(webpBytes, Base64.NO_WRAP)),
            token
        )
        parseOrderMessages(json)
    }

    private fun parseOrderMessages(json: JSONObject): List<RiderOrderMessage> {
        val arr = json.optJSONObject("data")?.optJSONArray("messages") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                add(
                    RiderOrderMessage(
                        id = m.optLong("id"),
                        senderName = m.optString("sender_name", "AYOO"),
                        senderRole = m.optString("sender_role"),
                        message = m.optString("message"),
                        createdAt = m.optString("created_at"),
                        isMine = m.optBoolean("is_mine", false),
                        imageUrl = if (m.isNull("image_url")) null else m.optString("image_url").cleanNullable()
                    )
                )
            }
        }
    }

    private fun parseProfile(p: JSONObject): RiderProfile = RiderProfile(
        userId = p.optLong("user_id"),
        riderId = p.optLong("rider_id"),
        name = p.optString("name", "AYOO Rider"),
        email = p.optString("email").cleanNullable(),
        phone = p.optString("phone").cleanNullable(),
        onlineStatus = p.optString("online_status", "offline"),
        vehicleType = p.optString("vehicle_type").cleanNullable(),
        vehiclePlate = p.optString("vehicle_plate").cleanNullable(),
        accountStatus = p.optString("account_status", "active"),
        profilePhoto = p.optString("profile_photo").cleanNullable(),
        gcashName = p.optString("gcash_name").cleanNullable(),
        gcashNumber = p.optString("gcash_number").cleanNullable(),
        rating = p.optDouble("rating", 5.0),
        ratingCount = p.optInt("rating_count")
    )

    private fun JSONObject.toAccount(): RiderAccount = RiderAccount(
        userId = optLong("user_id"),
        riderId = optLong("rider_id"),
        name = optString("name", "AYOO Rider"),
        email = optString("email").cleanNullable(),
        phone = optString("phone").cleanNullable(),
        onlineStatus = optString("online_status", "offline"),
        vehicleType = optString("vehicle_type").cleanNullable(),
        vehiclePlate = optString("vehicle_plate").cleanNullable()
    )

    private fun loadStoreLogoLookup(): Map<Long, String> {
        val now = System.currentTimeMillis()
        if (storeLogoCache.isNotEmpty() && now - storeLogoCacheAt < 10 * 60 * 1000L) return storeLogoCache
        return try {
            val stores = request("GET", "home.php").optJSONObject("data")?.optJSONArray("stores")
            val names = mutableMapOf<String, String>()
            val result = buildMap {
                if (stores != null) for (i in 0 until stores.length()) {
                    val store = stores.optJSONObject(i) ?: continue
                    val logo = store.optString("logo_url").cleanNullable() ?: continue
                    put(store.optLong("id"), logo)
                    store.optString("name").trim().takeIf { it.isNotBlank() }?.let { names[it.lowercase(Locale.US)] = logo }
                }
            }
            storeLogoCache = result
            storeLogoNameCache = names
            storeLogoCacheAt = now
            result
        } catch (_: Exception) {
            storeLogoCache
        }
    }

    private fun parseOrders(json: JSONObject, logoLookup: Map<Long, String> = emptyMap()): List<RiderOrder> {
        val arr = json.optJSONObject("data")?.optJSONArray("orders") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val order = arr.optJSONObject(i) ?: continue
                val storeJson = order.optJSONObject("store") ?: JSONObject()
                val customerJson = order.optJSONObject("customer") ?: JSONObject()
                val itemsJson = order.optJSONArray("items")
                val items = buildList {
                    if (itemsJson != null) {
                        for (j in 0 until itemsJson.length()) {
                            val item = itemsJson.optJSONObject(j) ?: continue
                            add(
                                RiderOrderItem(
                                    productId = if (item.isNull("product_id")) null else item.optLong("product_id"),
                                    name = item.optString("name"),
                                    unitPrice = item.optDouble("unit_price"),
                                    quantity = item.optInt("quantity"),
                                    lineTotal = item.optDouble("line_total"),
                                    imageUrl = item.optString("image_url").cleanNullable(),
                                    configurationSummary = item.optString("configuration_summary").cleanNullable(),
                                    quantityDecimal = if(item.isNull("quantity_decimal"))null else item.optDouble("quantity_decimal")
                                )
                            )
                        }
                    }
                }
                add(
                    RiderOrder(
                        fulfillmentMode = order.optString("fulfillment_mode", "partner_vendor"),
                        id = order.optLong("id"),
                        canAccept = order.optBoolean("can_accept", true),
                        acceptBlockReason = order.optString("accept_block_reason").cleanNullable(),
                        orderNo = order.optString("display_order_no", order.optString("order_no")),
                        status = order.optString("status", "ready_for_pickup"),
                        statusLabel = order.optString("status_label", "Ready for pickup"),
                        paymentMethod = order.optString("payment_method", "cod"),
                        paymentStatus = order.optString("payment_status", "unpaid"),
                        subtotal = order.optDouble("subtotal"),
                        deliveryFee = order.optDouble("delivery_fee"),
                        tipAmount = order.optDouble("tip_amount", 0.0),
                        riderEarning = order.optDouble("rider_earning", order.optDouble("delivery_fee")),
                        riderToStoreKm = order.optNullableDouble("rider_to_store_km"),
                        storeToCustomerKm = order.optNullableDouble("store_to_customer_km"),
                        totalRouteKm = order.optNullableDouble("total_route_km"),
                        previouslyCancelledByRider = order.optBoolean("previously_cancelled_by_rider", false),
                        pickupVerificationRequired = order.optBoolean("pickup_verification_required", false),
                        pickupVerified = order.optBoolean("pickup_verified", false),
                        total = order.optDouble("total"),
                        codCollectAmount = order.optDouble("cod_collect_amount", if (order.optString("payment_method") == "cod") order.optDouble("total") else 0.0),
                        codReceived = order.optBoolean("cod_received", true),
                        shoppingNeedsReconciliation = order.optBoolean("shopping_needs_reconciliation", false),
                        mergedOrderCount = order.optInt("merged_order_count", 1).coerceAtLeast(1),
                        deliveryAddress = order.optString("delivery_address"),
                        deliveryLatitude = order.optNullableDouble("delivery_latitude"),
                        deliveryLongitude = order.optNullableDouble("delivery_longitude"),
                        notes = order.optString("notes").cleanNullable(),
                        createdAt = order.optString("created_at"),
                        store = RiderStore(
                            vendorId = storeJson.optLong("vendor_id"),
                            name = storeJson.optString("name", "AYOO Store"),
                            address = storeJson.optString("address"),
                            latitude = storeJson.optNullableDouble("latitude"),
                            longitude = storeJson.optNullableDouble("longitude"),
                            logoUrl = storeJson.optString("logo_url").cleanNullable()
                                ?: logoLookup[storeJson.optLong("vendor_id")]
                        ),
                        customer = RiderCustomer(
                            name = customerJson.optString("name", "Customer"),
                            phone = null,
                            email = customerJson.optString("email").cleanNullable()
                        ),
                        items = items
                    )
                )
            }
        }
    }


    private fun parsePharmacy(json: JSONObject): List<RiderPharmacyJob> {
        val arr = json.optJSONObject("data")?.optJSONArray("requests") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                add(RiderPharmacyJob(
                    id = p.optLong("id"),
                    canAccept = p.optBoolean("can_accept", true),
                    acceptBlockReason = p.optString("accept_block_reason").cleanNullable(),
                    requestNo = p.optString("request_no"),
                    status = p.optString("status", "ready_for_rider"),
                    statusLabel = p.optString("status_label", "Pharmacy delivery"),
                    paymentMethod = p.optString("payment_method", "cod"),
                    paymentStatus = p.optString("payment_status", "unpaid"),
                    requestedItems = p.optString("requested_items"),
                    pharmacyName = p.optString("pharmacy_name", "AYOO Pharmacy"),
                    pharmacyAddress = p.optString("pharmacy_address"),
                    pharmacyLatitude = p.optNullableDouble("pharmacy_latitude"),
                    pharmacyLongitude = p.optNullableDouble("pharmacy_longitude"),
                    deliveryAddress = p.optString("delivery_address"),
                    deliveryLatitude = p.optDouble("delivery_latitude"),
                    deliveryLongitude = p.optDouble("delivery_longitude"),
                    quotedSubtotal = p.optNullableDouble("quoted_subtotal"),
                    deliveryFee = p.optDouble("delivery_fee"),
                    total = p.optDouble("total"),
                    availabilityNotes = p.optString("availability_notes").cleanNullable(),
                    customerNotes = p.optString("customer_notes").cleanNullable(),
                    customerName = p.optString("customer_name", "Customer"),
                    customerPhone = null,
                    createdAt = p.optString("created_at"),
                    updatedAt = p.optString("updated_at")
                ))
            }
        }
    }

    private fun parsePabili(json: JSONObject): List<RiderPabiliJob> {
        val arr = json.optJSONObject("data")?.optJSONArray("requests") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                add(RiderPabiliJob(
                    id = p.optLong("id"),
                    canAccept = p.optBoolean("can_accept", true),
                    acceptBlockReason = p.optString("accept_block_reason").cleanNullable(),
                    requestNo = p.optString("request_no"),
                    status = p.optString("status", "pending"),
                    statusLabel = p.optString("status_label", "Pabili"),
                    paymentMethod = p.optString("payment_method", "cod"),
                    paymentStatus = p.optString("payment_status", "unpaid"),
                    buyFrom = p.optString("buy_from"),
                    itemList = p.optString("item_list"),
                    pickupLatitude = p.optDouble("pickup_latitude"),
                    pickupLongitude = p.optDouble("pickup_longitude"),
                    deliveryAddress = p.optString("delivery_address"),
                    deliveryLatitude = p.optDouble("delivery_latitude"),
                    deliveryLongitude = p.optDouble("delivery_longitude"),
                    estimatedBudget = p.optDouble("estimated_budget"),
                    actualPurchaseAmount = if (p.has("actual_purchase_amount") && !p.isNull("actual_purchase_amount")) p.optDouble("actual_purchase_amount") else null,
                    deliveryFee = p.optDouble("delivery_fee"),
                    total = p.optDouble("total"),
                    notes = p.optString("notes").cleanNullable(),
                    referenceImageUrl = p.optString("reference_image_url").cleanNullable(),
                    receiptImageUrl = p.optString("receipt_image_url").cleanNullable(),
                    customerName = p.optString("customer_name", "Customer"),
                    customerPhone = null,
                    createdAt = p.optString("created_at"),
                    updatedAt = p.optString("updated_at")
                ))
            }
        }
    }

    private fun requestRegistration(body: JSONObject, onProgress: (Float) -> Unit): JSONObject {
        val payload = body.toString().toByteArray(Charsets.UTF_8)
        var lastError: Exception? = null
        repeat(2) { attempt ->
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(AppEnvironment.apiBaseUrl + "rider/auth/register.php").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 30_000
                    readTimeout = 120_000
                    doInput = true
                    doOutput = true
                    useCaches = false
                    setFixedLengthStreamingMode(payload.size)
                    setRequestProperty("Accept", "application/json")
            setRequestProperty("X-AYOO-Shared-Trip", "1")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("User-Agent", "AYOO-Rider-Android")
                }
                connection.outputStream.use { output ->
                    var sent = 0
                    onProgress(0f)
                    while (sent < payload.size) {
                        val count = minOf(32 * 1024, payload.size - sent)
                        output.write(payload, sent, count)
                        sent += count
                        onProgress(sent.toFloat() / payload.size)
                    }
                    output.flush()
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val raw = stream?.use { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText() }.orEmpty().trim().removePrefix("\uFEFF")
                val first = raw.indexOf('{')
                val last = raw.lastIndexOf('}')
                val jsonText = if (first >= 0 && last > first) raw.substring(first, last + 1) else raw
                val json = try { JSONObject(jsonText.ifBlank { "{}" }) } catch (_: Exception) { JSONObject() }
                if (status !in 200..299 || !json.optBoolean("success", status in 200..299)) {
                    throw RiderApiException(json.optString("message").takeIf { it.isNotBlank() } ?: "Unable to submit rider application (HTTP $status).")
                }
                return json
            } catch (e: RiderApiException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt == 0) Thread.sleep(1200)
            } finally {
                connection?.disconnect()
            }
        }
        throw RiderApiException("Can't reach the AYOO live server while submitting the rider application. Please check your internet and try again.")
    }

    suspend fun shopping(token: String, orderNo: String = "", orderId: Long = 0, body: JSONObject? = null): JSONObject? = withContext(Dispatchers.IO) {
        val path = "orders/shopping.php?order_no=" + java.net.URLEncoder.encode(orderNo,"UTF-8") + "&order_id=" + orderId
        if (body != null) { body.put("order_no", orderNo).put("order_id", orderId) }
        request(if(body == null) "GET" else "POST", path, body, token).optJSONObject("data")?.optJSONObject("shopping")
    }

    suspend fun securePurchase(token:String, orderId:Long, body:JSONObject):JSONObject = withContext(Dispatchers.IO) {
        request("POST","orders/purchase.php",body.put("order_id",orderId),token).getJSONObject("data")
    }

    private fun request(
        method: String,
        path: String,
        body: JSONObject? = null,
        token: String? = null
    ): JSONObject {
        val url = URL(AppEnvironment.apiBaseUrl + path)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("X-AYOO-Shared-Trip", "1")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            if (!token.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $token")
            doInput = true
        }
        if (method != "GET" && body != null) {
            connection.doOutput = true
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body.toString()) }
        }

        val status = connection.responseCode
        if (status == 401 && !token.isNullOrBlank()) expiredSessionToken.value = token
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val text = if (stream != null) BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() } else ""
        connection.disconnect()

        val json = try { JSONObject(text.ifBlank { "{}" }) } catch (_: Exception) { JSONObject() }
        if (status !in 200..299 || !json.optBoolean("success", status in 200..299)) {
            throw RiderApiException(json.optString("message", "Server error ($status)."))
        }
        return json
    }

    private fun String.cleanNullable(): String? = takeIf { it.isNotBlank() && it != "null" }

    private fun JSONObject.optNullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return optDouble(key).takeUnless { it.isNaN() }
    }
}
