package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ImageProcessor
import com.example.data.KaqRepository
import com.example.data.ProcessedNohaImage
import com.example.data.ThemePreferencesRepository
import com.example.data.friendlyFirestoreMessage
import com.example.model.KalamCategory
import com.example.model.Noha
import com.example.model.NohaPage
import com.example.model.ThemePreference
import com.example.model.UiState
import com.example.model.UploadProgressState
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class KaqViewModel(
  private val repository: KaqRepository,
  private val themePrefs: ThemePreferencesRepository,
  val currentUserId: String,
) : ViewModel() {

  companion object {
    private const val TAG = "KaqViewModel"
    private const val STOP_TIMEOUT_MILLIS = 5000L
  }

  val themePreference: StateFlow<ThemePreference> =
    themePrefs.themePreference.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = ThemePreference.SYSTEM,
    )

  val userProfile: StateFlow<UserProfile?> =
    repository.observeUserProfile(currentUserId)
      .catch { error ->
        unwrapOrThrowCancellation(error, "observeUserProfile")
        emit(null)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  private val isAdminDocExists: StateFlow<Boolean> =
    repository.observeIsAdminDoc(currentUserId)
      .catch { error ->
        unwrapOrThrowCancellation(error, "observeIsAdminDoc")
        emit(false)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = false,
      )

  val isAdmin: StateFlow<Boolean> =
    combine(userProfile, isAdminDocExists) { profile, hasAdminDoc ->
      val currentAuthUser = Firebase.auth.currentUser
      profile?.isAdminRole == true || hasAdminDoc || repository.isBootstrapAdmin(currentAuthUser)
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = repository.isBootstrapAdmin(Firebase.auth.currentUser),
    )

  val nohasState: StateFlow<UiState<List<Noha>>> =
    repository.observeNohas(currentUserId)
      .map<List<Noha>, UiState<List<Noha>>> { UiState.Success(it) }
      .catch { error ->
        val rootError = unwrapOrThrowCancellation(error, "observeNohas")
        emit(UiState.Error(friendlyFirestoreMessage(rootError, "Failed to load Noha archive.")))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val bookmarkIds: StateFlow<Set<String>> =
    repository.observeBookmarkIds(currentUserId)
      .catch { error ->
        unwrapOrThrowCancellation(error, "observeBookmarkIds")
        emit(emptySet())
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptySet(),
      )

  val allUsersState: StateFlow<UiState<List<UserProfile>>> =
    isAdmin
      .flatMapLatest { admin ->
        if (!admin) {
          flowOf(UiState.Success(emptyList()))
        } else {
          repository.observeAllUsers(currentUserId)
            .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
            .catch { error ->
              val rootError = unwrapOrThrowCancellation(error, "observeAllUsers")
              emit(UiState.Error(friendlyFirestoreMessage(rootError, "Failed to load members.")))
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  private val _selectedCategory = MutableStateFlow(KalamCategory.ALL.label)
  val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

  private val _selectedOccasion = MutableStateFlow("All")
  val selectedOccasion: StateFlow<String> = _selectedOccasion.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _activeReaderNohaId = MutableStateFlow<String?>(null)
  val activeReaderNohaId: StateFlow<String?> = _activeReaderNohaId.asStateFlow()

  val activeReaderPageState: StateFlow<UiState<NohaPage?>> =
    _activeReaderNohaId
      .flatMapLatest { nohaId ->
        if (nohaId.isNullOrBlank()) {
          flowOf(UiState.Success(null))
        } else {
          repository.observeNohaPage(nohaId, currentUserId)
            .map<NohaPage?, UiState<NohaPage?>> { UiState.Success(it) }
            .catch { error ->
              val rootError = unwrapOrThrowCancellation(error, "observeNohaPage")
              emit(UiState.Error(friendlyFirestoreMessage(rootError, "Failed to load Noha page.")))
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  private val _uploadState = MutableStateFlow<UploadProgressState>(UploadProgressState.Idle)
  val uploadState: StateFlow<UploadProgressState> = _uploadState.asStateFlow()

  private val _bannerMessage = MutableStateFlow<String?>(null)
  val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

  init {
    viewModelScope.launch {
      Firebase.auth.currentUser?.let { user ->
        val result = repository.ensureUserProfile(user)
        if (result.isFailure) {
          Log.w(TAG, "Profile initialization warning: ${result.exceptionOrNull()?.message}")
        }
      }
    }
  }

  fun setCategoryFilter(category: String) {
    _selectedCategory.value = category
  }

  fun setOccasionFilter(occasion: String) {
    _selectedOccasion.value = occasion
  }

  fun setSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun clearSearchFilters() {
    _searchQuery.value = ""
    _selectedCategory.value = KalamCategory.ALL.label
    _selectedOccasion.value = "All"
  }

  fun openReader(nohaId: String) {
    _activeReaderNohaId.value = nohaId
  }

  fun closeReader() {
    _activeReaderNohaId.value = null
  }

  fun setThemePreference(preference: ThemePreference) {
    viewModelScope.launch {
      themePrefs.setThemePreference(preference)
    }
  }

  fun cycleThemeQuickly(currentlyDark: Boolean) {
    viewModelScope.launch {
      val next = if (currentlyDark) ThemePreference.LIGHT else ThemePreference.DARK
      themePrefs.setThemePreference(next)
    }
  }

  fun toggleBookmark(nohaId: String) {
    val isCurrentlySaved = bookmarkIds.value.contains(nohaId)
    viewModelScope.launch {
      val result = repository.toggleBookmark(currentUserId, nohaId, isCurrentlySaved)
      result.onFailure { error ->
        _bannerMessage.value = friendlyFirestoreMessage(error, "Could not update bookmark.")
      }
    }
  }

  fun resetUploadState() {
    _uploadState.value = UploadProgressState.Idle
  }

  fun clearBannerMessage() {
    _bannerMessage.value = null
  }

  fun saveNoha(
    context: Context,
    editingNoha: Noha?,
    title: String,
    kalamType: String,
    occasion: String,
    year: String,
    notes: String,
    tagsRaw: String,
    selectedImageUri: Uri?,
    externalImageUrl: String,
    optimizeForMobile: Boolean,
    onDone: () -> Unit,
  ) {
    if (!isAdmin.value) {
      _uploadState.value = UploadProgressState.Failed("Admin permission required.")
      return
    }
    val cleanTitle = title.trim()
    val cleanCategory = kalamType.trim()
    if (cleanTitle.length < 2) {
      _uploadState.value = UploadProgressState.Failed("Please enter a Noha title (min 2 chars).")
      return
    }
    if (cleanCategory.isBlank()) {
      _uploadState.value = UploadProgressState.Failed("Please specify a kalam category.")
      return
    }
    if (editingNoha == null && selectedImageUri == null && externalImageUrl.trim().isBlank()) {
      _uploadState.value =
        UploadProgressState.Failed("Please select or capture a Noha page image.")
      return
    }

    val tags =
      tagsRaw
        .split(",", "#")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .take(10)

    viewModelScope.launch {
      try {
        var processed: ProcessedNohaImage? = null
        if (selectedImageUri != null) {
          _uploadState.value =
            UploadProgressState.Working(
              statusLabel =
                if (optimizeForMobile) "Optimizing kalam legibility for mobile..."
                else "Preparing high-detail Noha page...",
              progress = 0.35f,
            )
          processed =
            ImageProcessor.processNohaImage(
              context = context.applicationContext,
              uri = selectedImageUri,
              optimizeForMobile = optimizeForMobile,
            )
        }

        _uploadState.value =
          UploadProgressState.Working(
            statusLabel =
              if (editingNoha == null) "Publishing to Karwan archive..."
              else "Updating Noha in archive...",
            progress = 0.78f,
          )

        val result =
          if (editingNoha == null) {
            val authorName =
              userProfile.value?.displayName?.ifBlank { null }
                ?: Firebase.auth.currentUser?.displayName
                ?: "KAQ Admin"
            repository.createNoha(
              title = cleanTitle,
              kalamType = cleanCategory,
              occasion = occasion,
              year = year,
              notes = notes,
              tags = tags,
              imageUrl = externalImageUrl,
              processedImage = processed,
              createdByName = authorName,
            )
          } else {
            repository.updateNoha(
              existing = editingNoha,
              title = cleanTitle,
              kalamType = cleanCategory,
              occasion = occasion,
              year = year,
              notes = notes,
              tags = tags,
              imageUrl = externalImageUrl,
              newProcessedImage = processed,
            )
          }

        result
          .onSuccess {
            val msg =
              if (editingNoha == null) "Noha published to Karwan archive."
              else "Noha updated."
            _uploadState.value = UploadProgressState.Completed(msg)
            _bannerMessage.value = msg
            onDone()
          }
          .onFailure { err ->
            _uploadState.value =
              UploadProgressState.Failed(
                friendlyFirestoreMessage(err, "Upload failed. Please try again.")
              )
          }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _uploadState.value =
          UploadProgressState.Failed(e.localizedMessage ?: "Failed to process image.")
      }
    }
  }

  fun deleteNoha(noha: Noha) {
    if (!isAdmin.value) {
      _bannerMessage.value = "Admin permission required."
      return
    }
    viewModelScope.launch {
      repository
        .deleteNoha(noha.id)
        .onSuccess {
          if (_activeReaderNohaId.value == noha.id) {
            _activeReaderNohaId.value = null
          }
          _bannerMessage.value = "Removed \"${noha.title}\" from archive."
        }
        .onFailure { err ->
          _bannerMessage.value = friendlyFirestoreMessage(err, "Failed to delete Noha.")
        }
    }
  }

  fun toggleUserAdminRole(target: UserProfile) {
    if (!isAdmin.value) {
      _bannerMessage.value = "Admin permission required."
      return
    }
    if (target.userId == currentUserId && target.isAdminRole) {
      _bannerMessage.value = "You cannot demote your own active admin session."
      return
    }
    val promote = !target.isAdminRole
    viewModelScope.launch {
      repository
        .setUserRole(target.userId, makeAdmin = promote)
        .onSuccess {
          _bannerMessage.value =
            if (promote) "${target.displayName} promoted to Admin."
            else "${target.displayName} set to Member."
        }
        .onFailure { err ->
          _bannerMessage.value = friendlyFirestoreMessage(err, "Failed to update member role.")
        }
    }
  }

  fun matchesFilter(
    noha: Noha,
    query: String,
    category: String,
    occasion: String,
  ): Boolean {
    if (category != KalamCategory.ALL.label &&
      !noha.kalamType.equals(category, ignoreCase = true)
    ) {
      return false
    }
    if (occasion != "All" && !noha.occasion.equals(occasion, ignoreCase = true)) {
      return false
    }
    val q = query.trim().lowercase(Locale.getDefault())
    if (q.isEmpty()) return true
    val dateString =
      noha.createdAt?.toDate()?.let {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(it).lowercase()
      } ?: ""
    return noha.title.lowercase().contains(q) ||
      noha.kalamType.lowercase().contains(q) ||
      noha.occasion.lowercase().contains(q) ||
      noha.year.lowercase().contains(q) ||
      noha.notes.lowercase().contains(q) ||
      dateString.contains(q) ||
      noha.tags.any { it.lowercase().contains(q) }
  }

  private fun unwrapOrThrowCancellation(error: Throwable, source: String): Throwable {
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val root = firestoreError ?: error
    Log.w(TAG, "Stream error in $source", root)
    return root
  }
}
