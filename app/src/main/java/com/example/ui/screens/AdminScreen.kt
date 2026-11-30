package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.ImageProcessor
import com.example.model.KalamCategory
import com.example.model.Noha
import com.example.model.UiState
import com.example.model.UploadProgressState
import com.example.model.UserProfile
import com.example.ui.components.Base64OrUrlImage
import com.example.ui.components.EmptyArchiveState

@Composable
fun AdminScreen(
  isAdmin: Boolean,
  currentUserId: String,
  nohasState: UiState<List<Noha>>,
  usersState: UiState<List<UserProfile>>,
  uploadState: UploadProgressState,
  onResetUploadState: () -> Unit,
  onSaveNoha: (
    editing: Noha?,
    title: String,
    kalamType: String,
    occasion: String,
    year: String,
    notes: String,
    tagsRaw: String,
    selectedUri: Uri?,
    externalUrl: String,
    optimizeForMobile: Boolean,
    onDone: () -> Unit,
  ) -> Unit,
  onDeleteNoha: (Noha) -> Unit,
  onToggleUserRole: (UserProfile) -> Unit,
  onOpenReader: (Noha) -> Unit,
) {
  // Strict Route & UI Guard for non-admins
  if (!isAdmin) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
      EmptyArchiveState(
        title = "Admin access required",
        subtitle = "Only Karwan-e-Ameer Qasim administrators can manage Noha uploads and roles.",
        icon = Icons.Outlined.AdminPanelSettings,
      )
    }
    return
  }

  var adminTab by remember { mutableIntStateOf(0) }
  var showEditorFor by remember { mutableStateOf<Noha?>(null) }
  var isCreatingNew by remember { mutableStateOf(false) }
  var pendingDeleteNoha by remember { mutableStateOf<Noha?>(null) }
  var pendingRoleChangeUser by remember { mutableStateOf<UserProfile?>(null) }

  Column(modifier = Modifier.fillMaxSize()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "Admin Console",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Upload kalam pages & manage dasta roles",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Button(
          onClick = {
            onResetUploadState()
            showEditorFor = null
            isCreatingNew = true
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_upload_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Upload,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Upload Noha")
        }
      }

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SegmentedButton(
          selected = adminTab == 0,
          onClick = { adminTab = 0 },
          shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
          icon = {
            Icon(
              imageVector = Icons.Outlined.AddPhotoAlternate,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          },
          modifier = Modifier.testTag("admin_tab_nohas"),
        ) {
          Text("Manage Nohas")
        }
        SegmentedButton(
          selected = adminTab == 1,
          onClick = { adminTab = 1 },
          shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
          icon = {
            Icon(
              imageVector = Icons.Outlined.Group,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          },
          modifier = Modifier.testTag("admin_tab_members"),
        ) {
          Text("Members & Roles")
        }
      }
    }

    if (adminTab == 0) {
      when (nohasState) {
        is UiState.Loading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
        is UiState.Error -> {
          EmptyArchiveState(title = "Unable to load Nohas", subtitle = nohasState.message)
        }
        is UiState.Success -> {
          val list = nohasState.data
          if (list.isEmpty()) {
            EmptyArchiveState(
              title = "No Nohas uploaded yet",
              subtitle = "Tap Upload Noha above to capture or select a handwritten kalam page.",
              icon = Icons.Outlined.AddPhotoAlternate,
            )
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(list, key = { it.id }) { noha ->
                AdminNohaRow(
                  noha = noha,
                  onOpenReader = { onOpenReader(noha) },
                  onEdit = {
                    onResetUploadState()
                    isCreatingNew = false
                    showEditorFor = noha
                  },
                  onDelete = { pendingDeleteNoha = noha },
                )
              }
            }
          }
        }
      }
    } else {
      when (usersState) {
        is UiState.Loading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
          }
        }
        is UiState.Error -> {
          EmptyArchiveState(title = "Unable to load members", subtitle = usersState.message)
        }
        is UiState.Success -> {
          val users = usersState.data
          if (users.isEmpty()) {
            EmptyArchiveState(
              title = "No registered members yet",
              subtitle = "Members appear here as soon as they sign in to KAQ 313.",
              icon = Icons.Outlined.Group,
            )
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(users, key = { it.userId.ifBlank { it.id } }) { user ->
                AdminMemberRow(
                  user = user,
                  isSelf = user.userId == currentUserId,
                  onToggleRole = { pendingRoleChangeUser = user },
                )
              }
            }
          }
        }
      }
    }
  }

  if (isCreatingNew || showEditorFor != null) {
    NohaEditorDialog(
      editingNoha = showEditorFor,
      uploadState = uploadState,
      onDismiss = {
        if (uploadState !is UploadProgressState.Working) {
          isCreatingNew = false
          showEditorFor = null
          onResetUploadState()
        }
      },
      onSubmit = { title, kalamType, occasion, year, notes, tagsRaw, uri, url, optimize ->
        onSaveNoha(
          showEditorFor,
          title,
          kalamType,
          occasion,
          year,
          notes,
          tagsRaw,
          uri,
          url,
          optimize,
        ) {
          isCreatingNew = false
          showEditorFor = null
          onResetUploadState()
        }
      },
    )
  }

  pendingDeleteNoha?.let { target ->
    AlertDialog(
      onDismissRequest = { pendingDeleteNoha = null },
      title = { Text("Delete Noha?") },
      text = {
        Text("Remove \"${target.title}\" and its stored page image from Karwan-e-Ameer Qasim? This updates all members immediately.")
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteNoha(target)
            pendingDeleteNoha = null
          },
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteNoha = null }) {
          Text("Cancel")
        }
      },
    )
  }

  pendingRoleChangeUser?.let { target ->
    val promoting = !target.isAdminRole
    AlertDialog(
      onDismissRequest = { pendingRoleChangeUser = null },
      title = { Text(if (promoting) "Promote to Admin?" else "Demote to Member?") },
      text = {
        Text(
          if (promoting) {
            "Grant ${target.displayName} (${target.email}) full Admin access to upload, edit, delete Nohas, and manage roles?"
          } else {
            "Change ${target.displayName} (${target.email}) back to Member? Admin access will be revoked immediately."
          }
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onToggleUserRole(target)
            pendingRoleChangeUser = null
          },
        ) {
          Text(if (promoting) "Promote" else "Demote")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingRoleChangeUser = null }) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
private fun AdminNohaRow(
  noha: Noha,
  onOpenReader: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  Card(
    onClick = onOpenReader,
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
      ) {
        Base64OrUrlImage(
          cacheKey = "admin_thumb_${noha.id}",
          base64 = noha.thumbnailBase64,
          imageUrl = noha.imageUrl,
          contentDescription = noha.title,
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = noha.title,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val meta =
          listOf(noha.kalamType, noha.occasion, noha.year)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
        Text(
          text = meta,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (noha.compressedSizeBytes > 0) {
          Text(
            text = "${noha.imageWidth}×${noha.imageHeight} • ${ImageProcessor.formatBytes(noha.compressedSizeBytes.toInt())}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
          )
        }
      }

      IconButton(
        onClick = onEdit,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_edit_${noha.id}"),
      ) {
        Icon(
          imageVector = Icons.Outlined.Edit,
          contentDescription = "Edit ${noha.title}",
          tint = MaterialTheme.colorScheme.primary,
        )
      }
      IconButton(
        onClick = onDelete,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_delete_${noha.id}"),
      ) {
        Icon(
          imageVector = Icons.Outlined.DeleteOutline,
          contentDescription = "Delete ${noha.title}",
          tint = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

@Composable
private fun AdminMemberRow(
  user: UserProfile,
  isSelf: Boolean,
  onToggleRole: () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        color =
          if (user.isAdminRole) MaterialTheme.colorScheme.secondaryContainer
          else MaterialTheme.colorScheme.primaryContainer,
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = user.displayName.take(1).uppercase().ifBlank { "K" },
            style = MaterialTheme.typography.titleMedium,
            color =
              if (user.isAdminRole) MaterialTheme.colorScheme.onSecondaryContainer
              else MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = user.displayName + if (isSelf) " (You)" else "",
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Surface(
            shape = RoundedCornerShape(6.dp),
            color =
              if (user.isAdminRole) MaterialTheme.colorScheme.secondaryContainer
              else MaterialTheme.colorScheme.surfaceVariant,
          ) {
            Text(
              text = if (user.isAdminRole) "Admin" else "Member",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (user.isAdminRole) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
          }
        }
        Text(
          text = user.email,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      OutlinedButton(
        onClick = onToggleRole,
        enabled = !(isSelf && user.isAdminRole),
        modifier =
          Modifier
            .minimumInteractiveComponentSize()
            .testTag("admin_toggle_role_${user.userId}"),
        shape = RoundedCornerShape(10.dp),
      ) {
        Text(if (user.isAdminRole) "Demote" else "Make Admin")
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun NohaEditorDialog(
  editingNoha: Noha?,
  uploadState: UploadProgressState,
  onDismiss: () -> Unit,
  onSubmit: (
    title: String,
    kalamType: String,
    occasion: String,
    year: String,
    notes: String,
    tagsRaw: String,
    selectedUri: Uri?,
    externalUrl: String,
    optimizeForMobile: Boolean,
  ) -> Unit,
) {
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current

  var title by remember(editingNoha) { mutableStateOf(editingNoha?.title ?: "") }
  var kalamType by remember(editingNoha) { mutableStateOf(editingNoha?.kalamType ?: "Noha") }
  var occasion by remember(editingNoha) { mutableStateOf(editingNoha?.occasion ?: "") }
  var year by remember(editingNoha) { mutableStateOf(editingNoha?.year ?: "") }
  var notes by remember(editingNoha) { mutableStateOf(editingNoha?.notes ?: "") }
  var tagsRaw by remember(editingNoha) { mutableStateOf(editingNoha?.tags?.joinToString(", ") ?: "") }
  var externalUrl by remember(editingNoha) { mutableStateOf(editingNoha?.imageUrl ?: "") }
  var optimizeForMobile by remember { mutableStateOf(true) }
  var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
  var cameraUnavailableMsg by remember { mutableStateOf<String?>(null) }

  val galleryLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        selectedImageUri = uri
        cameraUnavailableMsg = null
      }
    }

  val cameraLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { captured ->
      if (captured && pendingCameraUri != null) {
        selectedImageUri = pendingCameraUri
        cameraUnavailableMsg = null
      }
    }

  val isBusy = uploadState is UploadProgressState.Working
  val presetCategories = remember {
    listOf("Noha", "Manqabat", "Soz / Salam", "Marsiya", "Qasida")
  }

  fun triggerSubmit() {
    focusManager.clearFocus()
    onSubmit(
      title,
      kalamType,
      occasion,
      year,
      notes,
      tagsRaw,
      selectedImageUri,
      externalUrl,
      optimizeForMobile,
    )
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
  ) {
    BackHandler(enabled = !isBusy, onBack = onDismiss)

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      topBar = {
        Surface(
          color = MaterialTheme.colorScheme.surface,
          tonalElevation = 2.dp,
        ) {
          TopAppBar(
            modifier = Modifier.statusBarsPadding(),
            colors =
              TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
              ),
            navigationIcon = {
              IconButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_close_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Close,
                  contentDescription = "Close editor",
                )
              }
            },
            title = {
              Text(
                text = if (editingNoha == null) "Upload Noha Page" else "Edit Noha",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            actions = {
              Button(
                onClick = { triggerSubmit() },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier =
                  Modifier
                    .padding(end = 8.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("editor_top_done_button"),
              ) {
                if (isBusy) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                  )
                } else {
                  Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(if (editingNoha == null) "Upload" else "Done")
                }
              }
            },
          )
        }
      },
      bottomBar = {
        Surface(
          modifier = Modifier.fillMaxWidth().imePadding().navigationBarsPadding(),
          color = MaterialTheme.colorScheme.surfaceContainer,
          tonalElevation = 6.dp,
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (uploadState is UploadProgressState.Working) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = uploadState.statusLabel,
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
                LinearProgressIndicator(
                  progress = { uploadState.progress },
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            } else if (uploadState is UploadProgressState.Failed) {
              Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.errorContainer,
              ) {
                Text(
                  text = uploadState.message,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.padding(10.dp),
                )
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedButton(
                onClick = onDismiss,
                enabled = !isBusy,
                modifier = Modifier.minimumInteractiveComponentSize(),
                shape = RoundedCornerShape(12.dp),
              ) {
                Text("Cancel")
              }
              Button(
                onClick = { triggerSubmit() },
                enabled = !isBusy,
                modifier =
                  Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("editor_submit_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Upload,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = if (editingNoha == null) "Publish Noha" else "Save Changes",
                  style = MaterialTheme.typography.labelLarge,
                )
              }
            }
          }
        }
      },
    ) { innerPadding ->
      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Image source actions
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = {
              galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            enabled = !isBusy,
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("pick_gallery_button"),
          ) {
            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Gallery")
          }

          OutlinedButton(
            onClick = {
              try {
                val uri = ImageProcessor.createTempCameraUri(context)
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
              } catch (_: ActivityNotFoundException) {
                cameraUnavailableMsg = "No camera app available on this device; please use Gallery."
              } catch (e: Exception) {
                cameraUnavailableMsg = e.localizedMessage ?: "Unable to launch camera."
              }
            },
            enabled = !isBusy,
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("capture_camera_button"),
          ) {
            Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Camera")
          }
        }

        if (cameraUnavailableMsg != null) {
          Text(
            text = cameraUnavailableMsg!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }

        // Image Preview
        if (selectedImageUri != null) {
          AsyncImage(
            model = selectedImageUri,
            contentDescription = "Selected Noha page preview",
            modifier =
              Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentScale = ContentScale.Fit,
          )
        } else if (editingNoha != null && (editingNoha.thumbnailBase64.isNotBlank() || editingNoha.imageUrl.isNotBlank())) {
          Base64OrUrlImage(
            cacheKey = "edit_preview_${editingNoha.id}",
            base64 = editingNoha.thumbnailBase64,
            imageUrl = editingNoha.imageUrl,
            contentDescription = "Current Noha page",
            modifier =
              Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(14.dp)),
            contentScale = ContentScale.Fit,
          )
        }

        // Compression / Optimization Switch
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
              Text(
                text = "Optimize for mobile data",
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                text =
                  if (optimizeForMobile) "Compresses photo cleanly while keeping handwritten kalam crisp"
                  else "High-detail 2048px resolution (larger payload)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = optimizeForMobile,
              onCheckedChange = { optimizeForMobile = it },
              enabled = !isBusy,
            )
          }
        }

        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Noha Title / First Line *") },
          singleLine = true,
          enabled = !isBusy,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
          modifier = Modifier.fillMaxWidth().testTag("editor_title_input"),
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Kalam Category",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            presetCategories.forEach { cat ->
              FilterChip(
                selected = kalamType.equals(cat, ignoreCase = true),
                onClick = { kalamType = cat },
                enabled = !isBusy,
                label = { Text(cat) },
              )
            }
          }
          OutlinedTextField(
            value = kalamType,
            onValueChange = { kalamType = it },
            label = { Text("Category or Custom Tag *") },
            singleLine = true,
            enabled = !isBusy,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth().testTag("editor_category_input"),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedTextField(
            value = occasion,
            onValueChange = { occasion = it },
            label = { Text("Occasion (e.g. Muharram)") },
            singleLine = true,
            enabled = !isBusy,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = year,
            onValueChange = { year = it },
            label = { Text("Year") },
            singleLine = true,
            enabled = !isBusy,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.weight(0.65f),
          )
        }

        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Notes (reciter, matmi key, remarks)") },
          maxLines = 3,
          enabled = !isBusy,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = tagsRaw,
          onValueChange = { tagsRaw = it },
          label = { Text("Search Tags (comma-separated)") },
          singleLine = true,
          enabled = !isBusy,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = externalUrl,
          onValueChange = { externalUrl = it },
          label = { Text("Optional Image URL (if not uploading photo)") },
          singleLine = true,
          enabled = !isBusy,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { triggerSubmit() }),
          modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}
