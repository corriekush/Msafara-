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

class StoriesRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val storiesCollection get() = db.collection(STORIES_COLLECTION)
    private val tripsCollection get() = db.collection(MsafaraRepository.TRIPS_COLLECTION)

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to continue.")
    }

    fun observeStories(): Flow<List<Story>> {
        return storiesCollection
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Story::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logFlowError(error, OperationType.LIST, STORIES_COLLECTION)
                throw error
            }
    }

    fun observeHostStories(hostId: String): Flow<List<Story>> {
        return storiesCollection
            .whereEqualTo("hostId", hostId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Story::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logFlowError(error, OperationType.LIST, STORIES_COLLECTION)
                throw error
            }
    }

    fun observePublicHostTrips(hostId: String): Flow<List<Roadtrip>> {
        return tripsCollection
            .whereEqualTo("hostId", hostId)
            .whereIn("status", listOf(TripStatus.OPEN.raw, TripStatus.FULL.raw))
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Roadtrip::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.departureDate }
            }
            .catch { error ->
                logFlowError(error, OperationType.LIST, MsafaraRepository.TRIPS_COLLECTION)
                throw error
            }
    }

    fun observeIsLiked(storyId: String, userId: String): Flow<Boolean> {
        val likeRef = storiesCollection.document(storyId).collection(LIKES_SUBCOLLECTION).document(userId)
        return likeRef.snapshots()
            .map { it.exists() }
            .catch { emit(false) }
    }

    fun observeComments(storyId: String): Flow<List<StoryComment>> {
        return storiesCollection.document(storyId)
            .collection(COMMENTS_SUBCOLLECTION)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    StoryComment::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logFlowError(error, OperationType.LIST, "$STORIES_COLLECTION/$storyId/$COMMENTS_SUBCOLLECTION")
                throw error
            }
    }

    suspend fun createStory(
        authorName: String,
        authorAvatarBase64: String,
        authorRole: StoryAuthorRole,
        hostId: String,
        hostName: String,
        linkedTripId: String,
        linkedTripTitle: String,
        mediaType: StoryMediaType,
        mediaBase64: String,
        videoUrl: String,
        durationSec: Int,
        caption: String,
        location: String
    ): Result<String> {
        var docPath = STORIES_COLLECTION
        return try {
            val uid = requireUserId()
            val cleanCaption = caption.trim().take(600)
            val cleanLocation = location.trim().take(80)
            val cleanUrl = videoUrl.trim().take(300)
            val cleanAuthorName = authorName.trim().ifBlank { "Traveler" }.take(60)
            val cleanHostId = hostId.trim().take(128)
            val cleanHostName = hostName.trim().take(60)
            val cleanTripId = linkedTripId.trim().take(128)
            val cleanTripTitle = linkedTripTitle.trim().take(80)

            require(cleanCaption.isNotEmpty()) { "Write a short caption about your roadtrip experience." }
            require(mediaBase64.length in 64..240_000) {
                "Pick a clear photo or video clip preview."
            }
            if (cleanUrl.isNotEmpty()) {
                require(HTTPS_URL_REGEX.matches(cleanUrl)) {
                    "Video link must start with https:// (no spaces)."
                }
            }

            val docRef = storiesCollection.document()
            docPath = docRef.path

            val payload = buildMap<String, Any> {
                put("authorId", uid)
                put("authorName", cleanAuthorName)
                if (authorAvatarBase64.length in 64..160_000) {
                    put("authorAvatarBase64", authorAvatarBase64)
                }
                put("authorRole", authorRole.raw)
                if (cleanHostId.isNotEmpty()) put("hostId", cleanHostId)
                if (cleanHostName.isNotEmpty()) put("hostName", cleanHostName)
                if (cleanTripId.isNotEmpty()) put("linkedTripId", cleanTripId)
                if (cleanTripTitle.isNotEmpty()) put("linkedTripTitle", cleanTripTitle)
                put("mediaType", mediaType.raw)
                put("mediaBase64", mediaBase64)
                if (cleanUrl.isNotEmpty()) put("videoUrl", cleanUrl)
                if (durationSec > 0) put("durationSec", durationSec.coerceIn(0, 3600).toLong())
                put("caption", cleanCaption)
                if (cleanLocation.isNotEmpty()) put("location", cleanLocation)
                put("likesCount", 0L)
                put("commentsCount", 0L)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(storyId: String): Result<Boolean> {
        val storyRef = storiesCollection.document(storyId)
        return try {
            val uid = requireUserId()
            val likeRef = storyRef.collection(LIKES_SUBCOLLECTION).document(uid)
            var likedNow = false

            db.runTransaction { tx ->
                val storySnap = tx.get(storyRef)
                if (!storySnap.exists()) {
                    throw IllegalStateException("This post is no longer available.")
                }
                val likeSnap = tx.get(likeRef)
                val currentLikes = (storySnap.getLong("likesCount") ?: 0L).coerceAtLeast(0L)
                if (likeSnap.exists()) {
                    likedNow = false
                    tx.delete(likeRef)
                    tx.update(
                        storyRef,
                        mapOf(
                            "likesCount" to (currentLikes - 1L).coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    likedNow = true
                    tx.set(
                        likeRef,
                        mapOf(
                            "userId" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        storyRef,
                        mapOf(
                            "likesCount" to currentLikes + 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            Result.success(likedNow)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$STORIES_COLLECTION/$storyId")
            Result.failure(e)
        }
    }

    suspend fun addComment(
        storyId: String,
        authorName: String,
        text: String
    ): Result<Unit> {
        val storyRef = storiesCollection.document(storyId)
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(400)
            val cleanName = authorName.trim().ifBlank { "Traveler" }.take(60)
            require(cleanText.isNotEmpty()) { "Write a comment first." }

            val commentRef = storyRef.collection(COMMENTS_SUBCOLLECTION).document()
            db.runTransaction { tx ->
                val storySnap = tx.get(storyRef)
                if (!storySnap.exists()) {
                    throw IllegalStateException("This post is no longer available.")
                }
                val currentCount = (storySnap.getLong("commentsCount") ?: 0L).coerceAtLeast(0L)
                tx.set(
                    commentRef,
                    mapOf(
                        "storyId" to storyId,
                        "authorId" to uid,
                        "authorName" to cleanName,
                        "text" to cleanText,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    storyRef,
                    mapOf(
                        "commentsCount" to currentCount + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$STORIES_COLLECTION/$storyId/$COMMENTS_SUBCOLLECTION")
            Result.failure(e)
        }
    }

    suspend fun deleteComment(storyId: String, commentId: String): Result<Unit> {
        val storyRef = storiesCollection.document(storyId)
        val commentRef = storyRef.collection(COMMENTS_SUBCOLLECTION).document(commentId)
        return try {
            requireUserId()
            db.runTransaction { tx ->
                val storySnap = tx.get(storyRef)
                val commentSnap = tx.get(commentRef)
                if (!commentSnap.exists()) return@runTransaction
                tx.delete(commentRef)
                if (storySnap.exists()) {
                    val currentCount = (storySnap.getLong("commentsCount") ?: 0L).coerceAtLeast(0L)
                    tx.update(
                        storyRef,
                        mapOf(
                            "commentsCount" to (currentCount - 1L).coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$STORIES_COLLECTION/$storyId/$COMMENTS_SUBCOLLECTION/$commentId")
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        val docPath = "$STORIES_COLLECTION/$storyId"
        return try {
            requireUserId()
            storiesCollection.document(storyId).delete().await()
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
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception) ?: return
        if (auth.currentUser?.uid != null) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    companion object {
        const val STORIES_COLLECTION = "stories"
        const val LIKES_SUBCOLLECTION = "likes"
        const val COMMENTS_SUBCOLLECTION = "comments"
        private val HTTPS_URL_REGEX = Regex("^https://\\S+$")
    }
}
