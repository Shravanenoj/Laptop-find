package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.data.AccountRepository
import com.example.data.LaptopCatalogRepository
import com.example.data.PriceDateHelper
import com.example.model.Laptop
import com.example.ui.components.FilterSheetCallbacks
import com.example.ui.components.LaptopPriceDatePickerDialog
import com.example.ui.components.PreOrderLaptopDialog
import com.example.ui.components.RequireAccountDialog
import com.example.ui.components.SavePriceDateDialog
import com.example.ui.screens.AccountSignedInScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CompareScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.LaptopDetailScreen
import com.example.ui.screens.SavedScreen
import com.example.viewmodel.AccountViewModel
import com.example.viewmodel.LaptopFinderViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.example.ui.components.AccessoryQuickDetailDialog
import com.example.ui.components.CatEasterEggOverlay
import com.example.ui.components.DirectAccessoryCheckoutDialog
import com.example.ui.components.DirectLaptopBundleCheckoutDialog
import com.example.ui.components.PlacedAccessoryReceipt
import com.example.ui.components.PlacedLaptopBundleReceipt
import com.example.ui.components.UpgradeAppIdeaDialog
import com.example.ui.screens.AccessoriesScreen
import com.example.ui.screens.AiAdvisorScreen
import com.example.ui.screens.UpgradeAndSubmitScreen
import com.example.ui.screens.UsedLaptopsScreen
import com.example.viewmodel.AccessoriesViewModel
import com.example.viewmodel.AiAdvisorViewModel
import com.example.viewmodel.AppUpgradePlannerViewModel
import com.example.viewmodel.CheckedComputerResult
import com.example.viewmodel.UpgradeCenterViewModel
import com.example.viewmodel.UsedLaptopsViewModel
import kotlinx.coroutines.flow.firstOrNull

object Routes {
    const val EXPLORE = "explore"
    const val USED_LAPTOPS = "used_laptops"
    const val ACCESSORIES = "accessories"
    const val COMPARE = "compare"
    const val SAVED = "saved"
    const val AI_ADVISOR = "ai_advisor"
    const val ACCOUNT = "account"
    const val DETAIL = "detail/{laptopId}"
    const val UPGRADE_CENTER = "upgrade_center?laptopId={laptopId}"
    fun detail(laptopId: String) = "detail/$laptopId"
    fun upgradeCenter(laptopId: String? = null) =
        if (laptopId.isNullOrBlank()) "upgrade_center" else "upgrade_center?laptopId=$laptopId"
}

private data class TopTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private sealed interface PendingAccountAction {
    data class SaveDate(val laptop: Laptop?) : PendingAccountAction
    data class PreOrder(val laptop: Laptop) : PendingAccountAction
    data class SaveSubmitted(
        val checked: CheckedComputerResult,
        val addedToCatalog: Boolean
    ) : PendingAccountAction
}

