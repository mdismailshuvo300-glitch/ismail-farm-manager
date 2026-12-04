package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.ADMIN_EMAIL
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        fun isVerifiedAdminUser(user: FirebaseUser?): Boolean {
            if (user == null) return false
            val email = user.email?.trim()?.lowercase() ?: ""
            return email == ADMIN_EMAIL && user.isEmailVerified
        }
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank() || currentUid != userId) {
            emit(null)
            return@flow
        }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = flow {
        val user = auth.currentUser
        if (!isVerifiedAdminUser(user)) {
            emit(emptyList())
            return@flow
        }
        val uid = user!!.uid
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(firebaseUser: FirebaseUser): Result<UserProfile> {
        val uid = firebaseUser.uid
        val docPath = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) {
                    return Result.success(existing)
                }
            }

            val cleanEmail = (firebaseUser.email ?: "").trim().lowercase().take(160)
            val isSoleAdmin = cleanEmail == ADMIN_EMAIL && firebaseUser.isEmailVerified
            val assignedRole = if (isSoleAdmin) UserRole.ADMIN.name else UserRole.FARMER.name
            val rawName = firebaseUser.displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: cleanEmail.substringBefore("@").takeIf { it.isNotBlank() }
                ?: "Farmer"
            val cleanName = rawName.take(100)
            val cleanPhone = (firebaseUser.phoneNumber ?: "").trim().take(30)
            val defaultFarmName = if (isSoleAdmin) "ইসরাত পোল্ট্রি ফার্ম" else "$cleanName Farm".take(120)

            val payload = mapOf(
                "userId" to uid,
                "fullName" to cleanName,
                "email" to cleanEmail,
                "phone" to cleanPhone,
                "farmName" to defaultFarmName,
                "role" to assignedRole,
                "active" to true,
                "summaryTotalChickens" to 0,
                "summaryTotalDucks" to 0,
                "summaryTotalSalesBdt" to 0.0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            val created = UserProfile(
                id = uid,
                userId = uid,
                fullName = cleanName,
                email = cleanEmail,
                phone = cleanPhone,
                farmName = defaultFarmName,
                role = assignedRole,
                active = true
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        userId: String,
        fullName: String,
        phone: String,
        farmName: String,
        farmLogoPath: String?
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user profile update." }
            val cleanName = fullName.trim().take(100)
            val cleanFarm = farmName.trim().take(120)
            val cleanPhone = phone.trim().take(30)
            require(cleanName.isNotEmpty() && cleanFarm.isNotEmpty()) {
                "Name and farm name cannot be empty"
            }

            val updates = mutableMapOf<String, Any>(
                "fullName" to cleanName,
                "phone" to cleanPhone,
                "farmName" to cleanFarm,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanLogo = farmLogoPath?.trim()?.take(500)
            if (!cleanLogo.isNullOrBlank()) {
                updates["farmLogoPath"] = cleanLogo
            } else {
                updates["farmLogoPath"] = FieldValue.delete()
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncUserSummaryCounters(
        userId: String,
        totalChickens: Int,
        totalDucks: Int,
        totalSalesBdt: Double
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            if (uid != userId) return Result.success(Unit)
            db.collection("users").document(uid).update(
                mapOf(
                    "summaryTotalChickens" to totalChickens.coerceIn(0, 10_000_000),
                    "summaryTotalDucks" to totalDucks.coerceIn(0, 10_000_000),
                    "summaryTotalSalesBdt" to totalSalesBdt.coerceIn(0.0, 1_000_000_000.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleUserActive(targetUserId: String, newActive: Boolean): Result<Unit> {
        val docPath = "users/$targetUserId"
        return try {
            val admin = auth.currentUser
            check(isVerifiedAdminUser(admin) && admin!!.uid != targetUserId) {
                "Only verified admin can toggle another farmer's active status."
            }
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "active" to newActive,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteUserAndData(targetUserId: String): Result<Unit> {
        val docPath = "users/$targetUserId"
        return try {
            val admin = auth.currentUser
            check(isVerifiedAdminUser(admin) && admin!!.uid != targetUserId) {
                "Only verified admin can delete another farmer account."
            }
            val userRef = db.collection("users").document(targetUserId)
            val subcollections = listOf(
                "poultryEvents",
                "eggRecords",
                "feedStocks",
                "feedLogs",
                "medicineVaccines",
                "salesRecords",
                "financeRecords",
                "farmNotifications"
            )
            for (sub in subcollections) {
                val docs = userRef.collection(sub).get().await().documents
                docs.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
