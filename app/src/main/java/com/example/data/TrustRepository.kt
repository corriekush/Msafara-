package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class TrustRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val usersCollection get() = db.collection(USERS_COLLECTION)
    private val publicProfilesCollection get() = db.collection(PUBLIC_PROFILES_COLLECTION)
    private val hostVerificationsCollection get() = db.collection(HOST_VERIFICATIONS_COLLECTION)

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to continue.")
    }

    fun observePublicProfile(uid: String): Flow<PublicProfile?> {
        val docRef = publicProfilesCollection.document(uid)
        return docRef.snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        PublicProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                logFlowError(error, OperationType.GET, docRef.path)
                throw error
            }
    }

    fun observeMyProfile(uid: String): Flow<MemberProfile?> {
        val docRef = usersCollection.document(uid)
        return docRef.snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        MemberProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                logFlowError(error, OperationType.GET, docRef.path, expectedUid = uid)
                throw error
            }
    }

    fun observeMyHostVerification(uid: String): Flow<HostVerification?> {
        val docRef = hostVerificationsCollection.document(uid)
        return docRef.snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        HostVerification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                logFlowError(error, OperationType.GET, docRef.path, expectedUid = uid)
                throw error
            }
    }

    suspend fun saveMemberProfile(
        fullName: String,
        phone: String,
        photoType: MemberPhotoType,
        profilePhotoBase64: String,
        existingProfile: MemberProfile?,
        hasHostVerification: Boolean
    ): Result<Unit> {
        var docPath = USERS_COLLECTION
        return try {
            val uid = requireUserId()
            docPath = "$USERS_COLLECTION/$uid"

            val cleanName = fullName.trim().take(60)
            val cleanPhone = phone.trim().take(24)

            require(cleanName.length in 2..60) { "Enter your full name (2–60 characters)." }
            require(cleanPhone.length in 6..24) { "Enter a valid phone number." }
            require(profilePhotoBase64.length in 64..160_000) {
                "Upload a clear passport/headshot or full-body photo."
            }

            val userRef = usersCollection.document(uid)
            val publicRef = publicProfilesCollection.document(uid)
            val publicExists = publicRef.get().await().exists()

            val verificationState = if (hasHostVerification) {
                HostVerificationStatus.PENDING_REVIEW.raw
            } else {
                HostVerificationStatus.NONE.raw
            }

            val batch = db.batch()
            if (existingProfile == null) {
                batch.set(
                    userRef,
                    mapOf(
                        "uid" to uid,
                        "fullName" to cleanName,
                        "phone" to cleanPhone,
                        "photoType" to photoType.label,
                        "profilePhotoBase64" to profilePhotoBase64,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    userRef,
                    mapOf(
                        "fullName" to cleanName,
                        "phone" to cleanPhone,
                        "photoType" to photoType.label,
                        "profilePhotoBase64" to profilePhotoBase64,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (publicExists) {
                batch.update(
                    publicRef,
                    mapOf(
                        "displayName" to cleanName,
                        "photoType" to photoType.label,
                        "avatarBase64" to profilePhotoBase64,
                        "hostVerificationState" to verificationState,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    publicRef,
                    mapOf(
                        "displayName" to cleanName,
                        "photoType" to photoType.label,
                        "avatarBase64" to profilePhotoBase64,
                        "hostVerificationState" to verificationState,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitHostVerification(
        legalName: String,
        idType: IdDocumentType,
        idNumber: String,
        phone: String,
        emergencyContactName: String,
        emergencyContactPhone: String,
        vehiclePlate: String,
        idFrontBase64: String,
        idBackBase64: String,
        passportPhotoBase64: String,
        consentAccepted: Boolean,
        existingVerification: HostVerification?,
        fallbackDisplayName: String
    ): Result<Unit> {
        var docPath = HOST_VERIFICATIONS_COLLECTION
        return try {
            val uid = requireUserId()
            docPath = "$HOST_VERIFICATIONS_COLLECTION/$uid"

            val cleanLegalName = legalName.trim().take(80)
            val cleanIdNumber = idNumber.trim().uppercase(Locale.US).take(30)
            val cleanPhone = phone.trim().take(24)
            val cleanEmergencyName = emergencyContactName.trim().take(60)
            val cleanEmergencyPhone = emergencyContactPhone.trim().take(24)
            val cleanPlate = vehiclePlate.trim().uppercase(Locale.US).take(20)

            require(cleanLegalName.length in 3..80) { "Enter your full legal name as shown on your ID." }
            require(cleanIdNumber.length in 4..30) { "Enter a valid ID / passport number." }
            require(cleanPhone.length in 6..24) { "Enter a valid phone number." }
            require(cleanEmergencyName.length in 2..60) { "Enter an emergency contact name." }
            require(cleanEmergencyPhone.length in 6..24) { "Enter an emergency contact phone number." }
            require(idFrontBase64.length in 64..220_000) { "Upload the front photo of your ID." }
            require(idBackBase64.length in 64..220_000) { "Upload the back photo of your ID." }
            require(passportPhotoBase64.length in 64..180_000) { "Upload a clear passport-style photo of yourself." }
            require(consentAccepted) { "Confirm privacy consent before submitting verification documents." }

            val verificationRef = hostVerificationsCollection.document(uid)
            val publicRef = publicProfilesCollection.document(uid)
            val publicSnap = publicRef.get().await()

            val batch = db.batch()
            if (existingVerification == null) {
                val payload = buildMap<String, Any> {
                    put("uid", uid)
                    put("legalName", cleanLegalName)
                    put("idType", idType.label)
                    put("idNumber", cleanIdNumber)
                    put("phone", cleanPhone)
                    put("emergencyContactName", cleanEmergencyName)
                    put("emergencyContactPhone", cleanEmergencyPhone)
                    if (cleanPlate.isNotEmpty()) put("vehiclePlate", cleanPlate)
                    put("idFrontBase64", idFrontBase64)
                    put("idBackBase64", idBackBase64)
                    put("passportPhotoBase64", passportPhotoBase64)
                    put("status", HostVerificationStatus.PENDING_REVIEW.raw)
                    put("consentAccepted", true)
                    put("submittedAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(verificationRef, payload)
            } else {
                val updates = mapOf<String, Any>(
                    "legalName" to cleanLegalName,
                    "idType" to idType.label,
                    "idNumber" to cleanIdNumber,
                    "phone" to cleanPhone,
                    "emergencyContactName" to cleanEmergencyName,
                    "emergencyContactPhone" to cleanEmergencyPhone,
                    "vehiclePlate" to cleanPlate,
                    "idFrontBase64" to idFrontBase64,
                    "idBackBase64" to idBackBase64,
                    "passportPhotoBase64" to passportPhotoBase64,
                    "status" to HostVerificationStatus.PENDING_REVIEW.raw,
                    "consentAccepted" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.update(verificationRef, updates)
            }

            if (publicSnap.exists()) {
                val existingAvatar = publicSnap.getString("avatarBase64").orEmpty()
                val avatarToUse = existingAvatar.ifBlank {
                    if (passportPhotoBase64.length <= 160_000) passportPhotoBase64 else ""
                }
                batch.update(
                    publicRef,
                    mapOf(
                        "avatarBase64" to avatarToUse,
                        "hostVerificationState" to HostVerificationStatus.PENDING_REVIEW.raw,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val safeName = fallbackDisplayName.trim().ifBlank { cleanLegalName }.take(60)
                val avatarToUse = if (passportPhotoBase64.length <= 160_000) passportPhotoBase64 else ""
                batch.set(
                    publicRef,
                    mapOf(
                        "displayName" to safeName,
                        "photoType" to MemberPhotoType.PASSPORT_HEADSHOT.label,
                        "avatarBase64" to avatarToUse,
                        "hostVerificationState" to HostVerificationStatus.PENDING_REVIEW.raw,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteHostVerification(): Result<Unit> {
        var docPath = HOST_VERIFICATIONS_COLLECTION
        return try {
            val uid = requireUserId()
            docPath = "$HOST_VERIFICATIONS_COLLECTION/$uid"

            val verificationRef = hostVerificationsCollection.document(uid)
            val publicRef = publicProfilesCollection.document(uid)
            val publicExists = publicRef.get().await().exists()

            val batch = db.batch()
            batch.delete(verificationRef)
            if (publicExists) {
                batch.update(
                    publicRef,
                    mapOf(
                        "hostVerificationState" to HostVerificationStatus.NONE.raw,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun logFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String? = null
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception) ?: return
        val currentUid = auth.currentUser?.uid
        if (currentUid != null && (expectedUid == null || currentUid == expectedUid)) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    companion object {
        const val USERS_COLLECTION = "users"
        const val PUBLIC_PROFILES_COLLECTION = "publicProfiles"
        const val HOST_VERIFICATIONS_COLLECTION = "hostVerifications"
    }
}
