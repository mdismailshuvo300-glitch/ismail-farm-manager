package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

enum class UserRole { ADMIN, FARMER }
enum class BirdType { CHICKEN, DUCK }
enum class PoultryEventType { PURCHASE, DEATH_LOSS, SALE }
enum class FeedActionType { PURCHASE, USAGE }
enum class MedicineRecordType { PURCHASE, VACCINATION, TREATMENT }
enum class SaleItemType { CHICKEN_EGG, DUCK_EGG, CHICKEN, DUCK }
enum class ExpenseCategory { FEED, MEDICINE, SALARY, POULTRY_PURCHASE, OTHER }
enum class NotificationType { EGG_REMINDER, LOW_FEED, MEDICINE, VACCINATION, DUE_PAYMENT }
enum class SyncStatus { PENDING_SYNC, LOCAL_SNAPSHOT_SAVED }

class FarmTypeConverters {
    @TypeConverter fun fromUserRole(v: UserRole): String = v.name
    @TypeConverter fun toUserRole(v: String): UserRole = UserRole.entries.firstOrNull { it.name == v } ?: UserRole.FARMER

    @TypeConverter fun fromBirdType(v: BirdType): String = v.name
    @TypeConverter fun toBirdType(v: String): BirdType = BirdType.entries.firstOrNull { it.name == v } ?: BirdType.CHICKEN

    @TypeConverter fun fromPoultryEventType(v: PoultryEventType): String = v.name
    @TypeConverter fun toPoultryEventType(v: String): PoultryEventType = PoultryEventType.entries.firstOrNull { it.name == v } ?: PoultryEventType.PURCHASE

    @TypeConverter fun fromFeedActionType(v: FeedActionType): String = v.name
    @TypeConverter fun toFeedActionType(v: String): FeedActionType = FeedActionType.entries.firstOrNull { it.name == v } ?: FeedActionType.PURCHASE

    @TypeConverter fun fromMedicineRecordType(v: MedicineRecordType): String = v.name
    @TypeConverter fun toMedicineRecordType(v: String): MedicineRecordType = MedicineRecordType.entries.firstOrNull { it.name == v } ?: MedicineRecordType.PURCHASE

    @TypeConverter fun fromSaleItemType(v: SaleItemType): String = v.name
    @TypeConverter fun toSaleItemType(v: String): SaleItemType = SaleItemType.entries.firstOrNull { it.name == v } ?: SaleItemType.CHICKEN_EGG

    @TypeConverter fun fromExpenseCategory(v: ExpenseCategory): String = v.name
    @TypeConverter fun toExpenseCategory(v: String): ExpenseCategory = ExpenseCategory.entries.firstOrNull { it.name == v } ?: ExpenseCategory.OTHER

    @TypeConverter fun fromNotificationType(v: NotificationType): String = v.name
    @TypeConverter fun toNotificationType(v: String): NotificationType = NotificationType.entries.firstOrNull { it.name == v } ?: NotificationType.EGG_REMINDER

    @TypeConverter fun fromSyncStatus(v: SyncStatus): String = v.name
    @TypeConverter fun toSyncStatus(v: String): SyncStatus = SyncStatus.entries.firstOrNull { it.name == v } ?: SyncStatus.PENDING_SYNC
}

@Entity(
    tableName = "users",
    indices = [Index(value = ["phone"], unique = true)]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fullName: String,
    val email: String = "",
    val phone: String,
    val farmName: String,
    val farmLogoPath: String? = null,
    val passwordHash: String = "",
    val passwordSalt: String = "",
    val securityQuestion: String = "",
    val securityAnswerHash: String = "",
    val role: UserRole = UserRole.FARMER,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "poultry_events",
    indices = [Index(value = ["ownerUserId"])]
)
data class PoultryEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerUserId: Long,
    val birdType: BirdType,
    val eventType: PoultryEventType,
    val quantity: Int,
    val unitCost: Double = 0.0,
    val totalAmount: Double = 0.0,
    val breedOrBatch: String = "",
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
)

@Entity(
    tableName = "egg_records",
    indices = [Index(value = ["ownerUserId"])]
)
data class EggRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerUserId: Long,
    val birdType: BirdType,
    val goodCount: Int,
    val damagedCount: Int,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
) {
    val totalCount: Int get() = goodCount + damagedCount
}

@Entity(
    tableName = "feed_stocks",
    indices = [Index(value = ["ownerUserId"])]
)
data class FeedStockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerUserId: Long,
    val feedName: String,
    val remainingKg: Double,
    val lastPricePerKg: Double = 0.0,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
)

@Entity(
    tableName = "feed_logs",
    indices = [Index(value = ["ownerUserId"])]
)
data class FeedLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerUserId: Long,
    val feedStockId: Long,
    val feedName: String,
    val actionType: FeedActionType,
    val quantityKg: Double,
    val unitPrice: Double = 0.0,
    val totalCost: Double = 0.0,
    val birdType: BirdType = BirdType.CHICKEN,
    val supplierOrNotes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
)

@Entity(
    tableName = "medicine_vaccines",
    indices = [Index(value = ["ownerUserId"])]
)
data class MedicineVaccineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerUserId: Long,
    val recordType: MedicineRecordType,
    val name: String,
    val targetBirdType: BirdType = BirdType.CHICKEN,
    val cost: Double = 0.0,
    val scheduledDate: Long? = null,
    val isCompleted: Boolean = false,
    val dosageOrNotes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
)

@Entity(
    tableName = "sales_records",
    indices = [Index(value = ["ownerUserId"])]
)
data class SaleRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerUserId: Long,
    val itemType: SaleItemType,
    val customerName: String,
    val customerPhone: String,
    val quantity: Int,
    val unitPrice: Double,
    val totalAmount: Double,
    val paidAmount: Double,
    val dueAmount: Double,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
)

@Entity(
    tableName = "finance_records",
    indices = [Index(value = ["ownerUserId"])]
)
data class FinanceRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerUserId: Long,
    val isIncome: Boolean,
    val category: ExpenseCategory,
    val title: String,
    val amount: Double,
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
)

@Entity(
    tableName = "farm_notifications",
    indices = [Index(value = ["ownerUserId"])]
)
data class FarmNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerUserId: Long,
    val type: NotificationType,
    val title: String,
    val message: String,
    val isRead: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
