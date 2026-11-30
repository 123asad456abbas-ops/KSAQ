package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.KalamCategory
import com.example.model.Noha
import com.example.model.UiState
import com.example.ui.components.EmptyArchiveState
import com.example.ui.components.NohaCard
import com.example.ui.components.SkeletonNohaList

@Composable
fun HomeNohasScreen(
  nohasState: UiState<List<Noha>>,
  bookmarkIds: Set<String>,
  selectedCategory: String,
  onSelectCategory: (String) -> Unit,
  onOpenReader: (Noha) -> Unit,
  onToggleBookmark: (Noha) -> Unit,
  isAdmin: Boolean,
  onGoToAdminUpload: () -> Unit,
) {
  when (nohasState) {
    is UiState.Loading -> {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 12.dp),
      ) {
        item {
          ArchiveHeroBanner(totalCount = null)
          Spacer(modifier = Modifier.height(12.dp))
        }
        item {
          SkeletonNohaList()
        }
      }
    }
    is UiState.Error -> {
      Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        EmptyArchiveState(
          title = "Unable to sync archive",
          subtitle = nohasState.message,
        )
      }
    }
    is UiState.Success -> {
      val allNohas = nohasState.data
      val categories =
        remember(allNohas) {
          val base = KalamCategory.entries.map { it.label }
          val custom =
            allNohas.map { it.kalamType }.filter { c -> base.none { it.equals(c, ignoreCase = true) } }
          (base + custom).distinct()
        }
      val filtered =
        remember(allNohas, selectedCategory) {
          if (selectedCategory == KalamCategory.ALL.label) allNohas
          else allNohas.filter { it.kalamType.equals(selectedCategory, ignoreCase = true) }
        }

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          ArchiveHeroBanner(totalCount = allNohas.size)
        }

        item {
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
          ) {
            items(categories) { category ->
              val selected = category.equals(selectedCategory, ignoreCase = true)
              FilterChip(
                selected = selected,
                onClick = { onSelectCategory(category) },
                label = { Text(category, style = MaterialTheme.typography.labelMedium) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                  ),
                modifier = Modifier.testTag("home_category_chip_$category"),
              )
            }
          }
        }

        if (filtered.isEmpty()) {
          item {
            EmptyArchiveState(
              title =
                if (allNohas.isEmpty()) "Karwan Archive Ready"
                else "No $selectedCategory items yet",
              subtitle =
                if (allNohas.isEmpty() && isAdmin)
                  "Open the Admin tab to upload the first handwritten or raw Noha page for the dasta."
                else if (allNohas.isEmpty())
                  "Nohas uploaded by Karwan-e-Ameer Qasim admins will appear here in real time."
                else "Try selecting All categories or searching across the archive.",
              icon = Icons.AutoMirrored.Outlined.MenuBook,
            )
            if (allNohas.isEmpty() && isAdmin) {
              Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = onGoToAdminUpload) {
                  Text("Go to Admin Upload")
                }
              }
            }
          }
        } else {
          items(filtered, key = { it.id }) { noha ->
            NohaCard(
              noha = noha,
              isBookmarked = bookmarkIds.contains(noha.id),
              onOpenReader = { onOpenReader(noha) },
              onToggleBookmark = { onToggleBookmark(noha) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ArchiveHeroBanner(totalCount: Int?) {
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(132.dp)
        .clip(MaterialTheme.shapes.large),
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_archive_banner),
      contentDescription = "Karwan-e-Ameer Qasim banner",
      modifier = Modifier.fillMaxSize(),
      contentScale = ContentScale.Crop,
    )
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(
            Brush.horizontalGradient(
              colors =
                listOf(
                  MaterialTheme.colorScheme.primary.copy(alpha = 0.90f),
                  MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                )
            )
          ),
    )
    Column(
      modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = "Karwan-e-Ameer Qasim",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onPrimary,
      )
      Text(
        text =
          if (totalCount != null) "$totalCount kalam pages synced live for the dasta"
          else "Syncing kalam archive...",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
      )
    }
  }
}

