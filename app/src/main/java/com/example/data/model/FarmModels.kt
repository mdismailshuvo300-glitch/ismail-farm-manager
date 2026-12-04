package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val ADMIN_EMAIL = "mdisnailshuvo80@gmail.com"

enum class UserRole {
    ADMIN, FARMER;

    companion object {
        fun fromRaw(raw: String?): UserRole = entries.firstOrNull { it.name == raw } ?: FARMER
    }
}

enum class BirdType {
    CHICKEN, DUCK;

    companion object {
        fun fromRaw(raw: String?): BirdType = entries.firstOrNull { it.name == raw } ?: CHICKEN
    }
}

enum class PoultryEventType {
    PURCHASE, DEATH_LOSS, SALE;

    companion object {
        fun fromRaw(raw: String?): PoultryEventType = entries.firstOrNull { it.name == raw } ?: PURCHASE
    }
}

enum class FeedActionType {
    PURCHASE, USAGE;

    companion object {
        fun fromRaw(raw: String?): FeedActionType = entries.firstOrNull { it.name == raw } ?: PURCHASE
    }
}

enum class MedicineRecordType {
    PURCHASE, VACCINATION, TREATMENT;

    companion object {
        fun fromRaw(raw: String?): MedicineRecordType = entries.firstOrNull { it.name == raw } ?: PURCHASE
    }
}

enum class SaleItemType {
    CHICKEN_EGG, DUCK_EGG, CHICKEN, DUCK;

    companion object {
        fun fromRaw(raw: String?): SaleItemType = entries.firstOrNull { it.name == raw } ?: CHICKEN_EGG
    }
}

enum class ExpenseCategory {
    FEED, MEDICINE, SALARY, POULTRY_PURCHASE, OTHER;

    companion object {
        fun fromRaw(raw: String?): ExpenseCategory = entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class NotificationType {
    EGG_REMINDER, LOW_FEED, MEDICINE, VACCINATION, DUE_PAYMENT;

    companion object {
        fun fromRaw(raw: String?): NotificationType = entries.firstOrNull { it.name == raw } ?: EGG_REMINDER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val farmName: String = "ইসরাত পোল্ট্রি ফার্ম",
    val farmLogoPath: String? = null,
    val role: String = UserRole.FARMER.name,
    val active: Boolean = true,
    val summaryTotalChickens: Int = 0,
    val summaryTotalDucks: Int = 0,
    val summaryTotalSalesBdt: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class PoultryEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val birdType: String = BirdType.CHICKEN.name,
    val eventType: String = PoultryEventType.PURCHASE.name,
    val quantity: Int = 0,
    val unitCost: Double = 0.0,
    val totalAmount: Double = 0.0,
    val breedOrBatch: String = "",
    val notes: String = "",
    val eventTimestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedBirdType: BirdType get() = BirdType.fromRaw(birdType)
    val parsedEventType: PoultryEventType get() = PoultryEventType.fromRaw(eventType)
}

@Keep
@IgnoreExtraProperties
data class EggRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val birdType: String = BirdType.CHICKEN.name,
    val goodCount: Int = 0,
    val damagedCount: Int = 0,
    val notes: String = "",
    val eventTimestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedBirdType: BirdType get() = BirdType.fromRaw(birdType)
    val totalCount: Int get() = goodCount + damagedCount
}

@Keep
@IgnoreExtraProperties
data class FeedStock(
    @DocumentId val id: String = "",
    val userId: String = "",
    val feedName: String = "",
    val remainingKg: Double = 0.0,
    val lastPricePerKg: Double = 0.0,
    val eventTimestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FeedLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val feedStockId: String = "",
    val feedName: String = "",
    val actionType: String = FeedActionType.PURCHASE.name,
    val quantityKg: Double = 0.0,
    val unitPrice: Double = 0.0,
    val totalCost: Double = 0.0,
    val birdType: String = BirdType.CHICKEN.name,
    val supplierOrNotes: String = "",
    val eventTimestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedActionType: FeedActionType get() = FeedActionType.fromRaw(actionType)
    val parsedBirdType: BirdType get() = BirdType.fromRaw(birdType)
}

@Keep
@IgnoreExtraProperties
data class MedicineVaccine(
    @DocumentId val id: String = "",
    val userId: String = "",
    val recordType: String = MedicineRecordType.PURCHASE.name,
    val name: String = "",
    val targetBirdType: String = BirdType.CHICKEN.name,
    val cost: Double = 0.0,
    val scheduledDateMs: Long? = null,
    val completed: Boolean = false,
    val dosageOrNotes: String = "",
    val eventTimestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRecordType: MedicineRecordType get() = MedicineRecordType.fromRaw(recordType)
    val parsedTargetBirdType: BirdType get() = BirdType.fromRaw(targetBirdType)
}

@Keep
@IgnoreExtraProperties
data class SaleRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemType: String = SaleItemType.CHICKEN_EGG.name,
    val customerName: String = "",
    val customerPhone: String = "",
    val quantity: Int = 0,
    val unitPrice: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val dueAmount: Double = 0.0,
    val notes: String = "",
    val eventTimestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedItemType: SaleItemType get() = SaleItemType.fromRaw(itemType)
}

@Keep
@IgnoreExtraProperties
data class FinanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val income: Boolean = false,
    val category: String = ExpenseCategory.OTHER.name,
    val title: String = "",
    val amount: Double = 0.0,
    val notes: String = "",
    val eventTimestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: ExpenseCategory get() = ExpenseCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class FarmNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = NotificationType.EGG_REMINDER.name,
    val title: String = "",
    val message: String = "",
    val read: Boolean = false,
    val eventTimestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: NotificationType get() = NotificationType.fromRaw(type)
}
