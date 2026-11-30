package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Brightness4
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.ImageProcessor
import com.example.data.NohaBitmapCache
import com.example.model.Noha
import com.example.model.NohaPage
import com.example.model.UiState
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NohaReaderScreen(
  noha: Noha?,
  pageState: UiState<NohaPage?>,
  isBookmarked: Boolean,
  onToggleBookmark: () -> Unit,
  onClose: () -> Unit,
) {
  BackHandler(onBack = onClose)

  var hudVisible by remember { mutableStateOf(true) }
  var showInfoCard by remember { mutableStateOf(false) }
  var lowGlareInvert by remember { mutableStateOf(false) }

  var scale by remember { mutableFloatStateOf(1f) }
  var offset by remember { mutableStateOf(Offset.Zero) }
  var containerSize by remember { mutableStateOf(IntSize.Zero) }

  // Reset zoom when switching Nohas
  LaunchedEffect(noha?.id) {
    scale = 1f
    offset = Offset.Zero
    showInfoCard = false
    hudVisible = true
  }

  fun clampOffset(raw: Offset, targetScale: Float): Offset {
    if (targetScale <= 1f || containerSize == IntSize.Zero) return Offset.Zero
    val maxX = (containerSize.width * (targetScale - 1f)) / 2f
    val maxY = (containerSize.height * (targetScale - 1f)) / 2f
    return Offset(
      x = raw.x.coerceIn(-maxX, maxX),
      y = raw.y.coerceIn(-maxY, maxY),
    )
  }

  fun updateZoom(newScale: Float) {
    val clamped = newScale.coerceIn(1f, 5f)
    scale = clamped
    offset = clampOffset(offset, clamped)
  }

  // Invert + slight contrast filter for reading bright white handwritten paper in a dark majlis
  val invertFilter =
    remember(lowGlareInvert) {
      if (!lowGlareInvert) null
      else {
        ColorFilter.colorMatrix(
          ColorMatrix(
            floatArrayOf(
              -1f, 0f, 0f, 0f, 238f,
              0f, -1f, 0f, 0f, 234f,
              0f, 0f, -1f, 0f, 224f,
              0f, 0f, 0f, 1f, 0f,
            )
          )
        )
      }
    }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(Color(0xFF0A0C0B))
        .onSizeChanged { containerSize = it },
  ) {
    // Interactive Zoomable / Pannable Image Canvas
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .pointerInput(Unit) {
            detectTapGestures(
              onTap = { hudVisible = !hudVisible },
              onDoubleTap = {
                if (scale > 1.15f) {
                  updateZoom(1f)
                  offset = Offset.Zero
                } else {
                  updateZoom(2.2f)
                }
              },
            )
          }
          .pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
              val nextScale = (scale * zoom).coerceIn(1f, 5f)
              val nextOffset =
                if (nextScale > 1f) {
                  clampOffset(offset + pan, nextScale)
                } else {
                  Offset.Zero
                }
              scale = nextScale
              offset = nextOffset
            }
          },
      contentAlignment = Alignment.Center,
    ) {
      when (pageState) {
        is UiState.Loading -> {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CircularProgressIndicator(color = Color(0xFF74C8A8))
            Text(
              text = "Loading Noha page...",
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFFEAE4D8),
            )
          }
        }
        is UiState.Error -> {
          Surface(
            modifier = Modifier.padding(24.dp).widthIn(max = 420.dp),
            shape = MaterialTheme.shapes.medium,
            color = Color(0xFF1C211F),
          ) {
            Text(
              text = pageState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = Color(0xFFFFB4AB),
              modifier = Modifier.padding(20.dp),
            )
          }
        }
        is UiState.Success -> {
          val page = pageState.data
          val base64 = page?.imageBase64?.ifBlank { noha?.thumbnailBase64 ?: "" }
            ?: noha?.thumbnailBase64.orEmpty()
          val imageUrl = page?.imageUrl?.ifBlank { noha?.imageUrl ?: "" }
            ?: noha?.imageUrl.orEmpty()

          var fullBitmap by remember(noha?.id, base64) { mutableStateOf<ImageBitmap?>(null) }
          LaunchedEffect(noha?.id, base64) {
            fullBitmap =
              if (base64.isNotBlank()) {
                NohaBitmapCache.decodeBase64("page_${noha?.id}", base64)
              } else {
                null
              }
          }

          val imageModifier =
            Modifier
              .fillMaxSize()
              .graphicsLayer(
                scaleX = scale,
                scaleY = scale,
                translationX = offset.x,
                translationY = offset.y,
              )

          when {
            fullBitmap != null -> {
              Image(
                bitmap = fullBitmap!!,
                contentDescription = noha?.title ?: "Noha page",
                modifier = imageModifier,
                contentScale = ContentScale.Fit,
                colorFilter = invertFilter,
              )
            }
            imageUrl.isNotBlank() -> {
              AsyncImage(
                model = imageUrl,
                contentDescription = noha?.title ?: "Noha page",
                modifier = imageModifier,
                contentScale = ContentScale.Fit,
                colorFilter = invertFilter,
              )
            }
            else -> {
              Text(
                text = "Noha image is unavailable.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFA7B0AA),
              )
            }
          }
        }
      }
    }

    // Minimal floating HUD toggle button when HUD is hidden
    if (!hudVisible) {
      Surface(
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .statusBarsPadding()
            .padding(14.dp),
        shape = CircleShape,
        color = Color(0xCC151917),
      ) {
        IconButton(
          onClick = { hudVisible = true },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("reader_show_hud"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Visibility,
            contentDescription = "Show reader controls",
            tint = Color(0xFFEAE4D8),
          )
        }
      }
    }

    // Top HUD Bar
    AnimatedVisibility(
      visible = hudVisible,
      enter = fadeIn() + slideInVertically { -it },
      exit = fadeOut() + slideOutVertically { -it },
      modifier = Modifier.align(Alignment.TopCenter),
    ) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xE0111513),
      ) {
        Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            IconButton(
              onClick = onClose,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("reader_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to Noha list",
                tint = Color(0xFFEAE4D8),
              )
            }

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = noha?.title ?: "Noha Reader",
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFEAE4D8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (noha != null) {
                val meta =
                  listOf(noha.kalamType, noha.occasion, noha.year)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                Text(
                  text = meta,
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFFD7AC6E),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            IconButton(
              onClick = { showInfoCard = !showInfoCard },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("reader_info_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = "View Noha notes and details",
                tint = if (showInfoCard) Color(0xFF74C8A8) else Color(0xFFEAE4D8),
              )
            }

            IconButton(
              onClick = onToggleBookmark,
              modifier =
                Modifier.minimumInteractiveComponentSize().testTag("reader_bookmark_button"),
            ) {
              Icon(
                imageVector =
                  if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark Noha",
                tint = if (isBookmarked) Color(0xFFD7AC6E) else Color(0xFFEAE4D8),
              )
            }
          }

          AnimatedVisibility(visible = showInfoCard && noha != null) {
            if (noha != null) {
              Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF1B201E),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Text(
                    text = noha.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFEAE4D8),
                  )
                  if (noha.notes.isNotBlank()) {
                    Text(
                      text = noha.notes,
                      style = MaterialTheme.typography.bodyMedium,
                      color = Color(0xFFC5CCC7),
                    )
                  }
                  if (noha.tags.isNotEmpty()) {
                    FlowRow(
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      noha.tags.forEach { tag ->
                        Surface(
                          shape = RoundedCornerShape(6.dp),
                          color = Color(0xFF273C33),
                        ) {
                          Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFBCEAD7),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                          )
                        }
                      }
                    }
                  }
                  if (noha.compressedSizeBytes > 0) {
                    Text(
                      text =
                        "${noha.imageWidth}×${noha.imageHeight} px • ${
                          ImageProcessor.formatBytes(noha.compressedSizeBytes.toInt())
                        }",
                      style = MaterialTheme.typography.labelSmall,
                      color = Color(0xFF939C96),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // Bottom Zoom & Reader Control Bar
    AnimatedVisibility(
      visible = hudVisible,
      enter = fadeIn() + slideInVertically { it },
      exit = fadeOut() + slideOutVertically { it },
      modifier = Modifier.align(Alignment.BottomCenter),
    ) {
      Surface(
        modifier =
          Modifier
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .navigationBarsPadding()
            .widthIn(max = 460.dp),
        shape = RoundedCornerShape(24.dp),
        color = Color(0xE6151917),
        tonalElevation = 4.dp,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          IconButton(
            onClick = { updateZoom(scale - 0.45f) },
            enabled = scale > 1.05f,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("reader_zoom_out"),
          ) {
            Icon(
              imageVector = Icons.Outlined.ZoomOut,
              contentDescription = "Zoom out",
              tint = if (scale > 1.05f) Color(0xFFEAE4D8) else Color(0xFF5D6560),
            )
          }

          Surface(
            onClick = { updateZoom(1f) },
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF232926),
            modifier = Modifier.minimumInteractiveComponentSize().testTag("reader_zoom_reset"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = "Reset zoom to 100%",
                tint = Color(0xFF74C8A8),
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "${(scale * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFEAE4D8),
                fontWeight = FontWeight.SemiBold,
              )
            }
          }

          IconButton(
            onClick = { updateZoom(scale + 0.45f) },
            enabled = scale < 4.95f,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("reader_zoom_in"),
          ) {
            Icon(
              imageVector = Icons.Outlined.ZoomIn,
              contentDescription = "Zoom in",
              tint = if (scale < 4.95f) Color(0xFFEAE4D8) else Color(0xFF5D6560),
            )
          }

          Spacer(modifier = Modifier.size(2.dp))

          IconButton(
            onClick = { lowGlareInvert = !lowGlareInvert },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("reader_invert_toggle"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Brightness4,
              contentDescription = "Toggle low-glare paper inversion",
              tint = if (lowGlareInvert) Color(0xFFD7AC6E) else Color(0xFFEAE4D8),
            )
          }

          IconButton(
            onClick = { hudVisible = false },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("reader_toggle_hud"),
          ) {
            Icon(
              imageVector = Icons.Outlined.VisibilityOff,
              contentDescription = "Hide reader controls",
              tint = Color(0xFFEAE4D8),
            )
          }
        }
      }
    }
  }
}
