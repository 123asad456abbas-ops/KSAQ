package com.example.data

import android.content.Context
import com.example.R
import com.example.model.Bookmark
import com.example.model.Noha
import com.example.model.NohaPage
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class KaqRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  companion object {
    const val BOOTSTRAP_ADMIN_EMAIL = "123asad456abbas@gmail.com"
  }

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

  fun isBootstrapAdmin(user: FirebaseUser?): Boolean =
    user != null &&
      user.isEmailVerified &&
      user.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = false)

  suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
    val uid = user.uid
    val userPath = "users/$uid"
    return try {
      val userRef = db.collection("users").document(uid)
      val existing = userRef.get().await()
      val bootstrap = isBootstrapAdmin(user)
      val displayName =
        (user.displayName?.takeIf { it.isNotBlank() }
          ?: user.email?.substringBefore("@")
          ?: "KAQ Member")
          .take(80)
      val email = (user.email ?: "member@kaq313.app").take(160)

      if (!existing.exists()) {
        val role = if (bootstrap) "admin" else "member"
        val payload =
          mapOf(
            "userId" to uid,
            "displayName" to displayName,
            "email" to email,
            "role" to role,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        userRef.set(payload).await()
      }

      if (bootstrap) {
        val adminRef = db.collection("admins").document(uid)
        val adminSnap = adminRef.get().await()
        if (!adminSnap.exists()) {
          val batch = db.batch()
          batch.set(
            adminRef,
            mapOf(
              "userId" to uid,
              "grantedBy" to uid,
              "createdAt" to FieldValue.serverTimestamp(),
            ),
          )
          batch.update(
            userRef,
            mapOf(
              "role" to "admin",
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
          batch.commit().await()
        }
      }

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, userPath)
      Result.failure(e)
    }
  }

  fun observeUserProfile(userId: String): Flow<UserProfile?> {
    if (userId.isBlank()) return flow { emit(null) }
    val path = "users/$userId"
    return db.collection("users").document(userId)
      .snapshots()
      .map { snapshot ->
        if (snapshot.exists()) {
          snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
          null
        }
      }
      .catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        if (auth.currentUser?.uid == userId) {
          handleFirestoreError(fsErr ?: error, OperationType.GET, path)
        }
        throw error
      }
  }

  fun observeIsAdminDoc(userId: String): Flow<Boolean> {
    if (userId.isBlank()) return flow { emit(false) }
    val path = "admins/$userId"
    return db.collection("admins").document(userId)
      .snapshots()
      .map { snapshot -> snapshot.exists() }
      .catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        if (auth.currentUser?.uid == userId) {
          handleFirestoreError(fsErr ?: error, OperationType.GET, path)
        }
        throw error
      }
  }

  fun observeAllUsers(currentUserId: String): Flow<List<UserProfile>> {
    val path = "users"
    return db.collection("users")
      .snapshots()
      .map { snapshot ->
        snapshot
          .toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedWith(
            compareByDescending<UserProfile> { it.isAdminRole }
              .thenBy { it.displayName.lowercase() }
          )
      }
      .catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        if (auth.currentUser?.uid == currentUserId) {
          handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
        }
        throw error
      }
  }

  fun observeNohas(currentUserId: String): Flow<List<Noha>> {
    val path = "nohas"
    return db.collection("nohas")
      .whereEqualTo("status", "published")
      .snapshots()
      .map { snapshot ->
        snapshot
          .toObjects(Noha::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
      }
      .catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        if (auth.currentUser?.uid == currentUserId) {
          handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
        }
        throw error
      }
  }

  fun observeNohaPage(nohaId: String, currentUserId: String): Flow<NohaPage?> {
    if (nohaId.isBlank()) return flow { emit(null) }
    val path = "noha_pages/$nohaId"
    return db.collection("noha_pages").document(nohaId)
      .snapshots()
      .map { snapshot ->
        if (snapshot.exists()) {
          snapshot.toObject(NohaPage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
          null
        }
      }
      .catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        if (auth.currentUser?.uid == currentUserId) {
          handleFirestoreError(fsErr ?: error, OperationType.GET, path)
        }
        throw error
      }
  }

  fun observeBookmarkIds(userId: String): Flow<Set<String>> {
    if (userId.isBlank()) return flow { emit(emptySet()) }
    val path = "users/$userId/bookmarks"
    return db.collection("users").document(userId).collection("bookmarks")
      .snapshots()
      .map { snapshot ->
        snapshot
          .toObjects(Bookmark::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .map { it.nohaId.ifBlank { it.id } }
          .filter { it.isNotBlank() }
          .toSet()
      }
      .catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        if (auth.currentUser?.uid == userId) {
          handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
        }
        throw error
      }
  }

  suspend fun toggleBookmark(
    userId: String,
    nohaId: String,
    currentlyBookmarked: Boolean,
  ): Result<Unit> {
    val path = "users/$userId/bookmarks/$nohaId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed." }
      require(nohaId.isNotBlank()) { "Noha ID is required." }
      val ref = db.collection("users").document(uid).collection("bookmarks").document(nohaId)
      if (currentlyBookmarked) {
        ref.delete().await()
      } else {
        ref.set(
          mapOf(
            "userId" to uid,
            "nohaId" to nohaId,
            "createdAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun createNoha(
    title: String,
    kalamType: String,
    occasion: String,
    year: String,
    notes: String,
    tags: List<String>,
    imageUrl: String,
    processedImage: ProcessedNohaImage?,
    createdByName: String,
  ): Result<String> {
    val docRef = db.collection("nohas").document()
    val nohaId = docRef.id
    val path = "nohas/$nohaId"
    return try {
      val uid = requireUserId()
      val cleanTitle = title.trim()
      val cleanCategory = kalamType.trim()
      require(cleanTitle.length in 2..160) { "Title must be 2–160 characters." }
      require(cleanCategory.length in 1..40) { "Kalam category is required." }
      require(processedImage != null || imageUrl.trim().isNotBlank()) {
        "Please select a Noha image or provide an image URL."
      }

      val cleanTags = tags.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(10)
      val cleanUrl = imageUrl.trim().take(500)
      val storagePath = if (processedImage != null) "noha_pages/$nohaId" else cleanUrl.take(200)

      val nohaMap =
        mapOf<String, Any?>(
          "title" to cleanTitle,
          "kalamType" to cleanCategory,
          "occasion" to occasion.trim().take(60).ifBlank { null },
          "year" to year.trim().take(24).ifBlank { null },
          "notes" to notes.trim().take(300).ifBlank { null },
          "tags" to cleanTags,
          "imageUrl" to cleanUrl.ifBlank { null },
          "storagePath" to storagePath,
          "thumbnailBase64" to processedImage?.thumbnailBase64?.take(80000),
          "imageWidth" to processedImage?.width?.toLong(),
          "imageHeight" to processedImage?.height?.toLong(),
          "compressedSizeBytes" to processedImage?.compressedSizeBytes?.toLong(),
          "status" to "published",
          "createdBy" to uid,
          "createdByName" to createdByName.trim().take(80).ifBlank { null },
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }

      val pageMap =
        mapOf<String, Any?>(
          "nohaId" to nohaId,
          "imageBase64" to processedImage?.fullBase64?.take(960000),
          "imageUrl" to cleanUrl.ifBlank { null },
          "mimeType" to (processedImage?.mimeType ?: "image/url"),
          "width" to processedImage?.width?.toLong(),
          "height" to processedImage?.height?.toLong(),
          "sizeBytes" to processedImage?.compressedSizeBytes?.toLong(),
          "createdBy" to uid,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }

      val batch = db.batch()
      batch.set(docRef, nohaMap)
      batch.set(db.collection("noha_pages").document(nohaId), pageMap)
      batch.commit().await()
      Result.success(nohaId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateNoha(
    existing: Noha,
    title: String,
    kalamType: String,
    occasion: String,
    year: String,
    notes: String,
    tags: List<String>,
    imageUrl: String,
    newProcessedImage: ProcessedNohaImage?,
  ): Result<Unit> {
    val nohaId = existing.id
    val path = "nohas/$nohaId"
    return try {
      requireUserId()
      require(nohaId.isNotBlank()) { "Noha ID is missing." }
      val cleanTitle = title.trim()
      val cleanCategory = kalamType.trim()
      require(cleanTitle.length in 2..160) { "Title must be 2–160 characters." }
      require(cleanCategory.length in 1..40) { "Kalam category is required." }

      val cleanTags = tags.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(10)
      val cleanUrl = imageUrl.trim().take(500)

      val updateMap =
        mutableMapOf<String, Any>(
          "title" to cleanTitle,
          "kalamType" to cleanCategory,
          "occasion" to occasion.trim().take(60),
          "year" to year.trim().take(24),
          "notes" to notes.trim().take(300),
          "tags" to cleanTags,
          "imageUrl" to cleanUrl,
          "updatedAt" to FieldValue.serverTimestamp(),
        )

      val batch = db.batch()
      if (newProcessedImage != null) {
        updateMap["storagePath"] = "noha_pages/$nohaId"
        updateMap["thumbnailBase64"] = newProcessedImage.thumbnailBase64.take(80000)
        updateMap["imageWidth"] = newProcessedImage.width.toLong()
        updateMap["imageHeight"] = newProcessedImage.height.toLong()
        updateMap["compressedSizeBytes"] = newProcessedImage.compressedSizeBytes.toLong()

        val pageUpdate =
          mapOf(
            "imageBase64" to newProcessedImage.fullBase64.take(960000),
            "imageUrl" to cleanUrl,
            "mimeType" to newProcessedImage.mimeType,
            "width" to newProcessedImage.width.toLong(),
            "height" to newProcessedImage.height.toLong(),
            "sizeBytes" to newProcessedImage.compressedSizeBytes.toLong(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        batch.update(db.collection("noha_pages").document(nohaId), pageUpdate)
      } else if (cleanUrl.isNotBlank() && cleanUrl != existing.imageUrl) {
        updateMap["storagePath"] = cleanUrl.take(200)
        batch.update(
          db.collection("noha_pages").document(nohaId),
          mapOf(
            "imageUrl" to cleanUrl,
            "mimeType" to "image/url",
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }

      batch.update(db.collection("nohas").document(nohaId), updateMap)
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteNoha(nohaId: String): Result<Unit> {
    val path = "nohas/$nohaId"
    return try {
      requireUserId()
      require(nohaId.isNotBlank()) { "Noha ID is missing." }
      val batch = db.batch()
      batch.delete(db.collection("nohas").document(nohaId))
      batch.delete(db.collection("noha_pages").document(nohaId))
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun setUserRole(targetUserId: String, makeAdmin: Boolean): Result<Unit> {
    val path = "users/$targetUserId"
    return try {
      val adminUid = requireUserId()
      require(targetUserId.isNotBlank()) { "Target user ID is required." }
      val batch = db.batch()
      val adminRef = db.collection("admins").document(targetUserId)
      val userRef = db.collection("users").document(targetUserId)
      if (makeAdmin) {
        batch.set(
          adminRef,
          mapOf(
            "userId" to targetUserId,
            "grantedBy" to adminUid,
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
        batch.update(
          userRef,
          mapOf(
            "role" to "admin",
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      } else {
        batch.delete(adminRef)
        batch.update(
          userRef,
          mapOf(
            "role" to "member",
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
    generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
}
