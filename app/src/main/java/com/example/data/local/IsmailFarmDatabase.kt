package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserEntity::class,
        PoultryEventEntity::class,
        EggRecordEntity::class,
        FeedStockEntity::class,
        FeedLogEntity::class,
        MedicineVaccineEntity::class,
        SaleRecordEntity::class,
        FinanceRecordEntity::class,
        FarmNotificationEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(FarmTypeConverters::class)
abstract class IsmailFarmDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun poultryDao(): PoultryDao
    abstract fun eggDao(): EggDao
    abstract fun feedDao(): FeedDao
    abstract fun medicineDao(): MedicineDao
    abstract fun salesDao(): SalesDao
    abstract fun financeDao(): FinanceDao
    abstract fun notificationDao(): NotificationDao

    companion object {
        @Volatile
        private var INSTANCE: IsmailFarmDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP INDEX IF EXISTS index_users_email")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_users_phone ON users(phone)")
            }
        }

        fun getInstance(context: Context): IsmailFarmDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    IsmailFarmDatabase::class.java,
                    "ismail_farm_manager.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
        }
    }
}
