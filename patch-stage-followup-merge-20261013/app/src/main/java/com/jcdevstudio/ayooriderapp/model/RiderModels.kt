package com.jcdevstudio.ayooriderapp.model

data class RiderAccount(
    val userId: Long,
    val riderId: Long,
    val name: String,
    val email: String?,
    val phone: String?,
    val onlineStatus: String,
    val vehicleType: String? = null,
    val vehiclePlate: String? = null
)

data class RiderStats(
    val availableOrders: Int = 0,
    val activeDeliveries: Int = 0,
    val todayDeliveries: Int = 0,
    val todayEarnings: Double = 0.0,
    val totalDeliveries: Int = 0,
    val totalEarnings: Double = 0.0
)

data class RiderDashboard(
    val rider: RiderAccount,
    val stats: RiderStats
)

data class RiderStore(
    val vendorId: Long,
    val name: String,
    val address: String,
    val latitude: Double?,
    val longitude: Double?,
    val logoUrl: String? = null
)

data class RiderCustomer(
    val name: String,
    val phone: String?,
    val email: String?
)

data class RiderOrderItem(
    val productId: Long?,
    val name: String,
    val unitPrice: Double,
    val quantity: Int,
    val lineTotal: Double,
    val imageUrl: String? = null
)

data class RiderOrder(
    val id: Long,
    val orderNo: String,
    val status: String,
    val statusLabel: String,
    val paymentMethod: String,
    val paymentStatus: String,
    val subtotal: Double,
    val deliveryFee: Double,
    val tipAmount: Double = 0.0,
    val riderEarning: Double = 0.0,
    val riderToStoreKm: Double? = null,
    val storeToCustomerKm: Double? = null,
    val totalRouteKm: Double? = null,
    val previouslyCancelledByRider: Boolean = false,
    val pickupVerificationRequired: Boolean = false,
    val pickupVerified: Boolean = false,
    val total: Double,
    val codCollectAmount: Double = 0.0,
    val mergedOrderCount: Int = 1,
    val deliveryAddress: String,
    val deliveryLatitude: Double?,
    val deliveryLongitude: Double?,
    val notes: String?,
    val createdAt: String,
    val store: RiderStore,
    val customer: RiderCustomer,
    val items: List<RiderOrderItem>
)

data class RiderProfile(
    val userId: Long,
    val riderId: Long,
    val name: String,
    val email: String?,
    val phone: String?,
    val onlineStatus: String,
    val vehicleType: String?,
    val vehiclePlate: String?,
    val accountStatus: String,
    val profilePhoto: String? = null,
    val gcashName: String? = null,
    val gcashNumber: String? = null,
    val rating: Double = 5.0,
    val ratingCount: Int = 0
)

data class RiderFinanceSummary(
    val todayEarnings: Double = 0.0,
    val weekEarnings: Double = 0.0,
    val monthEarnings: Double = 0.0,
    val totalEarnings: Double = 0.0,
    val totalDeliveries: Int = 0,
    val riderRating: Double = 5.0,
    val ratingCount: Int = 0,
    val acceptedJobs: Int = 0,
    val declinedJobs: Int = 0,
    val cancelledJobs: Int = 0,
    val acceptanceRate: Double = 0.0,
    val codCollected: Double = 0.0,
    val codRemitted: Double = 0.0,
    val codPending: Double = 0.0,
    val cashOnHand: Double = 0.0,
    val requestableRemittance: Double = 0.0,
    val codLimit: Double = 0.0,
    val fundedCodReserve: Double = 0.0,
    val codReserveGap: Double = 0.0,
    val activeCodExposure: Double = 0.0,
    val availableCodCapacity: Double = 0.0,
    val overdueCodAmount: Double = 0.0,
    val codRestricted: Boolean = false,
    val codRestrictionReason: String? = null,
    val legacyUnreconciledCod: Double = 0.0,
    val payoutAvailable: Double = 0.0,
    val payoutPaid: Double = 0.0,
    val payoutReserved: Double = 0.0,
    val minimumPayout: Double = 500.0,
    val settlementPayoutMode: Boolean = false
)

data class RiderFinanceDelivery(
    val id: Long,
    val orderNo: String,
    val vendorId: Long? = null,
    val storeName: String,
    val storeLogoUrl: String? = null,
    val deliveryFee: Double,
    val orderTotal: Double,
    val paymentMethod: String,
    val paymentStatus: String,
    val codCollected: Double,
    val deliveredAt: String
)

data class RiderRemittance(
    val id: Long,
    val amount: Double,
    val status: String,
    val riderNote: String?,
    val adminNote: String?,
    val submittedAt: String,
    val reviewedAt: String?
)

data class RiderPayout(
    val id: Long,
    val amount: Double,
    val payoutMethod: String,
    val payoutAccount: String,
    val status: String,
    val adminNote: String?,
    val requestedAt: String,
    val paidAt: String?
)

data class RiderFinanceData(
    val summary: RiderFinanceSummary,
    val deliveries: List<RiderFinanceDelivery>,
    val remittances: List<RiderRemittance>,
    val payouts: List<RiderPayout> = emptyList(),
    val gcashName: String? = null,
    val gcashNumber: String? = null
)

data class RiderPabiliJob(
    val id: Long,
    val requestNo: String,
    val status: String,
    val statusLabel: String,
    val paymentMethod: String,
    val paymentStatus: String,
    val buyFrom: String,
    val itemList: String,
    val pickupLatitude: Double,
    val pickupLongitude: Double,
    val deliveryAddress: String,
    val deliveryLatitude: Double,
    val deliveryLongitude: Double,
    val estimatedBudget: Double,
    val actualPurchaseAmount: Double?,
    val deliveryFee: Double,
    val total: Double,
    val notes: String?,
    val referenceImageUrl: String?,
    val receiptImageUrl: String?,
    val customerName: String,
    val customerPhone: String?,
    val createdAt: String,
    val updatedAt: String
)


data class RiderPharmacyJob(
    val id: Long,
    val requestNo: String,
    val status: String,
    val statusLabel: String,
    val paymentMethod: String,
    val paymentStatus: String,
    val requestedItems: String,
    val pharmacyName: String,
    val pharmacyAddress: String,
    val pharmacyLatitude: Double?,
    val pharmacyLongitude: Double?,
    val deliveryAddress: String,
    val deliveryLatitude: Double,
    val deliveryLongitude: Double,
    val quotedSubtotal: Double?,
    val deliveryFee: Double,
    val total: Double,
    val availabilityNotes: String?,
    val customerNotes: String?,
    val customerName: String,
    val customerPhone: String?,
    val createdAt: String,
    val updatedAt: String
)
