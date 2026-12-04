package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users ORDER BY createdAt ASC")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    fun observeUserById(userId: Long): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getUserById(userId: Long): UserEntity?

    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE phone = :phone LIMIT 1")
    suspend fun getUserByPhone(phone: String): UserEntity?

    @Query("SELECT COUNT(*) FROM users")
    suspend fun getUserCount(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: UserEntity): Long

    @Update
    suspend fun updateUser(user: UserEntity)

    @Query("DELETE FROM users WHERE id = :userId")
    suspend fun deleteUserById(userId: Long)
}

@Dao
interface PoultryDao {
    @Query("SELECT * FROM poultry_events WHERE ownerUserId = :userId ORDER BY timestamp DESC")
    fun observeEvents(userId: Long): Flow<List<PoultryEventEntity>>

    @Query("SELECT * FROM poultry_events WHERE ownerUserId = :userId ORDER BY timestamp DESC")
    suspend fun getEventsOnce(userId: Long): List<PoultryEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: PoultryEventEntity): Long

    @Query("DELETE FROM poultry_events WHERE id = :id AND ownerUserId = :userId")
    suspend fun deleteEvent(id: Long, userId: Long)

    @Query("DELETE FROM poultry_events WHERE ownerUserId = :userId")
    suspend fun deleteAllForUser(userId: Long)

    @Query("UPDATE poultry_events SET syncStatus = :status WHERE ownerUserId = :userId")
    suspend fun updateSyncStatus(userId: Long, status: SyncStatus)
}

@Dao
interface EggDao {
    @Query("SELECT * FROM egg_records WHERE ownerUserId = :userId ORDER BY timestamp DESC")
    fun observeEggRecords(userId: Long): Flow<List<EggRecordEntity>>

    @Query("SELECT * FROM egg_records WHERE ownerUserId = :userId ORDER BY timestamp DESC")
    suspend fun getEggRecordsOnce(userId: Long): List<EggRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEggRecord(record: EggRecordEntity): Long

    @Query("DELETE FROM egg_records WHERE id = :id AND ownerUserId = :userId")
    suspend fun deleteEggRecord(id: Long, userId: Long)

    @Query("DELETE FROM egg_records WHERE ownerUserId = :userId")
    suspend fun deleteAllForUser(userId: Long)

    @Query("UPDATE egg_records SET syncStatus = :status WHERE ownerUserId = :userId")
    suspend fun updateSyncStatus(userId: Long, status: SyncStatus)
}

@Dao
interface FeedDao {
    @Query("SELECT * FROM feed_stocks WHERE ownerUserId = :userId ORDER BY feedName ASC")
    fun observeStocks(userId: Long): Flow<List<FeedStockEntity>>

    @Query("SELECT * FROM feed_stocks WHERE ownerUserId = :userId ORDER BY feedName ASC")
    suspend fun getStocksOnce(userId: Long): List<FeedStockEntity>

    @Query("SELECT * FROM feed_stocks WHERE ownerUserId = :userId AND LOWER(feedName) = LOWER(:name) LIMIT 1")
    suspend fun findStockByName(userId: Long, name: String): FeedStockEntity?

    @Query("SELECT * FROM feed_stocks WHERE id = :stockId AND ownerUserId = :userId LIMIT 1")
    suspend fun findStockById(stockId: Long, userId: Long): FeedStockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStock(stock: FeedStockEntity): Long

    @Query("SELECT * FROM feed_logs WHERE ownerUserId = :userId ORDER BY timestamp DESC")
    fun observeFeedLogs(userId: Long): Flow<List<FeedLogEntity>>

    @Query("SELECT * FROM feed_logs WHERE ownerUserId = :userId ORDER BY timestamp DESC")
    suspend fun getFeedLogsOnce(userId: Long): List<FeedLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFeedLog(log: FeedLogEntity): Long

    @Query("DELETE FROM feed_stocks WHERE ownerUserId = :userId")
    suspend fun deleteAllStocksForUser(userId: Long)

    @Query("DELETE FROM feed_logs WHERE ownerUserId = :userId")
    suspend fun deleteAllLogsForUser(userId: Long)

    @Query("UPDATE feed_stocks SET syncStatus = :status WHERE ownerUserId = :userId")
    suspend fun updateStockSyncStatus(userId: Long, status: SyncStatus)