@Composable
fun SavedNohasScreen(
  nohasState: UiState<List<Noha>>,
  bookmarkIds: Set<String>,
  onOpenReader: (Noha) -> Unit,
  onToggleBookmark: (Noha) -> Unit,
) {
  when (nohasState) {
    is UiState.Loading -> SkeletonNohaList()
    is UiState.Error -> {
      Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        EmptyArchiveState(title = "Could not load saved Nohas", subtitle = nohasState.message)
      }
    }
    is UiState.Success -> {
      val saved =
        remember(nohasState.data, bookmarkIds) {
          nohasState.data.filter { bookmarkIds.contains(it.id) }
        }
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(
                text = "Saved Kalam",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = "${saved.size} bookmarked for quick majlis access",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        if (saved.isEmpty()) {
          item {
            EmptyArchiveState(
              title = "No saved Nohas yet",
              subtitle =
                "Tap the bookmark icon on any Noha card or inside the full-screen reader to keep it ready here.",
              icon = Icons.Outlined.BookmarkBorder,
            )
          }
        } else {
          items(saved, key = { it.id }) { noha ->
            NohaCard(
              noha = noha,
              isBookmarked = true,
              onOpenReader = { onOpenReader(noha) },
              onToggleBookmark = { onToggleBookmark(noha) },
            )
          }
        }
      }
    }
  }
}

@Composable
fun SearchNohasScreen(
  nohasState: UiState<List<Noha>>,
  bookmarkIds: Set<String>,
  searchQuery: String,
  selectedCategory: String,
  selectedOccasion: String,
  onSearchQueryChange: (String) -> Unit,
  onSelectCategory: (String) -> Unit,
  onSelectOccasion: (String) -> Unit,
  onClearFilters: () -> Unit,
  matchesFilter: (Noha, String, String, String) -> Boolean,
  onOpenReader: (Noha) -> Unit,
  onToggleBookmark: (Noha) -> Unit,
) {
  val allNohas = (nohasState as? UiState.Success)?.data ?: emptyList()

  val categories =
    remember(allNohas) {
      val base = KalamCategory.entries.map { it.label }
      val custom =
        allNohas.map { it.kalamType }.filter { c -> base.none { it.equals(c, ignoreCase = true) } }
      (base + custom).distinct()
    }

  val occasions =
    remember(allNohas) {
      listOf("All") +
        allNohas.map { it.occasion.trim() }.filter { it.isNotBlank() }.distinct().sorted()
    }

  val filtered =
    remember(allNohas, searchQuery, selectedCategory, selectedOccasion) {
      allNohas.filter { matchesFilter(it, searchQuery, selectedCategory, selectedOccasion) }
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        modifier = Modifier.fillMaxWidth().testTag("search_input"),
        placeholder = { Text("Search title, kalam, tags, year, or notes...") },
        leadingIcon = {
          Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(
              onClick = { onSearchQueryChange("") },
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(
                imageVector = Icons.Outlined.Clear,
                contentDescription = "Clear search",
              )
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
          ),
      )
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Category",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(categories) { cat ->
            FilterChip(
              selected = cat.equals(selectedCategory, ignoreCase = true),
              onClick = { onSelectCategory(cat) },
              label = { Text(cat, style = MaterialTheme.typography.labelMedium) },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primary,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
          }
        }
      }
    }

    if (occasions.size > 1) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Occasion",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(occasions) { occ ->
              FilterChip(
                selected = occ.equals(selectedOccasion, ignoreCase = true),
                onClick = { onSelectOccasion(occ) },
                label = { Text(occ, style = MaterialTheme.typography.labelMedium) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondary,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
                  ),
              )
            }
          }
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${filtered.size} matching ${if (filtered.size == 1) "Noha" else "Nohas"}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (searchQuery.isNotBlank() ||
          selectedCategory != KalamCategory.ALL.label ||
          selectedOccasion != "All"
        ) {
          TextButton(onClick = onClearFilters) {
            Text("Reset filters")
          }
        }
      }
    }

    when (nohasState) {
      is UiState.Loading -> item { SkeletonNohaList() }
      is UiState.Error -> {
        item {
          EmptyArchiveState(title = "Search unavailable", subtitle = nohasState.message)
        }
      }
      is UiState.Success -> {
        if (filtered.isEmpty()) {
          item {
            EmptyArchiveState(
              title = "No matching kalam found",
              subtitle = "Try another opening line, reciter note, tag, or clear active filters.",
              icon = Icons.Outlined.Search,
            )
          }
        } else {
          items(filtered, key = { it.id }) { noha ->
            NohaCard(
              noha = noha,
              isBookmarked = bookmarkIds.contains(noha.id),
              onOpenReader = { onOpenReader(noha) },
              onToggleBookmark = { onToggleBookmark(noha) },
            )
          }
        }
      }
    }
  }
}
