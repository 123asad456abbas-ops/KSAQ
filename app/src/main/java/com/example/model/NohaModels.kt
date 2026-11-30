package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class Noha(
  @DocumentId val id: String = "",
  val title: String = "",
  val kalamType: String = "Noha",
  val occasion: String = "",
  val year: String = "",
  val notes: String = "",
  val tags: List<String> = emptyList(),
  val imageUrl: String = "",
  val storagePath: String = "",
  val thumbnailBase64: String = "",
  val imageWidth: Long = 0L,
  val imageHeight: Long = 0L,
  val compressedSizeBytes: Long = 0L,
  val status: String = "published",
  val createdBy: String = "",
  val createdByName: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NohaPage(
  @DocumentId val id: String = "",
  val nohaId: String = "",
  val imageBase64: String = "",
  val imageUrl: String = "",
  val mimeType: String = "image/jpeg",
  val width: Long = 0L,
  val height: Long = 0L,
  val sizeBytes: Long = 0L,
  val createdBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val email: String = "",
  val role: String = "member",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val isAdminRole: Boolean
    get() = role == "admin"
}

@Keep
@IgnoreExtraProperties
data class Bookmark(
  @DocumentId val id: String = "",
  val userId: String = "",
  val nohaId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

enum class KalamCategory(val label: String) {
  ALL("All"),
  NOHA("Noha"),
  MANQABAT("Manqabat"),
  SOZ_SALAM("Soz / Salam"),
  MARSIYA("Marsiya"),
  QASIDA("Qasida"),
}

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

sealed interface UploadProgressState {
  data object Idle : UploadProgressState
  data class Working(val statusLabel: String, val progress: Float) : UploadProgressState
  data class Completed(val message: String) : UploadProgressState
  data class Failed(val message: String) : UploadProgressState
}

enum class ThemePreference(val label: String) {
  SYSTEM("System"),
  LIGHT("Light"),
  DARK("Low-Glare Dark"),
}
