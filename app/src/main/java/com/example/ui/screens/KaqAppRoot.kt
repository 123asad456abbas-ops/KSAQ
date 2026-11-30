package com.example.ui.screens

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.KaqRepository
import com.example.data.ThemePreferencesRepository
import com.example.model.ThemePreference
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.theme.KaqTheme
import com.example.viewmodel.KaqViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_NOHAS = "nohas"
const val ROUTE_SAVED = "saved"
const val ROUTE_SEARCH = "search"
const val ROUTE_ADMIN = "admin"

private data class KaqNavTab(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

@Composable
fun KaqAppRoot(auth: FirebaseAuth = Firebase.auth) {
  val context = LocalContext.current
  val themeRepo = remember(context) { ThemePreferencesRepository(context.applicationContext) }
  val themePreference by
    themeRepo.themePreference.collectAsStateWithLifecycle(initialValue = ThemePreference.SYSTEM)
  val systemDark = isSystemInDarkTheme()
  val isDarkTheme =
    when (themePreference) {
      ThemePreference.SYSTEM -> systemDark
      ThemePreference.LIGHT -> false
      ThemePreference.DARK -> true
    }

  val scope = rememberCoroutineScope()
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

  KaqTheme(darkTheme = isDarkTheme) {
    val user = currentUser
    if (user == null) {
      AuthScreen(
        isDarkTheme = isDarkTheme,
        onToggleTheme = {
          val next = if (isDarkTheme) ThemePreference.LIGHT else ThemePreference.DARK
          scope.launch { themeRepo.setThemePreference(next) }
        },
        onAuthSuccess = {},
      )
    } else {
      val uid = user.uid
      key(uid) {
        KaqAuthenticatedShell(
          currentUserId = uid,
          isDarkTheme = isDarkTheme,
          themePreference = themePreference,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KaqAuthenticatedShell(
  currentUserId: String,
  isDarkTheme: Boolean,
  themePreference: ThemePreference,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val viewModel: KaqViewModel =
    viewModel(
      key = currentUserId,
      factory =
        viewModelFactory {
          initializer {
            val app =
              checkNotNull(this[APPLICATION_KEY]) {
                "APPLICATION_KEY missing from CreationExtras"
              }
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            KaqViewModel(
              repository = KaqRepository(db),
              themePrefs = ThemePreferencesRepository(app),
              currentUserId = currentUserId,
            )
          }
        },
    )

  val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
  val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
  val nohasState by viewModel.nohasState.collectAsStateWithLifecycle()
  val bookmarkIds by viewModel.bookmarkIds.collectAsStateWithLifecycle()
  val usersState by viewModel.allUsersState.collectAsStateWithLifecycle()
  val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
  val selectedOccasion by viewModel.selectedOccasion.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val activeReaderNohaId by viewModel.activeReaderNohaId.collectAsStateWithLifecycle()
  val activeReaderPageState by viewModel.activeReaderPageState.collectAsStateWithLifecycle()
  val uploadState by viewModel.uploadState.collectAsStateWithLifecycle()
  val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(bannerMessage) {
    bannerMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearBannerMessage()
    }
  }

  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_NOHAS

  // Route Guard: if an active admin is demoted in real time while on Admin tab, redirect out
  LaunchedEffect(isAdmin, currentRoute) {
    if (!isAdmin && currentRoute == ROUTE_ADMIN) {
      navController.navigate(ROUTE_NOHAS) {
        popUpTo(ROUTE_NOHAS) { inclusive = true }
        launchSingleTop = true
      }
    }
  }

  val tabs =
    remember(isAdmin) {
      buildList {
        add(
          KaqNavTab(
            route = ROUTE_NOHAS,
            label = "Nohas",
            selectedIcon = Icons.AutoMirrored.Filled.MenuBook,
            unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
          )
        )
        add(
          KaqNavTab(
            route = ROUTE_SAVED,
            label = "Saved",
            selectedIcon = Icons.Filled.Bookmark,
            unselectedIcon = Icons.Outlined.BookmarkBorder,
          )
        )
        add(
          KaqNavTab(
            route = ROUTE_SEARCH,
            label = "Search",
            selectedIcon = Icons.Filled.Search,
            unselectedIcon = Icons.Outlined.Search,
          )
        )
        if (isAdmin) {
          add(
            KaqNavTab(
              route = ROUTE_ADMIN,
              label = "Admin",
              selectedIcon = Icons.Filled.AdminPanelSettings,
              unselectedIcon = Icons.Outlined.AdminPanelSettings,
            )
          )
        }
      }
    }

  var showProfileDialog by remember { mutableStateOf(false) }

  fun navigateTab(route: String) {
    if (route == ROUTE_ADMIN && !isAdmin) return
    navController.navigate(route) {
      popUpTo(ROUTE_NOHAS) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isExpandedWidth = maxWidth >= 600.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        TopAppBar(
          colors =
            TopAppBarDefaults.topAppBarColors(
              containerColor = MaterialTheme.colorScheme.surface,
              titleContentColor = MaterialTheme.colorScheme.onSurface,
            ),
          title = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary,
              ) {
                Text(
                  text = "KAQ",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onPrimary,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                )
              }
              Column {
                Text(
                  text = "Karwan-e-Ameer Qasim",
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = if (isAdmin) "Admin Mode" else "Member",
                  style = MaterialTheme.typography.labelSmall,
                  color =
                    if (isAdmin) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          },
          actions = {
            IconButton(
              onClick = { viewModel.cycleThemeQuickly(isDarkTheme) },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("top_theme_toggle"),
            ) {
              Icon(
                imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                contentDescription =
                  if (isDarkTheme) "Switch to Light Mode" else "Switch to Low-Glare Dark Mode",
              )
            }
            IconButton(
              onClick = { showProfileDialog = true },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("profile_menu_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = "Account and settings",
              )
            }
          },
        )
      },
      bottomBar = {
        if (!isExpandedWidth) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            windowInsets = WindowInsets(0, 0, 0, 0),
            modifier = Modifier.navigationBarsPadding(),
          ) {
            tabs.forEach { tab ->
              val selected = currentRoute == tab.route
              NavigationBarItem(
                selected = selected,
                onClick = { navigateTab(tab.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("nav_tab_${tab.route}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
      ) {
        if (isExpandedWidth) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxHeight(),
          ) {
            Spacer(modifier = Modifier.height(12.dp))
            tabs.forEach { tab ->
              val selected = currentRoute == tab.route
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTab(tab.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                  )
                },
                label = { Text(tab.label) },
                modifier = Modifier.testTag("rail_tab_${tab.route}"),
              )
            }
          }
        }

        Box(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          contentAlignment = Alignment.TopCenter,
        ) {
          Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
            NavHost(
              navController = navController,
              startDestination = ROUTE_NOHAS,
            ) {
              composable(ROUTE_NOHAS) {
                HomeNohasScreen(
                  nohasState = nohasState,
                  bookmarkIds = bookmarkIds,
                  selectedCategory = selectedCategory,
                  onSelectCategory = viewModel::setCategoryFilter,
                  onOpenReader = { noha -> viewModel.openReader(noha.id) },
                  onToggleBookmark = { noha -> viewModel.toggleBookmark(noha.id) },
                  isAdmin = isAdmin,
                  onGoToAdminUpload = { navigateTab(ROUTE_ADMIN) },
                )
              }

              composable(ROUTE_SAVED) {
                SavedNohasScreen(
                  nohasState = nohasState,
                  bookmarkIds = bookmarkIds,
                  onOpenReader = { noha -> viewModel.openReader(noha.id) },
                  onToggleBookmark = { noha -> viewModel.toggleBookmark(noha.id) },
                )
              }

              composable(ROUTE_SEARCH) {
                SearchNohasScreen(
                  nohasState = nohasState,
                  bookmarkIds = bookmarkIds,
                  searchQuery = searchQuery,
                  selectedCategory = selectedCategory,
                  selectedOccasion = selectedOccasion,
                  onSearchQueryChange = viewModel::setSearchQuery,
                  onSelectCategory = viewModel::setCategoryFilter,
                  onSelectOccasion = viewModel::setOccasionFilter,
                  onClearFilters = viewModel::clearSearchFilters,
                  matchesFilter = viewModel::matchesFilter,
                  onOpenReader = { noha -> viewModel.openReader(noha.id) },
                  onToggleBookmark = { noha -> viewModel.toggleBookmark(noha.id) },
                )
              }

              composable(ROUTE_ADMIN) {
                AdminScreen(
                  isAdmin = isAdmin,
                  currentUserId = currentUserId,
                  nohasState = nohasState,
                  usersState = usersState,
                  uploadState = uploadState,
                  onResetUploadState = viewModel::resetUploadState,
                  onSaveNoha = { editing, title, kalamType, occasion, year, notes, tagsRaw, uri, url, optimize, onDone ->
                    viewModel.saveNoha(
                      context = context,
                      editingNoha = editing,
                      title = title,
                      kalamType = kalamType,
                      occasion = occasion,
                      year = year,
                      notes = notes,
                      tagsRaw = tagsRaw,
                      selectedImageUri = uri,
                      externalImageUrl = url,
                      optimizeForMobile = optimize,
                      onDone = onDone,
                    )
                  },
                  onDeleteNoha = viewModel::deleteNoha,
                  onToggleUserRole = viewModel::toggleUserAdminRole,
                  onOpenReader = { noha -> viewModel.openReader(noha.id) },
                )
              }
            }
          }
        }
      }
    }

    // Full-Screen Distraction-Free Noha Image Reader
    if (activeReaderNohaId != null) {
      val activeNoha =
        (nohasState as? UiState.Success)?.data?.firstOrNull { it.id == activeReaderNohaId }
      NohaReaderScreen(
        noha = activeNoha,
        pageState = activeReaderPageState,
        isBookmarked = bookmarkIds.contains(activeReaderNohaId),
        onToggleBookmark = { activeReaderNohaId?.let(viewModel::toggleBookmark) },
        onClose = viewModel::closeReader,
      )
    }
  }

  if (showProfileDialog) {
    ProfileSettingsDialog(
      profile = userProfile,
      isAdmin = isAdmin,
      themePreference = themePreference,
      onSelectTheme = viewModel::setThemePreference,
      onSignOut = {
        showProfileDialog = false
        signOut(
          credentialManager = credentialManager,
          scope = scope,
        )
      },
      onDismiss = { showProfileDialog = false },
    )
  }
}

@Composable
private fun ProfileSettingsDialog(
  profile: UserProfile?,
  isAdmin: Boolean,
  themePreference: ThemePreference,
  onSelectTheme: (ThemePreference) -> Unit,
  onSignOut: () -> Unit,
  onDismiss: () -> Unit,
) {
  val authUser = Firebase.auth.currentUser
  val displayName = profile?.displayName?.ifBlank { null } ?: authUser?.displayName ?: "KAQ Member"
  val email = profile?.email?.ifBlank { null } ?: authUser?.email ?: ""

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          modifier = Modifier.size(44.dp),
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = displayName.take(1).uppercase(),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
        Column {
          Text(
            text = displayName,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (email.isNotBlank()) {
            Text(
              text = email,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color =
            if (isAdmin) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Dasta Role", style = MaterialTheme.typography.labelLarge)
            Text(
              text = if (isAdmin) "Admin" else "Member",
              style = MaterialTheme.typography.labelLarge,
              color =
                if (isAdmin) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        HorizontalDivider()

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Appearance",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            val prefs = ThemePreference.entries
            prefs.forEachIndexed { idx, pref ->
              SegmentedButton(
                selected = themePreference == pref,
                onClick = { onSelectTheme(pref) },
                shape = SegmentedButtonDefaults.itemShape(index = idx, count = prefs.size),
              ) {
                Text(
                  text =
                    when (pref) {
                      ThemePreference.SYSTEM -> "Auto"
                      ThemePreference.LIGHT -> "Light"
                      ThemePreference.DARK -> "Dark"
                    },
                  style = MaterialTheme.typography.labelSmall,
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onSignOut,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
          ),
        modifier = Modifier.testTag("sign_out_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Outlined.Logout,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Sign out")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Close")
      }
    },
  )
}
