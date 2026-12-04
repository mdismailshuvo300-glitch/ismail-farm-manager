package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BirdType
import com.example.data.local.ExpenseCategory
import com.example.data.local.IsmailFarmDatabase
import com.example.data.local.PoultryEventType
import com.example.data.local.SaleItemType
import com.example.data.local.UserRole
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.AuthResult
import com.example.data.repository.FarmRepository
import com.example.security.PasswordHasher
import com.example.util.BackupAndExportManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FarmManagerUnitTest {

    private lateinit var context: Context
    private lateinit var db: IsmailFarmDatabase
    private lateinit var prefs: UserPreferencesRepository
    private lateinit var authRepo: AuthRepository
    private lateinit var farmRepo: FarmRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, IsmailFarmDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = UserPreferencesRepository(context)
        authRepo = AuthRepository(db, prefs)
        farmRepo = FarmRepository(db)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun passwordHasher_verifiesCorrectAndRejectsWrong() {
        val salt = PasswordHasher.generateSalt()
        val hash = PasswordHasher.hashSecret("FarmPass123", salt)
        assertTrue(PasswordHasher.verifySecret("FarmPass123", salt, hash))
        assertFalse(PasswordHasher.verifySecret("WrongPass", salt, hash))
    }

    @Test
    fun auth_multiUserIsolation_andPasswordReset() = runTest {
        val reg1 = authRepo.registerUser(
            "Ismail", "ismail@farm.com", "01711000000", "Ismail Poultry",
            "secret1", "secret1", "District?", "Bogura"
        )
        assertTrue(reg1 is AuthResult.Success)
        val admin = (reg1 as AuthResult.Success).user
        assertEquals(UserRole.ADMIN, admin.role)

        val reg2 = authRepo.registerUser(
            "Karim", "karim@farm.com", "01811000000", "Karim Ducks",
            "secret2", "secret2", "City?", "Sylhet"
        )
        assertTrue(reg2 is AuthResult.Success)
        val farmer = (reg2 as AuthResult.Success).user
        assertEquals(UserRole.FARMER, farmer.role)

        // Add chicken only to admin
        farmRepo.addPoultryEvent(admin.id, BirdType.CHICKEN, PoultryEventType.PURCHASE, 100, 120.0, "Sonali", "")
        // Add duck only to farmer
        farmRepo.addPoultryEvent(farmer.id, BirdType.DUCK, PoultryEventType.PURCHASE, 50, 150.0, "Khaki", "")

        assertEquals(1, farmRepo.observePoultryEvents(admin.id).first().size)
        assertEquals(BirdType.CHICKEN, farmRepo.observePoultryEvents(admin.id).first().first().birdType)
        assertEquals(1, farmRepo.observePoultryEvents(farmer.id).first().size)
        assertEquals(BirdType.DUCK, farmRepo.observePoultryEvents(farmer.id).first().first().birdType)

        // Password reset via security question
        val reset = authRepo.resetPasswordWithSecurityAnswer("karim@farm.com", "Sylhet", "newPass2", "newPass2")
        assertTrue(reset is AuthResult.Success)
        val loginRes = authRepo.login("karim@farm.com", "newPass2")
        assertTrue(loginRes is AuthResult.Success)
    }

    @Test
    fun auth_phoneOnlyLogin_createsAndReusesIsolatedAccounts() = runTest {
        val first = authRepo.loginOrCreateWithPhone("01712 345-678")
        assertTrue(first is AuthResult.Success)
        val user1 = (first as AuthResult.Success).user
        assertEquals("01712345678", user1.phone)
        assertEquals(UserRole.ADMIN, user1.role)

        val second = authRepo.loginOrCreateWithPhone("01812345678")
        assertTrue(second is AuthResult.Success)
        val user2 = (second as AuthResult.Success).user
        assertEquals(UserRole.FARMER, user2.role)

        // Logging in again with first phone returns the exact same user1
        val relogin = authRepo.loginOrCreateWithPhone("01712345678")
        assertTrue(relogin is AuthResult.Success)
        assertEquals(user1.id, (relogin as AuthResult.Success).user.id)

        // Short invalid phone rejected
        val invalid = authRepo.loginOrCreateWithPhone("123")
        assertTrue(invalid is AuthResult.Error)
    }

    @Test
    fun farmCalculations_andBackupRestoreWork() = runTest {
        val reg = authRepo.registerUser(
            "Ismail", "test@farm.com", "01711111111", "Green Gold Farm",
            "pass123", "pass123", "Pet?", "Duck"
        ) as AuthResult.Success
        val uid = reg.user.id

        // Buy 200 chickens @ 100 BDT = 20,000 expense; 10 die; sell 40 @ 250 BDT = 10,000 (7,000 paid, 3,000 due)
        farmRepo.addPoultryEvent(uid, BirdType.CHICKEN, PoultryEventType.PURCHASE, 200, 100.0, "Layer", "")
        farmRepo.addPoultryEvent(uid, BirdType.CHICKEN, PoultryEventType.DEATH_LOSS, 10, 0.0, "", "Heat")
        farmRepo.addSale(uid, SaleItemType.CHICKEN, "Rahim", "01900000000", 40, 250.0, 7000.0, "")

        // Feed buy 50 kg @ 60 BDT = 3,000 expense, use 12 kg -> 38 kg left
        farmRepo.buyFeed(uid, "Layer Mash", 50.0, 60.0, "Agro Feed")
        val stockId = farmRepo.observeFeedStocks(uid).first().first().id
        farmRepo.useFeed(uid, stockId, 12.0, BirdType.CHICKEN, "Morning")

        // Eggs: 120 chicken (5 damaged), 40 duck
        farmRepo.addEggRecord(uid, BirdType.CHICKEN, 115, 5, "")
        farmRepo.addEggRecord(uid, BirdType.DUCK, 40, 0, "")

        // Salary expense 2,000
        farmRepo.addFinanceRecord(uid, false, ExpenseCategory.SALARY, "Worker", 2000.0, "")

        val stocks = farmRepo.observeFeedStocks(uid).first()
        assertEquals(38.0, stocks.first().remainingKg, 0.01)

        val sales = farmRepo.observeSales(uid).first()
        assertEquals(3000.0, sales.first().dueAmount, 0.01)
        farmRepo.collectSaleDuePayment(uid, sales.first().id, 3000.0)
        assertEquals(0.0, farmRepo.observeSales(uid).first().first().dueAmount, 0.01)

        // Backup and restore roundtrip
        val json = BackupAndExportManager.buildUserBackupJson(uid, "Green Gold Farm", db)
        farmRepo.clearAllFarmData(uid)
        assertTrue(farmRepo.observeSales(uid).first().isEmpty())
        val restored = BackupAndExportManager.restoreUserBackupJson(uid, json, db)
        assertTrue(restored.isSuccess)
        assertEquals(1, farmRepo.observeSales(uid).first().size)
        assertEquals(2, farmRepo.observeEggRecords(uid).first().size)
    }
}