@Composable
fun LaptopScoutApp(
    isDarkMode: Boolean = false,
    onToggleDarkMode: (Boolean) -> Unit = {},
    viewModel: LaptopFinderViewModel = viewModel()
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = { currentUser = Firebase.auth.currentUser },
            scope = scope
        )
    }

    val accessoriesViewModel: AccessoriesViewModel = viewModel()
    val accessoriesState by accessoriesViewModel.uiState.collectAsStateWithLifecycle()
    val usedLaptopsViewModel: UsedLaptopsViewModel = viewModel()
    val usedLaptopsState by usedLaptopsViewModel.uiState.collectAsStateWithLifecycle()
    val upgradeCenterViewModel: UpgradeCenterViewModel = viewModel()
    val appUpgradePlannerViewModel: AppUpgradePlannerViewModel = viewModel()
    val appUpgradePlannerState by appUpgradePlannerViewModel.plannerState.collectAsStateWithLifecycle()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val upgradeLaptopArg = navBackStackEntry?.arguments?.getString("laptopId")
    val isSubScreenRoute = currentDestination?.route?.startsWith("detail/") == true ||
        (currentDestination?.route?.startsWith("upgrade_center") == true && !upgradeLaptopArg.isNullOrBlank())

    val snackbarHostState = remember { SnackbarHostState() }

    var showSimpleTips by remember { mutableStateOf(true) }
    var showUpgradeAppDialog by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<PendingAccountAction?>(null) }
    var showRequireAuthPrompt by remember { mutableStateOf<PendingAccountAction?>(null) }
    var showPreOrderDatePicker by remember { mutableStateOf(false) }
    var isPlacingAccessoryOrder by remember { mutableStateOf(false) }
    var placedAccessoryReceipt by remember { mutableStateOf<PlacedAccessoryReceipt?>(null) }
    var directLaptopCheckoutTarget by remember { mutableStateOf<Pair<Laptop, String?>?>(null) }
    var lastBundleLaptop by remember { mutableStateOf<Laptop?>(null) }
    var isPlacingLaptopBundleOrder by remember { mutableStateOf(false) }
    var placedLaptopBundleReceipt by remember { mutableStateOf<PlacedLaptopBundleReceipt?>(null) }

    // Sync any submitted laptops marked as addedToCatalog back into the live catalog when user signs in
    LaunchedEffect(currentUser?.uid) {
        val uid = currentUser?.uid ?: return@LaunchedEffect
        runCatching {
            val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
            val list = AccountRepository(db).observeSubmittedLaptops(uid).firstOrNull().orEmpty()
            list.filter { it.addedToCatalog }.forEach { sub ->
                LaptopCatalogRepository.addCustomLaptop(
                    UpgradeCenterViewModel.rebuildLaptopFromSubmitted(sub)
                )
            }
        }
    }

    val tabs = remember {
        listOf(
            TopTab(
                route = Routes.EXPLORE,
                label = "Find",
                selectedIcon = Icons.Filled.LaptopMac,
                unselectedIcon = Icons.Outlined.LaptopMac,
                testTag = "nav_tab_find"
            ),
            TopTab(
                route = Routes.USED_LAPTOPS,
                label = "Used",
                selectedIcon = Icons.Filled.LocalOffer,
                unselectedIcon = Icons.Outlined.LocalOffer,
                testTag = "nav_tab_used"
            ),
            TopTab(
                route = Routes.ACCESSORIES,
                label = "Accessories",
                selectedIcon = Icons.Filled.ShoppingBag,
                unselectedIcon = Icons.Outlined.ShoppingBag,
                testTag = "nav_tab_accessories"
            ),
            TopTab(
                route = Routes.COMPARE,
                label = "Compare",
                selectedIcon = Icons.AutoMirrored.Filled.CompareArrows,
                unselectedIcon = Icons.AutoMirrored.Filled.CompareArrows,
                testTag = "nav_tab_compare"
            ),
            TopTab(
                route = Routes.SAVED,
                label = "Saved",
                selectedIcon = Icons.Filled.Bookmark,
                unselectedIcon = Icons.Outlined.BookmarkBorder,
                testTag = "nav_tab_saved"
            ),
            TopTab(
                route = Routes.upgradeCenter(),
                label = "Benchmark",
                selectedIcon = Icons.Filled.Speed,
                unselectedIcon = Icons.Filled.Speed,
                testTag = "nav_tab_benchmark"
            ),
            TopTab(
                route = Routes.ACCOUNT,
                label = "Account",
                selectedIcon = Icons.Filled.AccountCircle,
                unselectedIcon = Icons.Outlined.AccountCircle,
                testTag = "nav_tab_account"
            )
        )
    }

    val onToggleCompareWithFeedback: (String) -> Unit = { id ->
        val ok = viewModel.toggleCompare(id)
        if (!ok) {
            scope.launch {
                snackbarHostState.showSnackbar("You can compare up to 10 laptops at once.")
            }
        }
    }

    val filterCallbacks = remember(viewModel) {
        FilterSheetCallbacks(
            onSelectBrand = viewModel::selectBrand,
            onSelectFormFactor = viewModel::selectFormFactor,
            onSelectReleaseGeneration = viewModel::selectReleaseGeneration,
            onSelectChip = viewModel::selectChipBrand,
            onUpdatePriceRange = viewModel::updatePriceRange,
            onSelectRamSize = viewModel::selectRamSize,
            onSelectRamType = viewModel::selectRamType,
            onSelectStorageType = viewModel::selectStorageType,
            onSelectStorageCapacity = viewModel::selectStorageCapacity,
            onSelectDurability = viewModel::selectDurabilityTier,
            onSelectFixability = viewModel::selectFixabilityTier,
            onSelectScreenSize = viewModel::selectScreenSize,
            onSelectDisplayPanel = viewModel::selectDisplayPanel,
            onSelectRefreshRate = viewModel::selectRefreshRate,
            onSelectWeightTier = viewModel::selectWeightTier,
            onSelectGraphics = viewModel::selectGraphicsType,
            onSelectOs = viewModel::selectOsType,
            onSelectBattery = viewModel::selectBatteryTier,
            onSelectStore = viewModel::selectStore,
            onToggleInStockOnly = viewModel::toggleInStockOnly,
            onToggleUpgradeableRam = viewModel::toggleUpgradeableRam,
            onToggleUpgradeableStorage = viewModel::toggleUpgradeableStorage,
            onToggleTouchscreen = viewModel::toggleTouchscreen,
            onToggleBacklitKeyboard = viewModel::toggleBacklitKeyboard,
            onToggleThunderboltUsb4 = viewModel::toggleThunderboltUsb4,
            onToggleFullPorts = viewModel::toggleFullPorts,
            onToggleCopilotAiNpu = viewModel::toggleCopilotAiNpu,
            onToggleSingleStoreListings = viewModel::toggleSingleStoreListings,
            onResetAll = viewModel::resetAllFilters
        )
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun triggerAccountAction(action: PendingAccountAction) {
        if (currentUser == null) {
            showRequireAuthPrompt = action
        } else {
            pendingAction = action
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp && !isSubScreenRoute

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && !isSubScreenRoute) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            tabs.forEach { tab ->
                                val selected = if (tab.route == Routes.upgradeCenter()) {
                                    currentDestination?.route?.startsWith("upgrade_center") == true
                                } else {
                                    currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                }
                                val badgeCount = when (tab.route) {
                                    Routes.ACCESSORIES -> accessoriesState.totalCartCount
                                    Routes.COMPARE -> uiState.compareIds.size
                                    Routes.SAVED -> uiState.savedIds.size
                                    else -> 0
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (badgeCount > 0) {
                                                    Badge { Text("$badgeCount") }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            tabs.forEach { tab ->
                                val selected = if (tab.route == Routes.upgradeCenter()) {
                                    currentDestination?.route?.startsWith("upgrade_center") == true
                                } else {
                                    currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                }
                                val badgeCount = when (tab.route) {
                                    Routes.ACCESSORIES -> accessoriesState.totalCartCount
                                    Routes.COMPARE -> uiState.compareIds.size
                                    Routes.SAVED -> uiState.savedIds.size
                                    else -> 0
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (badgeCount > 0) {
                                                    Badge { Text("$badgeCount") }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        }
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = Routes.EXPLORE,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(Routes.EXPLORE) {
                            ExploreScreen(
                                uiState = uiState,
                                filterCallbacks = filterCallbacks,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSelectSort = viewModel::selectSortOption,
                                onClearSpecsKeepBudget = viewModel::clearSpecsKeepBudget,
                                onOpenLaptopDetail = { id -> navController.navigate(Routes.detail(id)) },
                                onToggleSave = viewModel::toggleSaved,
                                onToggleCompare = onToggleCompareWithFeedback,
                                onRequestThumbnail = viewModel::ensureStoreThumbnail,
                                onSelectPriceDate = viewModel::selectPriceDate,
                                onResetToToday = viewModel::resetToToday,
                                onSaveDateClick = {
                                    triggerAccountAction(PendingAccountAction.SaveDate(laptop = null))
                                },
                                onAskAiAdvisorClick = {
                                    navigateToTab(Routes.AI_ADVISOR)
                                },
                                onBuyDirectly = { laptop ->
                                    lastBundleLaptop = laptop
                                    placedLaptopBundleReceipt = null
                                    directLaptopCheckoutTarget = laptop to null
                                },
                                onPreOrder = { laptop ->
                                    triggerAccountAction(PendingAccountAction.PreOrder(laptop = laptop))
                                },
                                onOpenUsedLaptops = {
                                    navigateToTab(Routes.USED_LAPTOPS)
                                },
                                isDarkMode = isDarkMode,
                                onToggleDarkMode = onToggleDarkMode
                            )
                        }
                    composable(Routes.USED_LAPTOPS) {
                        UsedLaptopsScreen(
                            uiState = usedLaptopsState,
                            storeThumbnails = uiState.storeThumbnails,
                            fetchingThumbnailIds = uiState.fetchingThumbnailIds,
                            thumbnailVerificationErrors = uiState.thumbnailVerificationErrors,
                            showSimpleTips = showSimpleTips,
                            onSearchQueryChange = usedLaptopsViewModel::updateSearchQuery,
                            onSelectCondition = usedLaptopsViewModel::selectConditionGrade,
                            onSelectMaxPrice = usedLaptopsViewModel::selectMaxPrice,
                            onToggleTrustedOnly = usedLaptopsViewModel::toggleTrustedOnly,
                            onToggleEasyToFix = usedLaptopsViewModel::toggleEasyToFix,
                            onSelectSortOption = usedLaptopsViewModel::selectSortOption,
                            onResetFilters = usedLaptopsViewModel::resetFilters,
                            onOpenUsedDetail = usedLaptopsViewModel::openUsedDetail,
                            onDismissUsedDetail = usedLaptopsViewModel::dismissUsedDetail,
                            onRequestThumbnail = viewModel::ensureStoreThumbnail,
                            onRetryThumbnail = viewModel::retryStoreThumbnail,
                            onBuyDirectlyAtStore = { laptop, store ->
                                lastBundleLaptop = laptop
                                placedLaptopBundleReceipt = null
                                directLaptopCheckoutTarget = laptop to store
                            },
                            onPreOrder = { laptop ->
                                triggerAccountAction(PendingAccountAction.PreOrder(laptop = laptop))
                            }
                        )
                    }
                    composable(Routes.ACCESSORIES) {
                        AccessoriesScreen(
                            uiState = accessoriesState,
                            onSelectCategory = accessoriesViewModel::selectCategory,
                            onSearchQueryChange = accessoriesViewModel::updateSearchQuery,
                            onSelectBrand = accessoriesViewModel::selectBrand,
                            onSelectSort = accessoriesViewModel::selectSortOption,
                            onSelectMaxPrice = accessoriesViewModel::selectMaxPrice,
                            onResetFilters = accessoriesViewModel::resetFilters,
                            onIncrementCart = accessoriesViewModel::incrementCart,
                            onDecrementCart = accessoriesViewModel::decrementCart,
                            onBuyNow = { acc ->
                                placedAccessoryReceipt = null
                                accessoriesViewModel.startDirectBuyNow(acc)
                            },
                            onOpenCartCheckout = {
                                placedAccessoryReceipt = null
                                accessoriesViewModel.openCartCheckout()
                            },
                            onOpenDetail = accessoriesViewModel::openAccessoryDetail
                        )
                    }
                    composable(Routes.COMPARE) {
                        CompareScreen(
                            compareLaptops = uiState.compareLaptops,
                            storeThumbnails = uiState.storeThumbnails,
                            fetchingThumbnailIds = uiState.fetchingThumbnailIds,
                            onRequestThumbnail = viewModel::ensureStoreThumbnail,
                            onOpenLaptopDetail = { id -> navController.navigate(Routes.detail(id)) },
                            onRemoveCompare = { id -> viewModel.toggleCompare(id) },
                            onClearCompare = viewModel::clearCompare,
                            onGoToExplore = { navigateToTab(Routes.EXPLORE) }
                        )
                    }
                    composable(Routes.SAVED) {
                        SavedScreen(
                            savedLaptops = uiState.savedLaptops,
                            compareIds = uiState.compareIds,
                            storeThumbnails = uiState.storeThumbnails,
                            fetchingThumbnailIds = uiState.fetchingThumbnailIds,
                            onRequestThumbnail = viewModel::ensureStoreThumbnail,
                            isDurabilityPrioritized = uiState.isDurabilityPrioritized,
                            onOpenLaptopDetail = { id -> navController.navigate(Routes.detail(id)) },
                            onToggleSave = viewModel::toggleSaved,
                            onToggleCompare = onToggleCompareWithFeedback,
                            onGoToExplore = { navigateToTab(Routes.EXPLORE) },
                            onPreOrder = { laptop ->
                                triggerAccountAction(PendingAccountAction.PreOrder(laptop = laptop))
                            }
                        )
                    }
                    composable(Routes.AI_ADVISOR) {
                        val advisorViewModel: AiAdvisorViewModel = viewModel()
                        AiAdvisorScreen(
                            totalCatalogCount = uiState.totalCatalogCount,
                            storeThumbnails = uiState.storeThumbnails,
                            fetchingThumbnailIds = uiState.fetchingThumbnailIds,
                            onRequestThumbnail = viewModel::ensureStoreThumbnail,
                            onOpenLaptopDetail = { id -> navController.navigate(Routes.detail(id)) },
                            advisorViewModel = advisorViewModel
                        )
                    }
                    composable(Routes.ACCOUNT) {
                        val user = currentUser
                        if (user == null) {
                            AuthScreen(
                                formattedSelectedDate = uiState.formattedSelectedDate,
                                onAuthSuccess = {
                                    currentUser = Firebase.auth.currentUser
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Signed in with Google / Gmail.")
                                    }
                                },
                                onOpenUpgradeAppDialog = { showUpgradeAppDialog = true },
                                isDarkMode = isDarkMode,
                                onToggleDarkMode = onToggleDarkMode,
                                showSimpleTips = showSimpleTips,
                                onToggleSimpleTips = { showSimpleTips = it }
                            )
                        } else {
                            key(user.uid) {
                                val accountViewModel: AccountViewModel = viewModel(
                                    key = user.uid,
                                    factory = viewModelFactory {
                                        initializer {
                                            val app = checkNotNull(this[APPLICATION_KEY])
                                            val db = FirebaseFirestore.getInstance(
                                                app.getString(R.string.firestore_database_id)
                                            )
                                            AccountViewModel(
                                                repository = AccountRepository(db),
                                                currentUserId = user.uid,
                                                currentUser = user
                                            )
                                        }
                                    }
                                )
                                val profileState by accountViewModel.profileState.collectAsStateWithLifecycle()
                                val savedDatesState by accountViewModel.savedDatesState.collectAsStateWithLifecycle()
                                val preOrdersState by accountViewModel.preOrdersState.collectAsStateWithLifecycle()
                                val accessoryOrdersState by accountViewModel.accessoryOrdersState.collectAsStateWithLifecycle()
                                val submittedLaptopsState by accountViewModel.submittedLaptopsState.collectAsStateWithLifecycle()
                                val appUpgradesState by accountViewModel.appUpgradesState.collectAsStateWithLifecycle()
                                val isMutating by accountViewModel.isMutating.collectAsStateWithLifecycle()

                                AccountSignedInScreen(
                                    firebaseUser = user,
                                    profileState = profileState,
                                    savedDatesState = savedDatesState,
                                    preOrdersState = preOrdersState,
                                    accessoryOrdersState = accessoryOrdersState,
                                    submittedLaptopsState = submittedLaptopsState,
                                    appUpgradesState = appUpgradesState,
                                    formattedSelectedDate = uiState.formattedSelectedDate,
                                    isMutating = isMutating,
                                    isDarkMode = isDarkMode,
                                    onToggleDarkMode = onToggleDarkMode,
                                    showSimpleTips = showSimpleTips,
                                    onToggleSimpleTips = { showSimpleTips = it },
                                    onSaveCurrentDateClick = {
                                        pendingAction = PendingAccountAction.SaveDate(laptop = null)
                                    },
                                    onApplySavedDate = { dateMillis ->
                                        viewModel.selectPriceDate(dateMillis)
                                        navigateToTab(Routes.EXPLORE)
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                "Showing prices for ${PriceDateHelper.formatDateLabel(dateMillis, uiState.todayDateMillis)}"
                                            )
                                        }
                                    },
                                    onDeleteSavedDate = { dateId ->
                                        accountViewModel.deleteSavedDate(dateId) { result ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    result.exceptionOrNull()?.localizedMessage ?: "Saved date removed"
                                                )
                                            }
                                        }
                                    },
                                    onOpenLaptopDetail = { id -> navController.navigate(Routes.detail(id)) },
                                    onCancelPreOrder = { preOrderId ->
                                        accountViewModel.cancelPreOrder(preOrderId) { result ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    result.exceptionOrNull()?.localizedMessage ?: "Pre-order cancelled"
                                                )
                                            }
                                        }
                                    },
                                    onDeletePreOrder = { preOrderId ->
                                        accountViewModel.deletePreOrder(preOrderId) { result ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    result.exceptionOrNull()?.localizedMessage ?: "Pre-order removed"
                                                )
                                            }
                                        }
                                    },
                                    onBrowseLaptops = { navigateToTab(Routes.EXPLORE) },
                                    onBrowseAccessories = { navigateToTab(Routes.ACCESSORIES) },
                                    onOpenUpgradeCenter = { navController.navigate(Routes.upgradeCenter()) },
                                    onOpenUpgradeAppDialog = { showUpgradeAppDialog = true },
                                    onMarkAppUpgradeApplied = { upgradeId ->
                                        accountViewModel.markAppUpgradeApplied(upgradeId) { result ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    result.exceptionOrNull()?.localizedMessage ?: "Marked upgrade plan applied"
                                                )
                                            }
                                        }
                                    },
                                    onDeleteAppUpgrade = { upgradeId ->
                                        accountViewModel.deleteAppUpgrade(upgradeId) { result ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    result.exceptionOrNull()?.localizedMessage ?: "Upgrade plan removed"
                                                )
                                            }
                                        }
                                    },
                                    onCancelAccessoryOrder = { orderId ->
                                        accountViewModel.cancelAccessoryOrder(orderId) { result ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    result.exceptionOrNull()?.localizedMessage ?: "Accessory order cancelled"
                                                )
                                            }
                                        }
                                    },
                                    onDeleteAccessoryOrder = { orderId ->
                                        accountViewModel.deleteAccessoryOrder(orderId) { result ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    result.exceptionOrNull()?.localizedMessage ?: "Accessory order removed"
                                                )
                                            }
                                        }
                                    },
                                    onAddSubmittedToCatalog = { sub ->
                                        val rebuilt = UpgradeCenterViewModel.rebuildLaptopFromSubmitted(sub)
                                        LaptopCatalogRepository.addCustomLaptop(rebuilt)
                                        accountViewModel.markSubmittedLaptopAdded(sub.id, true) { result ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    result.exceptionOrNull()?.localizedMessage
                                                        ?: "${sub.laptopName} added to app catalog!"
                                                )
                                            }
                                        }
                                    },
                                    onDeleteSubmittedLaptop = { subId ->
                                        accountViewModel.deleteSubmittedLaptop(subId) { result ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    result.exceptionOrNull()?.localizedMessage ?: "Submitted computer removed"
                                                )
                                            }
                                        }
                                    },
                                    onAccountSwitched = {
                                        val switchedUser = Firebase.auth.currentUser
                                        currentUser = switchedUser
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                "Switched to ${switchedUser?.email ?: "Google account"}"
                                            )
                                        }
                                    },
                                    onSignedOut = {
                                        pendingAction = null
                                        currentUser = null
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Signed out")
                                        }
                                    }
                                )
                            }
                        }
                    }
                    composable(
                        route = Routes.DETAIL,
                        arguments = listOf(navArgument("laptopId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val laptopId = backStackEntry.arguments?.getString("laptopId").orEmpty()
                        val laptop = uiState.allLaptopsForDate.find { it.id == laptopId }
                            ?: LaptopCatalogRepository.getLaptopByIdForDate(
                                id = laptopId,
                                selectedUtcMillis = uiState.selectedDateMillis,
                                todayUtcMillis = uiState.todayDateMillis
                            )
                        if (laptop != null) {
                            LaptopDetailScreen(
                                laptop = laptop,
                                cachedThumbnail = uiState.storeThumbnails[laptop.id],
                                isFetchingThumbnail = laptop.id in uiState.fetchingThumbnailIds,
                                formattedSelectedDate = uiState.formattedSelectedDate,
                                isViewingToday = uiState.isViewingToday,
                                activeSaleWindowTag = uiState.activeSaleWindowTag,
                                selectedDateMillis = uiState.selectedDateMillis,
                                todayDateMillis = uiState.todayDateMillis,
                                isSaved = laptop.id in uiState.savedIds,
                                isInCompare = laptop.id in uiState.compareIds,
                                onBack = { navController.popBackStack() },
                                onToggleSave = { viewModel.toggleSaved(laptop.id) },
                                onToggleCompare = { onToggleCompareWithFeedback(laptop.id) },
                                onRequestThumbnail = { viewModel.ensureStoreThumbnail(laptop) },
                                onRetryThumbnail = { viewModel.retryStoreThumbnail(laptop) },
                                onSelectPriceDate = viewModel::selectPriceDate,
                                onResetToToday = viewModel::resetToToday,
                                onSaveDateClick = {
                                    triggerAccountAction(PendingAccountAction.SaveDate(laptop = laptop))
                                },
                                onPreOrderClick = {
                                    triggerAccountAction(PendingAccountAction.PreOrder(laptop = laptop))
                                },
                                onBuyDirectlyAtStore = { chosenStore ->
                                    lastBundleLaptop = laptop
                                    placedLaptopBundleReceipt = null
                                    directLaptopCheckoutTarget = laptop to chosenStore
                                },
                                onOpenUpgradeCenter = { id ->
                                    navController.navigate(Routes.upgradeCenter(id))
                                },
                                showSimpleTips = showSimpleTips,
                                thumbnailVerificationError = uiState.thumbnailVerificationErrors[laptop.id]
                            )
                        }
                    }
                    composable(
                        route = Routes.UPGRADE_CENTER,
                        arguments = listOf(
                            navArgument("laptopId") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        )
                    ) { backStackEntry ->
                        val initialId = backStackEntry.arguments?.getString("laptopId")
                        UpgradeAndSubmitScreen(
                            upgradeViewModel = upgradeCenterViewModel,
                            initialLaptopId = initialId,
                            allCatalogLaptops = uiState.allLaptopsForDate,
                            firebaseUser = currentUser,
                            showSimpleTips = showSimpleTips,
                            isMutatingAccount = pendingAction is PendingAccountAction.SaveSubmitted,
                            onSaveCheckedToAccount = { checked, addedToCatalog ->
                                triggerAccountAction(
                                    PendingAccountAction.SaveSubmitted(
                                        checked = checked,
                                        addedToCatalog = addedToCatalog
                                    )
                                )
                            },
                            onAddLaptopToCatalog = { checked ->
                                val added = upgradeCenterViewModel.addCheckedComputerToCatalog()
                                if (added != null) {
                                    val signedUser = currentUser
                                    val savedId = checked.savedSubmissionId
                                    if (signedUser != null && savedId != null) {
                                        scope.launch {
                                            val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
                                            AccountRepository(db).markSubmittedLaptopAdded(savedId, true)
                                        }
                                    }
                                    scope.launch {
                                        snackbarHostState.showSnackbar("${added.fullDisplayName} added to LaptopScout catalog!")
                                    }
                                }
                            },
                            onBuyDirectlyWithBundle = { laptop ->
                                lastBundleLaptop = laptop
                                placedLaptopBundleReceipt = null
                                directLaptopCheckoutTarget = laptop to null
                            },
                            onOpenLaptopDetail = { id -> navController.navigate(Routes.detail(id)) },
                            onBack = { navController.popBackStack() },
                            showBackButton = !initialId.isNullOrBlank()
                        )
                    }
                }
            }
        }
        }

        if (uiState.isCatPopVisible) {
            CatEasterEggOverlay(
                onBackToUi = viewModel::dismissCatPop
            )
        }
    }

    val unauthAction = showRequireAuthPrompt
    if (unauthAction != null) {
        val (title, desc) = when (unauthAction) {
            is PendingAccountAction.SaveDate ->
                "Sign in to Save Date" to "Save ${uiState.formattedSelectedDate} to your Gmail / Google account so you can revisit prices anytime."
            is PendingAccountAction.PreOrder ->
                "Sign in to Pre-Order" to "Sign in with your Gmail / Google account to pre-order ${unauthAction.laptop.fullDisplayName}."
            is PendingAccountAction.SaveSubmitted ->
                "Sign in to Save Computer Check" to "Save ${unauthAction.checked.laptopName} benchmark scores and store links to your Google / Gmail account."
        }
        RequireAccountDialog(
            actionTitle = title,
            actionDescription = desc,
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
                showRequireAuthPrompt = null
                if (Firebase.auth.currentUser != null) {
                    pendingAction = unauthAction
                }
            },
            onOpenAccountTab = {
                showRequireAuthPrompt = null
                navigateToTab(Routes.ACCOUNT)
            },
            onDismiss = { showRequireAuthPrompt = null }
        )
    }

    val signedInUser = currentUser
    val activeModalAction = pendingAction
    if (signedInUser != null && activeModalAction != null) {
        key(signedInUser.uid) {
            val modalAccountViewModel: AccountViewModel = viewModel(
                key = signedInUser.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = FirebaseFirestore.getInstance(
                            app.getString(R.string.firestore_database_id)
                        )
                        AccountViewModel(
                            repository = AccountRepository(db),
                            currentUserId = signedInUser.uid,
                            currentUser = signedInUser
                        )
                    }
                }
            )
            val isMutating by modalAccountViewModel.isMutating.collectAsStateWithLifecycle()

            when (activeModalAction) {
                is PendingAccountAction.SaveDate -> {
                    val targetLaptop = activeModalAction.laptop
                    SavePriceDateDialog(
                        dateLabel = uiState.formattedSelectedDate,
                        laptop = targetLaptop,
                        isSaving = isMutating,
                        onConfirm = { note ->
                            modalAccountViewModel.saveDate(
                                dateMillis = uiState.selectedDateMillis,
                                dateLabel = uiState.formattedSelectedDate,
                                laptopId = targetLaptop?.id,
                                laptopName = targetLaptop?.fullDisplayName,
                                targetPriceInr = targetLaptop?.lowestPriceOverall,
                                note = note
                            ) { result ->
                                pendingAction = null
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        result.exceptionOrNull()?.localizedMessage
                                            ?: "Saved ${uiState.formattedSelectedDate} to your account"
                                    )
                                }
                            }
                        },
                        onDismiss = { pendingAction = null }
                    )
                }
                is PendingAccountAction.PreOrder -> {
                    PreOrderLaptopDialog(
                        laptop = activeModalAction.laptop,
                        selectedDateMillis = uiState.selectedDateMillis,
                        formattedSelectedDate = uiState.formattedSelectedDate,
                        isSubmitting = isMutating,
                        onChangeDateClick = { showPreOrderDatePicker = true },
                        onConfirmPreOrder = { chosenOffer, notes ->
                            modalAccountViewModel.createPreOrder(
                                laptopId = activeModalAction.laptop.id,
                                laptopName = activeModalAction.laptop.fullDisplayName,
                                companyName = activeModalAction.laptop.companyName,
                                storeName = chosenOffer.storeName,
                                priceInr = chosenOffer.price,
                                targetDateMillis = uiState.selectedDateMillis,
                                targetDateLabel = uiState.formattedSelectedDate,
                                notes = notes
                            ) { result ->
                                pendingAction = null
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        result.exceptionOrNull()?.localizedMessage
                                            ?: "Pre-ordered ${activeModalAction.laptop.fullDisplayName} at ${chosenOffer.storeName}"
                                    )
                                }
                            }
                        },
                        onDismiss = { pendingAction = null }
                    )
                }
                is PendingAccountAction.SaveSubmitted -> {
                    val checked = activeModalAction.checked
                    val addedFlag = activeModalAction.addedToCatalog
                    LaunchedEffect(checked.catalogLaptopId, addedFlag) {
                        modalAccountViewModel.saveSubmittedLaptop(
                            catalogLaptopId = checked.catalogLaptopId,
                            laptopName = checked.laptopName,
                            brand = checked.brand,
                            chipModel = checked.chipModel,
                            ramGb = checked.ramGb,
                            storageGb = checked.storageGb,
                            estimatedPriceInr = checked.estimatedPriceInr,
                            singleCoreScore = checked.report.singleCoreScore,
                            multiCoreScore = checked.report.multiCoreScore,
                            gpuScore = checked.report.gpuScore,
                            aiReviewSummary = checked.aiReviewSummary,
                            upgradeVerdictText = checked.report.upgradeVerdict.headline,
                            storeLinksSummary = checked.storeLinks.joinToString(" | ") { "${it.storeName}: ₹${it.estimatedPriceInr}" },
                            primaryStoreUrl = checked.storeLinks.firstOrNull()?.url ?: "https://www.amazon.in",
                            addedToCatalog = addedFlag
                        ) { result ->
                            pendingAction = null
                            result.onSuccess { subId ->
                                upgradeCenterViewModel.markResultSavedAndAdded(
                                    submissionId = subId,
                                    addedToCatalog = addedFlag
                                )
                            }
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    result.exceptionOrNull()?.localizedMessage
                                        ?: "Saved ${checked.laptopName} check & links to your Account"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPreOrderDatePicker) {
        LaptopPriceDatePickerDialog(
            selectedDateMillis = uiState.selectedDateMillis,
            todayDateMillis = uiState.todayDateMillis,
            onDateSelected = viewModel::selectPriceDate,
            onDismiss = { showPreOrderDatePicker = false }
        )
    }

    val detailAccessory = accessoriesState.selectedDetailAccessory
    if (detailAccessory != null) {
        AccessoryQuickDetailDialog(
            accessory = detailAccessory,
            inCartQty = accessoriesState.cartQuantities[detailAccessory.id] ?: 0,
            onAddToCart = { accessoriesViewModel.incrementCart(detailAccessory.id) },
            onBuyNow = {
                placedAccessoryReceipt = null
                accessoriesViewModel.startDirectBuyNow(detailAccessory)
            },
            onDismiss = accessoriesViewModel::dismissAccessoryDetail
        )
    }

    if (accessoriesState.isCheckoutOpen || placedAccessoryReceipt != null) {
        DirectAccessoryCheckoutDialog(
            items = accessoriesState.directCheckoutItems,
            totalPriceInr = accessoriesState.checkoutTotalPriceInr,
            totalItemCount = accessoriesState.checkoutTotalItemCount,
            totalSavingsInr = accessoriesState.checkoutSavingsInr,
            firebaseUser = currentUser,
            isSubmitting = isPlacingAccessoryOrder,
            placedReceipt = placedAccessoryReceipt,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onPlaceOrder = { paymentMethod, shippingCity, gstInvoice, buyerNote ->
                val user = Firebase.auth.currentUser ?: return@DirectAccessoryCheckoutDialog
                val itemsToOrder = accessoriesState.directCheckoutItems
                val firstItem = itemsToOrder.firstOrNull() ?: return@DirectAccessoryCheckoutDialog
                val wasQuickBuy = accessoriesState.isQuickBuyMode
                val itemsSummary = itemsToOrder.joinToString(", ") { "${it.accessory.name} ×${it.quantity}" }.take(300)
                val storeSummary = itemsToOrder.map { "${it.chosenStoreName} (${it.chosenStoreRating}★)" }.distinct().joinToString(" · ").take(200)
                val itemCount = itemsToOrder.sumOf { it.quantity }.coerceIn(1, 50)
                val totalInr = itemsToOrder.sumOf { it.lineTotalInr }

                isPlacingAccessoryOrder = true
                scope.launch {
                    try {
                        val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
                        val repo = AccountRepository(db)
                        repo.ensureUserProfile(user)
                        val result = repo.placeAccessoryOrder(
                            primaryAccessoryId = firstItem.accessory.id,
                            primaryAccessoryName = firstItem.accessory.name,
                            primaryStoreName = firstItem.chosenStoreName,
                            itemsSummary = itemsSummary,
                            storeSummary = storeSummary,
                            itemCount = itemCount,
                            totalPriceInr = totalInr,
                            paymentMethod = paymentMethod,
                            shippingCity = shippingCity,
                            gstInvoiceRequested = gstInvoice,
                            buyerNote = buyerNote
                        )
                        result.onSuccess { code ->
                            placedAccessoryReceipt = PlacedAccessoryReceipt(
                                orderCode = code,
                                itemsSummary = itemsSummary,
                                storeSummary = storeSummary,
                                totalPriceInr = totalInr,
                                paymentMethod = paymentMethod,
                                shippingCity = shippingCity.trim(),
                                gstInvoiceRequested = gstInvoice
                            )
                            accessoriesViewModel.completeCheckoutAndClearCartIfNeeded(wasQuickBuy)
                        }.onFailure { err ->
                            snackbarHostState.showSnackbar(
                                err.localizedMessage ?: "Failed to place accessory order"
                            )
                        }
                    } finally {
                        isPlacingAccessoryOrder = false
                    }
                }
            },
            onViewOrdersInAccount = {
                placedAccessoryReceipt = null
                accessoriesViewModel.dismissCheckout()
                navigateToTab(Routes.ACCOUNT)
            },
            onDismiss = {
                placedAccessoryReceipt = null
                accessoriesViewModel.dismissCheckout()
            }
        )
    }

    val bundleTarget = directLaptopCheckoutTarget
    if (bundleTarget != null || placedLaptopBundleReceipt != null) {
        val targetLaptop = bundleTarget?.first ?: lastBundleLaptop
        if (targetLaptop != null) {
            DirectLaptopBundleCheckoutDialog(
                laptop = targetLaptop,
                initialStoreName = bundleTarget?.second,
                accessoryCartItems = accessoriesState.cartItems,
                firebaseUser = currentUser,
                isSubmitting = isPlacingLaptopBundleOrder,
                placedReceipt = placedLaptopBundleReceipt,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onPlaceBundleOrder = { chosenOffer, bundledList, grandTotal, paymentMethod, shippingCity, gstInvoice, buyerNote ->
                    val user = Firebase.auth.currentUser ?: return@DirectLaptopBundleCheckoutDialog
                    val itemsSummary = buildString {
                        append("${targetLaptop.fullDisplayName} (${chosenOffer.storeName})")
                        if (bundledList.isNotEmpty()) {
                            append(" + ")
                            append(bundledList.joinToString(", ") { "${it.accessory.name} ×${it.quantity}" })
                        }
                    }.take(300)
                    val storeSummary = (
                        listOf("${chosenOffer.storeName} (${chosenOffer.storeRating}★)") +
                            bundledList.map { "${it.chosenStoreName} (${it.chosenStoreRating}★)" }
                        ).distinct().joinToString(" · ").take(200)
                    val itemCount = (1 + bundledList.sumOf { it.quantity }).coerceIn(1, 50)
                    val safeTotal = grandTotal.coerceIn(100, 350_000_000)

                    isPlacingLaptopBundleOrder = true
                    scope.launch {
                        try {
                            val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
                            val repo = AccountRepository(db)
                            repo.ensureUserProfile(user)
                            val result = repo.placeAccessoryOrder(
                                primaryAccessoryId = targetLaptop.id,
                                primaryAccessoryName = targetLaptop.fullDisplayName,
                                primaryStoreName = chosenOffer.storeName,
                                itemsSummary = itemsSummary,
                                storeSummary = storeSummary,
                                itemCount = itemCount,
                                totalPriceInr = safeTotal,
                                paymentMethod = paymentMethod,
                                shippingCity = shippingCity,
                                gstInvoiceRequested = gstInvoice,
                                buyerNote = buyerNote
                            )
                            result.onSuccess { code ->
                                placedLaptopBundleReceipt = PlacedLaptopBundleReceipt(
                                    orderCode = code,
                                    laptopName = targetLaptop.fullDisplayName,
                                    chosenStoreName = "${chosenOffer.storeName} (${chosenOffer.storeRating}★)",
                                    itemsSummary = itemsSummary,
                                    totalPriceInr = safeTotal,
                                    paymentMethod = paymentMethod,
                                    shippingCity = shippingCity.trim(),
                                    gstInvoiceRequested = gstInvoice
                                )
                            }.onFailure { err ->
                                snackbarHostState.showSnackbar(
                                    err.localizedMessage ?: "Failed to place direct in-app order"
                                )
                            }
                        } finally {
                            isPlacingLaptopBundleOrder = false
                        }
                    }
                },
                onViewOrdersInAccount = {
                    placedLaptopBundleReceipt = null
                    directLaptopCheckoutTarget = null
                    lastBundleLaptop = null
                    navigateToTab(Routes.ACCOUNT)
                },
                onDismiss = {
                    placedLaptopBundleReceipt = null
                    directLaptopCheckoutTarget = null
                    lastBundleLaptop = null
                }
            )
        }
    }

    if (showUpgradeAppDialog) {
        val signedUserForUpgrade = currentUser
        if (signedUserForUpgrade != null) {
            key(signedUserForUpgrade.uid) {
                val upgradeAccountVm: AccountViewModel = viewModel(
                    key = signedUserForUpgrade.uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val db = FirebaseFirestore.getInstance(
                                app.getString(R.string.firestore_database_id)
                            )
                            AccountViewModel(
                                repository = AccountRepository(db),
                                currentUserId = signedUserForUpgrade.uid,
                                currentUser = signedUserForUpgrade
                            )
                        }
                    }
                )
                val isSavingPlan by upgradeAccountVm.isMutating.collectAsStateWithLifecycle()

                UpgradeAppIdeaDialog(
                    plannerState = appUpgradePlannerState,
                    isSignedIn = true,
                    isSaving = isSavingPlan,
                    onSubmitIdea = appUpgradePlannerViewModel::evaluateUpgradeIdea,
                    onSaveForNextDay = { plan ->
                        upgradeAccountVm.saveAppUpgrade(
                            userIdea = plan.userIdea,
                            realComputerConfirmed = plan.realComputerConfirmed,
                            realComputerName = plan.realComputerName,
                            manufacturer = plan.manufacturer,
                            verificationNote = plan.verificationNote,
                            nextDayPlan = plan.nextDayPlan
                        ) { result ->
                            result.onSuccess { upgradeId ->
                                appUpgradePlannerViewModel.markSavedToAccount(upgradeId)
                            }
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    result.exceptionOrNull()?.localizedMessage
                                        ?: "Next-Day Upgrade Plan saved to your Account!"
                                )
                            }
                        }
                    },
                    onDismiss = { showUpgradeAppDialog = false }
                )
            }
        } else {
            UpgradeAppIdeaDialog(
                plannerState = appUpgradePlannerState,
                isSignedIn = false,
                isSaving = false,
                onSubmitIdea = appUpgradePlannerViewModel::evaluateUpgradeIdea,
                onSaveForNextDay = {},
                onDismiss = { showUpgradeAppDialog = false }
            )
        }
    }
}
