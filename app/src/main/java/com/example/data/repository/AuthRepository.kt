package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.IsmailFarmDatabase
import com.example.data.local.UserEntity
import com.example.data.local.UserRole
import com.example.data.preferences.UserPreferencesRepository
import com.example.security.PasswordHasher
import kotlinx.coroutines.flow.Flow

data class AdminUserSummary(
    val user: UserEntity,
    val totalChickens: Int,
    val totalDucks: Int,
    val totalSalesBdt: Double
)

sealed interface AuthResult {
    data class Success(val user: UserEntity) : AuthResult
    data class Error(val reason: AuthErrorReason) : AuthResult
}

enum class AuthErrorReason {
    FIELDS_REQUIRED,
    EMAIL_EXISTS,
    PASSWORD_MISMATCH,
    INVALID_CREDENTIALS,
    ACCOUNT_DISABLED,
    ACCOUNT_NOT_FOUND,
    WRONG_SECURITY_ANSWER,
    WRONG_CURRENT_PASSWORD,
    INVALID_PHONE
}

class AuthRepository(
    private val db: IsmailFarmDatabase,
    private val prefs: UserPreferencesRepository
) {
    private val userDao = db.userDao()

    fun observeUser(userId: Long): Flow<UserEntity?> = userDao.observeUserById(userId)

    fun observeAllUsers(): Flow<List<UserEntity>> = userDao.observeAllUsers()

    private fun normalizePhone(raw: String): String =
        raw.trim().replace(Regex("[\\s\\-()]"), "")

    suspend fun loginOrCreateWithPhone(rawPhone: String): AuthResult {
        val cleanPhone = normalizePhone(rawPhone)
        if (cleanPhone.length < 6 || !cleanPhone.any { it.isDigit() }) {
            return AuthResult.Error(AuthErrorReason.INVALID_PHONE)
        }
        val existing = userDao.getUserByPhone(cleanPhone)
        if (existing != null) {
            if (!existing.isActive) {
                return AuthResult.Error(AuthErrorReason.ACCOUNT_DISABLED)
            }
            prefs.setLoggedInUserId(existing.id)
            return AuthResult.Success(existing)
        }

        val role = if (userDao.getUserCount() == 0) UserRole.ADMIN else UserRole.FARMER
        val newUser = UserEntity(
            fullName = cleanPhone,
            email = "",
            phone = cleanPhone,
            farmName = "ইসমাইল পোল্ট্রি ফার্ম",
            role = role,
            isActive = true
        )
        val insertedId = userDao.insertUser(newUser)
        val savedUser = newUser.copy(id = insertedId)
        prefs.setLoggedInUserId(insertedId)
        return AuthResult.Success(savedUser)
    }

    suspend fun registerWithPhone(
        fullName: String,
        rawPhone: String,
        farmName: String
    ): AuthResult {
        val cleanName = fullName.trim()
        val cleanPhone = normalizePhone(rawPhone)
        val cleanFarm = farmName.trim()
        if (cleanPhone.length < 6 || !cleanPhone.any { it.isDigit() }) {
            return AuthResult.Error(AuthErrorReason.INVALID_PHONE)
        }
        val existing = userDao.getUserByPhone(cleanPhone)
        if (existing != null) {
            if (!existing.isActive) {
                return AuthResult.Error(AuthErrorReason.ACCOUNT_DISABLED)
            }
            prefs.setLoggedInUserId(existing.id)
            return AuthResult.Success(existing)
        }
        val role = if (userDao.getUserCount() == 0) UserRole.ADMIN else UserRole.FARMER
        val newUser = UserEntity(
            fullName = cleanName.ifBlank { cleanPhone },
            email = "",
            phone = cleanPhone,
            farmName = cleanFarm.ifBlank { "ইসমাইল পোল্ট্রি ফার্ম" },
            role = role,
            isActive = true
        )
        val insertedId = userDao.insertUser(newUser)
        val savedUser = newUser.copy(id = insertedId)
        prefs.setLoggedInUserId(insertedId)
        return AuthResult.Success(savedUser)
    }

    suspend fun registerUser(
        fullName: String,
        email: String,
        phone: String,
        farmName: String,
        password: String,
        confirmPassword: String,
        securityQuestion: String,
        securityAnswer: String
    ): AuthResult {
        val cleanName = fullName.trim()
        val cleanEmail = email.trim().lowercase()
        val cleanPhone = normalizePhone(phone)
        val cleanFarm = farmName.trim()
        val cleanQuestion = securityQuestion.trim()
        val cleanAnswer = securityAnswer.trim().lowercase()

        if (cleanName.isBlank() || cleanEmail.isBlank() || cleanPhone.isBlank() ||
            cleanFarm.isBlank() || password.isBlank() || cleanQuestion.isBlank() || cleanAnswer.isBlank()
        ) {
            return AuthResult.Error(AuthErrorReason.FIELDS_REQUIRED)
        }
        if (password != confirmPassword) {
            return AuthResult.Error(AuthErrorReason.PASSWORD_MISMATCH)
        }
        if (userDao.getUserByEmail(cleanEmail) != null || userDao.getUserByPhone(cleanPhone) != null) {
            return AuthResult.Error(AuthErrorReason.EMAIL_EXISTS)
        }

        val salt = PasswordHasher.generateSalt()
        val passwordHash = PasswordHasher.hashSecret(password, salt)
        val answerSalt = PasswordHasher.generateSalt()
        val answerHash = "$answerSalt:${PasswordHasher.hashSecret(cleanAnswer, answerSalt)}"

        // First registered user becomes Farm Admin automatically
        val role = if (userDao.getUserCount() == 0) UserRole.ADMIN else UserRole.FARMER

        val newUser = UserEntity(
            fullName = cleanName,
            email = cleanEmail,
            phone = cleanPhone,
            farmName = cleanFarm,
            passwordHash = passwordHash,
            passwordSalt = salt,
            securityQuestion = cleanQuestion,
            securityAnswerHash = answerHash,
            role = role,
            isActive = true
        )
        val insertedId = userDao.insertUser(newUser)
        val savedUser = newUser.copy(id = insertedId)
        prefs.setLoggedInUserId(insertedId)
        return AuthResult.Success(savedUser)
    }

    suspend fun login(email: String, password: String): AuthResult {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || password.isBlank()) {
            return AuthResult.Error(AuthErrorReason.FIELDS_REQUIRED)
        }
        val user = userDao.getUserByEmail(cleanEmail)
            ?: return AuthResult.Error(AuthErrorReason.INVALID_CREDENTIALS)

        if (!PasswordHasher.verifySecret(password, user.passwordSalt, user.passwordHash)) {
            return AuthResult.Error(AuthErrorReason.INVALID_CREDENTIALS)
        }
        if (!user.isActive) {
            return AuthResult.Error(AuthErrorReason.ACCOUNT_DISABLED)
        }

        prefs.setLoggedInUserId(user.id)
        return AuthResult.Success(user)
    }

    suspend fun getSecurityQuestion(email: String): Result<String> {
        val cleanEmail = email.trim().lowercase()
        val user = userDao.getUserByEmail(cleanEmail)
            ?: return Result.failure(IllegalStateException("NOT_FOUND"))
        return Result.success(user.securityQuestion)
    }

    suspend fun resetPasswordWithSecurityAnswer(
        email: String,
        answer: String,
        newPassword: String,
        confirmPassword: String
    ): AuthResult {
        val cleanEmail = email.trim().lowercase()
        val cleanAnswer = answer.trim().lowercase()
        if (cleanEmail.isBlank() || cleanAnswer.isBlank() || newPassword.isBlank()) {
            return AuthResult.Error(AuthErrorReason.FIELDS_REQUIRED)
        }
        if (newPassword != confirmPassword) {
            return AuthResult.Error(AuthErrorReason.PASSWORD_MISMATCH)
        }
        val user = userDao.getUserByEmail(cleanEmail)
            ?: return AuthResult.Error(AuthErrorReason.ACCOUNT_NOT_FOUND)

        val parts = user.securityAnswerHash.split(":", limit = 2)
        val answerValid = if (parts.size == 2) {
            PasswordHasher.verifySecret(cleanAnswer, parts[0], parts[1])
        } else {
            PasswordHasher.verifySecret(cleanAnswer, user.passwordSalt, user.securityAnswerHash)
        }
        if (!answerValid) {
            return AuthResult.Error(AuthErrorReason.WRONG_SECURITY_ANSWER)
        }

        val newSalt = PasswordHasher.generateSalt()
        val newHash = PasswordHasher.hashSecret(newPassword, newSalt)
        val newAnswerSalt = PasswordHasher.generateSalt()
        val newAnswerHash = "$newAnswerSalt:${PasswordHasher.hashSecret(cleanAnswer, newAnswerSalt)}"
        val updated = user.copy(
            passwordSalt = newSalt,
            passwordHash = newHash,
            securityAnswerHash = newAnswerHash
        )
        userDao.updateUser(updated)
        return AuthResult.Success(updated)
    }

    suspend fun changePassword(
        userId: Long,
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ): AuthResult {
        if (currentPassword.isBlank() || newPassword.isBlank()) {
            return AuthResult.Error(AuthErrorReason.FIELDS_REQUIRED)
        }
        if (newPassword != confirmPassword) {
            return AuthResult.Error(AuthErrorReason.PASSWORD_MISMATCH)
        }
        val user = userDao.getUserById(userId)
            ?: return AuthResult.Error(AuthErrorReason.ACCOUNT_NOT_FOUND)
        if (!PasswordHasher.verifySecret(currentPassword, user.passwordSalt, user.passwordHash)) {
            return AuthResult.Error(AuthErrorReason.WRONG_CURRENT_PASSWORD)
        }
        val newSalt = PasswordHasher.generateSalt()
        val newHash = PasswordHasher.hashSecret(newPassword, newSalt)
        // Re-hash security answer isn't needed if we keep answer or note: security answer used old salt,
        // so keep a dedicated answer or leave answer note! Wait: we used same salt for answerHash!
        // Let's keep passwordSalt ONLY or store securityAnswer intact? Wait: if we change passwordSalt,
        // securityAnswerHash hashed with old salt wouldn't verify! GOOD CATCH!
        // Let's fix that cleanly: either keep securityAnswer separate OR require securityAnswer or don't break answer!
        // Wait: better yet, let's verify if we can keep `passwordSalt` only for password or encode `salt:hash` inside `securityAnswerHash`!
        // Let's store `salt:hash` or keep `passwordSalt` unchanged? No, storing `salt$hash` in `securityAnswerHash` makes them 100% independent!
        return updatePasswordPreservingAnswer(user, newPassword)
    }

    private suspend fun updatePasswordPreservingAnswer(user: UserEntity, newPassword: String): AuthResult {
        val newSalt = PasswordHasher.generateSalt()
        val newHash = PasswordHasher.hashSecret(newPassword, newSalt)
        // Note: In registerUser/resetPassword, we'll encode securityAnswerHash as "$answerSalt:$answerDigest"
        val updated = user.copy(
            passwordSalt = newSalt,
            passwordHash = newHash
        )
        userDao.updateUser(updated)
        return AuthResult.Success(updated)
    }

    suspend fun updateProfile(
        userId: Long,
        fullName: String,
        phone: String,
        farmName: String,
        farmLogoPath: String?
    ): UserEntity? {
        val existing = userDao.getUserById(userId) ?: return null
        val updated = existing.copy(
            fullName = fullName.trim().ifBlank { existing.fullName },
            phone = phone.trim().ifBlank { existing.phone },
            farmName = farmName.trim().ifBlank { existing.farmName },
            farmLogoPath = farmLogoPath
        )
        userDao.updateUser(updated)
        return updated
    }

    suspend fun logout() {
        prefs.setLoggedInUserId(null)
    }

    // Admin actions
    suspend fun toggleUserActive(adminUserId: Long, targetUserId: Long): Boolean {
        val admin = userDao.getUserById(adminUserId) ?: return false
        if (admin.role != UserRole.ADMIN || adminUserId == targetUserId) return false
        val target = userDao.getUserById(targetUserId) ?: return false
        userDao.updateUser(target.copy(isActive = !target.isActive))
        return true
    }

    suspend fun toggleUserRole(adminUserId: Long, targetUserId: Long): Boolean {
        val admin = userDao.getUserById(adminUserId) ?: return false
        if (admin.role != UserRole.ADMIN || adminUserId == targetUserId) return false
        val target = userDao.getUserById(targetUserId) ?: return false
        val newRole = if (target.role == UserRole.ADMIN) UserRole.FARMER else UserRole.ADMIN
        userDao.updateUser(target.copy(role = newRole))
        return true
    }

    suspend fun deleteUserAndData(adminUserId: Long, targetUserId: Long): Boolean {
        val admin = userDao.getUserById(adminUserId) ?: return false
        if (admin.role != UserRole.ADMIN || adminUserId == targetUserId) return false
        db.withTransaction {
            db.poultryDao().deleteAllForUser(targetUserId)
            db.eggDao().deleteAllForUser(targetUserId)
            db.feedDao().deleteAllLogsForUser(targetUserId)
            db.feedDao().deleteAllStocksForUser(targetUserId)
            db.medicineDao().deleteAllForUser(targetUserId)
            db.salesDao().deleteAllForUser(targetUserId)
            db.financeDao().deleteAllForUser(targetUserId)
            db.notificationDao().deleteAllForUser(targetUserId)
            userDao.deleteUserById(targetUserId)
        }
        return true
    }

    suspend fun getAdminUserSummaries(): List<AdminUserSummary> {
        val users = db.userDao()
        // Collect once from DAOs
        val allUsers = mutableListOf<AdminUserSummary>()
        // We'll call per userId cleanly
        return emptyList()
    }

    suspend fun computeUserSummary(user: UserEntity): AdminUserSummary {
        val poultry = db.poultryDao().getEventsOnce(user.id)
        val chickens = poultry.filter { it.birdType == com.example.data.local.BirdType.CHICKEN }.sumOf {
            when (it.eventType) {
                com.example.data.local.PoultryEventType.PURCHASE -> it.quantity
                com.example.data.local.PoultryEventType.DEATH_LOSS,
                com.example.data.local.PoultryEventType.SALE -> -it.quantity
            }
        }.coerceAtLeast(0)
        val ducks = poultry.filter { it.birdType == com.example.data.local.BirdType.DUCK }.sumOf {
            when (it.eventType) {
                com.example.data.local.PoultryEventType.PURCHASE -> it.quantity
                com.example.data.local.PoultryEventType.DEATH_LOSS,
                com.example.data.local.PoultryEventType.SALE -> -it.quantity
            }
        }.coerceAtLeast(0)
        val totalSales = db.salesDao().getSalesOnce(user.id).sumOf { it.totalAmount }
        return AdminUserSummary(user, chickens, ducks, totalSales)
    }
}