    @Query("UPDATE feed_logs SET syncStatus = :status WHERE ownerUserId = :userId")
    suspend fun updateLogSyncStatus(userId: Long, status: SyncStatus)
}

@Dao
interface MedicineDao {
    @Query("SELECT * FROM medicine_vaccines WHERE ownerUserId = :userId ORDER BY timestamp DESC")
    fun observeRecords(userId: Long): Flow<List<MedicineVaccineEntity>>

    @Query("SELECT * FROM medicine_vaccines WHERE ownerUserId = :userId ORDER BY timestamp DESC")
    suspend fun getRecordsOnce(userId: Long): List<MedicineVaccineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: MedicineVaccineEntity): Long

    @Query("UPDATE medicine_vaccines SET isCompleted = :completed WHERE id = :id AND ownerUserId = :userId")
    suspend fun setCompleted(id: Long, userId: Long, completed: Boolean)

    @Query("DELETE FROM medicine_vaccines WHERE id = :id AND ownerUserId = :userId")
    suspend fun deleteRecord(id: Long, userId: Long)

    @Query("DELETE FROM medicine_vaccines WHERE ownerUserId = :userId")
    suspend fun deleteAllForUser(userId: Long)

    @Query("UPDATE medicine_vaccines SET syncStatus = :status WHERE ownerUserId = :userId")
    suspend fun updateSyncStatus(userId: Long, status: SyncStatus)
}

@Dao
interface SalesDao {
    @Query("SELECT * FROM sales_records WHERE ownerUserId = :userId ORDER BY timestamp DESC")
    fun observeSales(userId: Long): Flow<List<SaleRecordEntity>>

    @Query("SELECT * FROM sales_records WHERE ownerUserId = :userId ORDER BY timestamp DESC")
    suspend fun getSalesOnce(userId: Long): List<SaleRecordEntity>

    @Query("SELECT * FROM sales_records WHERE id = :saleId AND ownerUserId = :userId LIMIT 1")
    suspend fun getSaleById(saleId: Long, userId: Long): SaleRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSale(sale: SaleRecordEntity): Long

    @Update
    suspend fun updateSale(sale: SaleRecordEntity)

    @Query("DELETE FROM sales_records WHERE id = :id AND ownerUserId = :userId")
    suspend fun deleteSale(id: Long, userId: Long)

    @Query("DELETE FROM sales_records WHERE ownerUserId = :userId")
    suspend fun deleteAllForUser(userId: Long)

    @Query("UPDATE sales_records SET syncStatus = :status WHERE ownerUserId = :userId")
    suspend fun updateSyncStatus(userId: Long, status: SyncStatus)
}

@Dao
interface FinanceDao {
    @Query("SELECT * FROM finance_records WHERE ownerUserId = :userId ORDER BY timestamp DESC")
    fun observeFinance(userId: Long): Flow<List<FinanceRecordEntity>>

    @Query("SELECT * FROM finance_records WHERE ownerUserId = :userId ORDER BY timestamp DESC")
    suspend fun getFinanceOnce(userId: Long): List<FinanceRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFinance(record: FinanceRecordEntity): Long

    @Query("DELETE FROM finance_records WHERE id = :id AND ownerUserId = :userId")
    suspend fun deleteFinance(id: Long, userId: Long)

    @Query("DELETE FROM finance_records WHERE ownerUserId = :userId")
    suspend fun deleteAllForUser(userId: Long)

    @Query("UPDATE finance_records SET syncStatus = :status WHERE ownerUserId = :userId")
    suspend fun updateSyncStatus(userId: Long, status: SyncStatus)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM farm_notifications WHERE ownerUserId = :userId ORDER BY timestamp DESC")
    fun observeNotifications(userId: Long): Flow<List<FarmNotificationEntity>>

    @Query("SELECT * FROM farm_notifications WHERE ownerUserId = :userId ORDER BY timestamp DESC")
    suspend fun getNotificationsOnce(userId: Long): List<FarmNotificationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: FarmNotificationEntity): Long

    @Query("UPDATE farm_notifications SET isRead = 1 WHERE ownerUserId = :userId")
    suspend fun markAllRead(userId: Long)

    @Query("UPDATE farm_notifications SET isRead = 1 WHERE id = :id AND ownerUserId = :userId")
    suspend fun markRead(id: Long, userId: Long)

    @Query("DELETE FROM farm_notifications WHERE ownerUserId = :userId")
    suspend fun deleteAllForUser(userId: Long)
}
