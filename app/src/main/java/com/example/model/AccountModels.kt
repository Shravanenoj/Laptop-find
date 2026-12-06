package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserAccountProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedPriceDate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateMillis: Long = 0L,
    val dateLabel: String = "",
    val laptopId: String? = null,
    val laptopName: String? = null,
    val targetPriceInr: Long? = null,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class PreOrderStatus(val label: String) {
    RESERVED("Pre-Ordered"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String): PreOrderStatus {
            return entries.firstOrNull { it.name == raw } ?: RESERVED
        }
    }
}

@Keep
@IgnoreExtraProperties
data class LaptopPreOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val laptopId: String = "",
    val laptopName: String = "",
    val companyName: String = "",
    val storeName: String = "",
    val priceInr: Long = 0L,
    val targetDateMillis: Long = 0L,
    val targetDateLabel: String = "",
    val status: String = PreOrderStatus.RESERVED.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: PreOrderStatus
        get() = PreOrderStatus.fromRaw(status)
}

enum class AccessoryOrderStatus(val label: String) {
    PLACED("Order Placed · Direct"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String): AccessoryOrderStatus {
            return entries.firstOrNull { it.name == raw } ?: PLACED
        }
    }
}

@Keep
@IgnoreExtraProperties
data class AccessoryOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderCode: String = "",
    val itemsSummary: String = "",
    val primaryAccessoryId: String = "",
    val primaryAccessoryName: String = "",
    val primaryStoreName: String = "",
    val storeSummary: String = "",
    val itemCount: Long = 1L,
    val totalPriceInr: Long = 0L,
    val paymentMethod: String = "UPI",
    val shippingCity: String = "",
    val gstInvoiceRequested: Boolean = false,
    val buyerNote: String = "",
    val status: String = AccessoryOrderStatus.PLACED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: AccessoryOrderStatus
        get() = AccessoryOrderStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class SubmittedLaptop(
    @DocumentId val id: String = "",
    val userId: String = "",
    val catalogLaptopId: String = "",
    val laptopName: String = "",
    val brand: String = "",
    val chipModel: String = "",
    val ramGb: Long = 16L,
    val storageGb: Long = 512L,
    val estimatedPriceInr: Long = 50000L,
    val singleCoreScore: Long = 1800L,
    val multiCoreScore: Long = 7000L,
    val gpuScore: Long = 2500L,
    val aiReviewSummary: String = "",
    val upgradeVerdictText: String = "",
    val storeLinksSummary: String = "",
    val primaryStoreUrl: String = "",
    val addedToCatalog: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class AppUpgradeStatus(val label: String) {
    READY_NEXT_DAY("Ready Next Day"),
    NEEDS_REAL_COMPUTER("Needs Real Computer"),
    APPLIED("Applied");

    companion object {
        fun fromRaw(raw: String): AppUpgradeStatus {
            return entries.firstOrNull { it.name == raw } ?: READY_NEXT_DAY
        }
    }
}

@Keep
@IgnoreExtraProperties
data class AppUpgradeRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userIdea: String = "",
    val realComputerConfirmed: Boolean = false,
    val realComputerName: String = "",
    val manufacturer: String = "",
    val verificationNote: String = "",
    val nextDayPlan: String = "",
    val status: String = AppUpgradeStatus.READY_NEXT_DAY.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: AppUpgradeStatus
        get() = AppUpgradeStatus.fromRaw(status)
}

const val APP_OWNER_EMAIL = "shravanrenoj@gmail.com"

fun isVerifiedOwnerEmail(email: String?, isVerified: Boolean): Boolean =
    isVerified && email.equals(APP_OWNER_EMAIL, ignoreCase = true)

enum class OwnerMessageStatus(val label: String) {
    OPEN("Open"),
    RESOLVED("Resolved");

    companion object {
        fun fromRaw(raw: String): OwnerMessageStatus {
            return entries.firstOrNull { it.name == raw } ?: OPEN
        }
    }
}

enum class OwnerMessageSourcePage(val label: String) {
    ACCOUNT("Account Page"),
    ADD_COMPUTER("Add Computer Page"),
    PHOTO_REPORT("Photo Check Escalation");

    companion object {
        fun fromRaw(raw: String): OwnerMessageSourcePage {
            return entries.firstOrNull { it.name == raw } ?: ACCOUNT
        }
    }
}

@Keep
@IgnoreExtraProperties
data class OwnerMessage(
    @DocumentId val id: String = "",
    val senderUserId: String = "",
    val senderEmail: String = "",
    val senderName: String = "",
    val subject: String = "",
    val message: String = "",
    val itemId: String? = null,
    val itemName: String? = null,
    val sourcePage: String = OwnerMessageSourcePage.ACCOUNT.name,
    val status: String = OwnerMessageStatus.OPEN.name,
    val ownerReply: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: OwnerMessageStatus
        get() = OwnerMessageStatus.fromRaw(status)

    val parsedSourcePage: OwnerMessageSourcePage
        get() = OwnerMessageSourcePage.fromRaw(sourcePage)
}

@Keep
@IgnoreExtraProperties
data class OwnerContactSettings(
    @DocumentId val id: String = "",
    val ownerEmail: String = APP_OWNER_EMAIL,
    val personalPhone: String = "",
    val smsForwardEnabled: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

const val APP_OWNER_EMAIL = "shravanrenoj@gmail.com"

fun isVerifiedOwnerEmail(email: String?, isVerified: Boolean): Boolean =
    isVerified && email.equals(APP_OWNER_EMAIL, ignoreCase = true)

enum class OwnerMessageStatus(val label: String) {
    OPEN("Open"),
    RESOLVED("Resolved");

    companion object {
        fun fromRaw(raw: String): OwnerMessageStatus {
            return entries.firstOrNull { it.name == raw } ?: OPEN
        }
    }
}

enum class OwnerMessageSourcePage(val label: String) {
    ACCOUNT("Account Page"),
    ADD_COMPUTER("Add Computer Page"),
    PHOTO_REPORT("Photo Check Escalation");

    companion object {
        fun fromRaw(raw: String): OwnerMessageSourcePage {
            return entries.firstOrNull { it.name == raw } ?: ACCOUNT
        }
    }
}

@Keep
@IgnoreExtraProperties
data class OwnerMessage(
    @DocumentId val id: String = "",
    val senderUserId: String = "",
    val senderEmail: String = "",
    val senderName: String = "",
    val subject: String = "",
    val message: String = "",
    val itemId: String? = null,
    val itemName: String? = null,
    val sourcePage: String = OwnerMessageSourcePage.ACCOUNT.name,
    val status: String = OwnerMessageStatus.OPEN.name,
    val ownerReply: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: OwnerMessageStatus
        get() = OwnerMessageStatus.fromRaw(status)

    val parsedSourcePage: OwnerMessageSourcePage
        get() = OwnerMessageSourcePage.fromRaw(sourcePage)
}

@Keep
@IgnoreExtraProperties
data class OwnerContactSettings(
    @DocumentId val id: String = "",
    val ownerEmail: String = APP_OWNER_EMAIL,
    val personalPhone: String = "",
    val smsForwardEnabled: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
