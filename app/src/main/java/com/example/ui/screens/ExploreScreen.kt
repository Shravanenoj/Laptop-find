package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.LaptopCatalogRepository
import com.example.model.ChipBrand
import com.example.model.DisplayPanelFilter
import com.example.model.DurabilityTier
import com.example.model.LaptopFormFactorFilter
import com.example.model.RamSizeOption
import com.example.model.RamType
import com.example.model.ReleaseGeneration
import com.example.model.SortOption
import com.example.model.StorageCapacityOption
import com.example.model.StorageType
import com.example.ui.components.FilterBottomSheet
import com.example.ui.components.FilterSheetCallbacks
import com.example.ui.components.LaptopDealCard
import com.example.ui.components.LaptopPriceDatePickerDialog
import com.example.ui.components.PriceDateSelectorCard
import com.example.ui.components.formatInr
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.viewmodel.LaptopFinderUiState
import kotlin.math.roundToInt

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import com.example.data.BenchmarkEngine
import com.example.data.BudgetScaleHelper
import com.example.data.BuyVerdictRating
import com.example.model.FixabilityTier
import com.example.model.Laptop
import com.example.data.CachedStoreThumbnail
import com.example.ui.components.LaptopProductImage
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCompactInr
import com.example.ui.components.formatReviewCount
import com.example.ui.theme.LocalLaptopScoutColors

@Composable
fun ExploreScreen(
    uiState: LaptopFinderUiState,
    filterCallbacks: FilterSheetCallbacks,
    onSearchQueryChange: (String) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onClearSpecsKeepBudget: () -> Unit,
    onOpenLaptopDetail: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onToggleCompare: (String) -> Unit,
    onRequestThumbnail: (com.example.model.Laptop) -> Unit,
    onSelectPriceDate: (Long) -> Unit,
    onResetToToday: () -> Unit,
    onSaveDateClick: () -> Unit,
    onAskAiAdvisorClick: () -> Unit,
    onBuyDirectly: (Laptop) -> Unit = {},
    onPreOrder: (Laptop) -> Unit = {},
    onOpenUsedLaptops: () -> Unit = {},
    isDarkMode: Boolean = false,
    onToggleDarkMode: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showFilterSheet by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val filter = uiState.filterState

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWideLayout = maxWidth >= 720.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Brand Hero Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LaptopScout",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "India · ${uiState.totalCatalogCount} laptops · Honest prices",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { onToggleDarkMode(!isDarkMode) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isDarkMode) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                contentDescription = if (isDarkMode) {
                                    "Switch to Light Royal Cream theme"
                                } else {
                                    "Switch to Dark Black & Red theme"
                                },
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        OutlinedButton(
                            onClick = { showFilterSheet = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_all_filters_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            BadgedBox(
                                badge = {
                                    if (uiState.activeExtraFilterCount > 0) {
                                        Badge {
                                            Text("${uiState.activeExtraFilterCount}")
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = "All filters",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("All Specs")
                        }
                    }
                }
            }

            // Search Field
            item {
                OutlinedTextField(
                    value = filter.searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_laptop_input"),
                    placeholder = {
                        Text("Search brand, model (e.g. Acer Aspire 3), chip, or store...")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search laptops"
                        )
                    },
                    trailingIcon = {
                        if (filter.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = "Clear search"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }

            // Quick Entry Card to Dedicated Used Laptops Page
            item {
                val semanticColors = LocalLaptopScoutColors.current
                Surface(
                    onClick = onOpenUsedLaptops,
                    shape = RoundedCornerShape(16.dp),
                    color = semanticColors.trustedContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, semanticColors.trustedGreen.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("explore_open_used_laptops_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalOffer,
                                contentDescription = null,
                                tint = semanticColors.trustedGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Browse Used Laptops · Save 35–75%",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semanticColors.onTrustedContainer
                                )
                                Text(
                                    text = "Certified refurbished ThinkPads, Latitudes & MacBooks from ₹10,490 with warranty",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semanticColors.onTrustedContainer.copy(alpha = 0.88f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = "Open Used Laptops page",
                            tint = semanticColors.onTrustedContainer
                        )
                    }
                }
            }

            // Front Spotlight: Best Overall Laptop in the Entire Selected Budget (not just cheapest!)
            val spotlight = uiState.bestLaptopInBudget
            if (spotlight != null) {
                item {
                    BestLaptopInBudgetSpotlightCard(
                        laptop = spotlight,
                        winSummary = uiState.bestLaptopWinSummary,
                        minPrice = filter.minPrice,
                        maxPrice = filter.maxPrice,
                        isFallback = uiState.isBestOverallFromFallback,
                        cachedThumbnail = uiState.storeThumbnails[spotlight.id],
                        isFetchingThumbnail = spotlight.id in uiState.fetchingThumbnailIds,
                        onRequestThumbnail = { onRequestThumbnail(spotlight) },
                        onBuyDirectly = { onBuyDirectly(spotlight) },
                        onPreOrder = { onPreOrder(spotlight) },
                        onOpenDetail = { onOpenLaptopDetail(spotlight.id) }
                    )
                }
            }

            // Current Prices & Choose Date Bar
            item {
                PriceDateSelectorCard(
                    formattedDate = uiState.formattedSelectedDate,
                    isViewingToday = uiState.isViewingToday,
                    saleTag = uiState.activeSaleWindowTag,
                    onOpenDatePicker = { showDatePicker = true },
                    onResetToToday = onResetToToday,
                    onSaveDate = onSaveDateClick
                )
            }

            // Chip Selector Pills
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Choose Your Chip",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChipBrand.entries.forEach { brand ->
                            val selected = filter.chipBrand == brand
                            FilterChip(
                                selected = selected,
                                onClick = { filterCallbacks.onSelectChip(brand) },
                                label = {
                                    Text(
                                        text = brand.label,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("chip_filter_${brand.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Budget Range Slider Card (Cheapest to Most Expensive)
            item {
                BudgetSliderCard(
                    minPrice = filter.minPrice,
                    maxPrice = filter.maxPrice,
                    isDurabilityPrioritized = uiState.isDurabilityPrioritized,
                    onUpdatePriceRange = filterCallbacks.onUpdatePriceRange
                )
            }

            // Quick Everyday Spec Dropdown Pills (Every Key Aspect in 1 Tap)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Choose Any Spec & Aspect",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (uiState.activeExtraFilterCount > 0 ||
                            filter.chipBrand != ChipBrand.ANY ||
                            filter.minPrice > LaptopCatalogRepository.CATALOG_MIN_PRICE ||
                            filter.maxPrice < LaptopCatalogRepository.CATALOG_MAX_PRICE ||
                            filter.searchQuery.isNotBlank()
                        ) {
                            TextButton(
                                onClick = filterCallbacks.onResetAll,
                                modifier = Modifier.testTag("quick_reset_button")
                            ) {
                                Text("Select all (${uiState.totalCatalogCount})")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickDropdownChip(
                            prefix = "Brand",
                            selectedLabel = filter.selectedBrand,
                            isActive = filter.selectedBrand != "Any",
                            options = uiState.availableBrands.map { (if (it == "Any") "All Brands" else it) to it },
                            onSelect = filterCallbacks.onSelectBrand,
                            testTag = "quick_brand_chip"
                        )
                        QuickDropdownChip(
                            prefix = "Type",
                            selectedLabel = filter.formFactor.label,
                            isActive = filter.formFactor != LaptopFormFactorFilter.ANY,
                            options = LaptopFormFactorFilter.entries.map { it.label to it },
                            onSelect = filterCallbacks.onSelectFormFactor,
                            testTag = "quick_form_factor_chip"
                        )
                        QuickDropdownChip(
                            prefix = "Year",
                            selectedLabel = filter.releaseGeneration.label,
                            isActive = filter.releaseGeneration != ReleaseGeneration.ANY,
                            options = ReleaseGeneration.entries.map { it.label to it },
                            onSelect = filterCallbacks.onSelectReleaseGeneration,
                            testTag = "quick_release_year_chip"
                        )
                        QuickDropdownChip(
                            prefix = "RAM",
                            selectedLabel = filter.ramSize.label,
                            isActive = filter.ramSize != RamSizeOption.ANY,
                            options = RamSizeOption.entries.map { it.label to it },
                            onSelect = filterCallbacks.onSelectRamSize,
                            testTag = "quick_ram_size_chip"
                        )
                        QuickDropdownChip(
                            prefix = "RAM Type",
                            selectedLabel = filter.ramType.label,
                            isActive = filter.ramType != RamType.ANY,
                            options = RamType.entries.map {
                                val text = if (it == RamType.ANY) it.label else "${it.label} · ${it.plainHint}"
                                text to it
                            },
                            onSelect = filterCallbacks.onSelectRamType,
                            testTag = "quick_ram_type_chip"
                        )
                        QuickDropdownChip(
                            prefix = "Storage",
                            selectedLabel = filter.storageCapacity.label,
                            isActive = filter.storageCapacity != StorageCapacityOption.ANY,
                            options = StorageCapacityOption.entries.map { it.label to it },
                            onSelect = filterCallbacks.onSelectStorageCapacity,
                            testTag = "quick_storage_capacity_chip"
                        )
                        QuickDropdownChip(
                            prefix = "Drive",
                            selectedLabel = filter.storageType.label,
                            isActive = filter.storageType != StorageType.ANY,
                            options = StorageType.entries.map {
                                val text = if (it == StorageType.ANY) it.label else "${it.label} · ${it.plainHint}"
                                text to it
                            },
                            onSelect = filterCallbacks.onSelectStorageType,
                            testTag = "quick_storage_type_chip"
                        )
                        QuickDropdownChip(
                            prefix = "Panel",
                            selectedLabel = filter.displayPanel.label,
                            isActive = filter.displayPanel != DisplayPanelFilter.ANY,
                            options = DisplayPanelFilter.entries.map { it.label to it },
                            onSelect = filterCallbacks.onSelectDisplayPanel,
                            testTag = "quick_display_panel_chip"
                        )
                        QuickDropdownChip(
                            prefix = "Durability",
                            selectedLabel = filter.durabilityTier.label,
                            isActive = filter.durabilityTier != DurabilityTier.ANY,
                            options = DurabilityTier.entries.map { it.label to it },
                            onSelect = filterCallbacks.onSelectDurability,
                            testTag = "quick_durability_chip"
                        )
                        QuickDropdownChip(
                            prefix = "Fixability",
                            selectedLabel = filter.fixabilityTier.shortLabel,
                            isActive = filter.fixabilityTier != FixabilityTier.ANY,
                            options = FixabilityTier.entries.map { it.label to it },
                            onSelect = filterCallbacks.onSelectFixability,
                            testTag = "quick_fixability_chip"
                        )
                        QuickDropdownChip(
                            prefix = "Store",
                            selectedLabel = filter.selectedStore,
                            isActive = filter.selectedStore != "Any",
                            options = uiState.availableStores.map { (if (it == "Any") "All Websites" else it) to it },
                            onSelect = filterCallbacks.onSelectStore,
                            testTag = "quick_store_chip"
                        )
                        FilterChip(
                            selected = uiState.activeExtraFilterCount > 0,
                            onClick = { showFilterSheet = true },
                            label = { Text("Hz, Weight, Ports, Touch & More") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("more_specs_chip")
                        )
                    }
                }
            }

            // Results Count + Sort Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (uiState.filteredLaptops.isNotEmpty()) {
                                "${uiState.filteredLaptops.size} of ${uiState.totalCatalogCount} models (incl. 1-store exclusives)"
                            } else {
                                "0 exact matches · ${uiState.allLaptopsInBudget.size} in budget"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (uiState.filteredLaptops.isNotEmpty() &&
                            uiState.allLaptopsInBudget.size > uiState.filteredLaptops.size
                        ) {
                            TextButton(
                                onClick = onClearSpecsKeepBudget,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.testTag("see_all_in_budget_button")
                            ) {
                                Text(
                                    text = "See all ${uiState.allLaptopsInBudget.size} laptops in this budget",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    Box {
                        TextButton(
                            onClick = { showSortMenu = true },
                            modifier = Modifier.testTag("sort_dropdown_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = "Sort options",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(uiState.sortOption.label)
                            Icon(
                                imageVector = Icons.Filled.ArrowDropDown,
                                contentDescription = null
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            SortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    leadingIcon = if (option == uiState.sortOption) {
                                        {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        onSelectSort(option)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Results List, Budget Fallback List, or Empty State
            val laptopsToDisplay = if (uiState.filteredLaptops.isNotEmpty()) {
                uiState.filteredLaptops
            } else {
                uiState.allLaptopsInBudget
            }

            if (uiState.filteredLaptops.isEmpty()) {
                item {
                    if (uiState.allLaptopsInBudget.isNotEmpty()) {
                        BudgetFallbackNoticeCard(
                            minPrice = filter.minPrice,
                            maxPrice = filter.maxPrice,
                            inBudgetCount = uiState.allLaptopsInBudget.size,
                            onClearSpecsKeepBudget = onClearSpecsKeepBudget,
                            onResetFilters = filterCallbacks.onResetAll
                        )
                    } else {
                        EmptyFilterResultsCard(onResetFilters = filterCallbacks.onResetAll)
                    }
                }
            }

            if (laptopsToDisplay.isNotEmpty()) {
                if (isWideLayout) {
                    val rows = laptopsToDisplay.chunked(2)
                    items(rows, key = { pair -> pair.joinToString("-") { it.id } }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            pair.forEach { laptop ->
                                LaptopDealCard(
                                    laptop = laptop,
                                    isSaved = laptop.id in uiState.savedIds,
                                    isInCompare = laptop.id in uiState.compareIds,
                                    isDurabilityPrioritized = uiState.isDurabilityPrioritized,
                                    cachedThumbnail = uiState.storeThumbnails[laptop.id],
                                    isFetchingThumbnail = laptop.id in uiState.fetchingThumbnailIds,
                                    onRequestThumbnail = { onRequestThumbnail(laptop) },
                                    onCardClick = { onOpenLaptopDetail(laptop.id) },
                                    onToggleSave = { onToggleSave(laptop.id) },
                                    onToggleCompare = { onToggleCompare(laptop.id) },
                                    onBuyDirectly = { onBuyDirectly(laptop) },
                                    onPreOrder = { onPreOrder(laptop) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(laptopsToDisplay, key = { it.id }) { laptop ->
                        LaptopDealCard(
                            laptop = laptop,
                            isSaved = laptop.id in uiState.savedIds,
                            isInCompare = laptop.id in uiState.compareIds,
                            isDurabilityPrioritized = uiState.isDurabilityPrioritized,
                            cachedThumbnail = uiState.storeThumbnails[laptop.id],
                            isFetchingThumbnail = laptop.id in uiState.fetchingThumbnailIds,
                            onRequestThumbnail = { onRequestThumbnail(laptop) },
                            onCardClick = { onOpenLaptopDetail(laptop.id) },
                            onToggleSave = { onToggleSave(laptop.id) },
                            onToggleCompare = { onToggleCompare(laptop.id) },
                            onBuyDirectly = { onBuyDirectly(laptop) },
                            onPreOrder = { onPreOrder(laptop) }
                        )
                    }
                }
            }

            // Helpful perks placed cleanly below the catalog list
            item {
                WhyKeepReturningCard()
            }
        }

        ExtendedFloatingActionButton(
            onClick = onAskAiAdvisorClick,
            icon = {
                Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = "Ask AI Advisor"
                )
            },
            text = { Text("Ask AI Advisor") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("ask_ai_advisor_fab")
        )
    }

    if (showDatePicker) {
        LaptopPriceDatePickerDialog(
            selectedDateMillis = uiState.selectedDateMillis,
            todayDateMillis = uiState.todayDateMillis,
            onDateSelected = onSelectPriceDate,
            onDismiss = { showDatePicker = false }
        )
    }

    if (showFilterSheet) {
        FilterBottomSheet(
            filterState = filter,
            availableBrands = uiState.availableBrands,
            availableStores = uiState.availableStores,
            matchingCount = uiState.filteredLaptops.size,
            onDismiss = { showFilterSheet = false },
            callbacks = filterCallbacks
        )
    }
}

@Composable
private fun BudgetSliderCard(
    minPrice: Int,
    maxPrice: Int,
    isDurabilityPrioritized: Boolean,
    onUpdatePriceRange: (Int, Int) -> Unit
) {
    // Non-linear normalized 0f..1f slider so everyday budgets stay smooth while scaling up to ₹30 Crore
    var sliderPositions by remember(minPrice, maxPrice) {
        mutableStateOf(
            BudgetScaleHelper.priceToSlider(minPrice)..BudgetScaleHelper.priceToSlider(maxPrice)
        )
    }
    val displayMinPrice = BudgetScaleHelper.sliderToPrice(sliderPositions.start)
    val displayMaxPrice = BudgetScaleHelper.sliderToPrice(sliderPositions.endInclusive)

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.05f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.05f)
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Price Range",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "From ₹11,990 to World's Costliest (${formatCompactInr(LaptopCatalogRepository.CATALOG_MAX_PRICE)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${formatCompactInr(displayMinPrice)} – ${formatCompactInr(displayMaxPrice)}",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                RangeSlider(
                    value = sliderPositions,
                    onValueChange = { range ->
                        sliderPositions = range
                    },
                    onValueChangeFinished = {
                        onUpdatePriceRange(
                            BudgetScaleHelper.sliderToPrice(sliderPositions.start),
                            BudgetScaleHelper.sliderToPrice(sliderPositions.endInclusive)
                        )
                    },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.testTag("main_price_range_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatInr(LaptopCatalogRepository.CATALOG_MIN_PRICE),
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${formatCompactInr(LaptopCatalogRepository.CATALOG_MAX_PRICE)} (World's Costliest)",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Quick Indian & ultra-luxury budget preset chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BudgetQuickPill(
                        label = "All Prices",
                        selected = minPrice == LaptopCatalogRepository.CATALOG_MIN_PRICE &&
                            maxPrice == LaptopCatalogRepository.CATALOG_MAX_PRICE,
                        onClick = {
                            val min = LaptopCatalogRepository.CATALOG_MIN_PRICE
                            val max = LaptopCatalogRepository.CATALOG_MAX_PRICE
                            sliderPositions = BudgetScaleHelper.priceToSlider(min)..BudgetScaleHelper.priceToSlider(max)
                            onUpdatePriceRange(min, max)
                        }
                    )
                    BudgetQuickPill(
                        label = "Under ₹45k",
                        selected = minPrice == LaptopCatalogRepository.CATALOG_MIN_PRICE && maxPrice == 45000,
                        onClick = {
                            val min = LaptopCatalogRepository.CATALOG_MIN_PRICE
                            sliderPositions = BudgetScaleHelper.priceToSlider(min)..BudgetScaleHelper.priceToSlider(45000)
                            onUpdatePriceRange(min, 45000)
                        }
                    )
                    BudgetQuickPill(
                        label = "₹45k – ₹90k",
                        selected = minPrice == 45000 && maxPrice == 90000,
                        onClick = {
                            sliderPositions = BudgetScaleHelper.priceToSlider(45000)..BudgetScaleHelper.priceToSlider(90000)
                            onUpdatePriceRange(45000, 90000)
                        }
                    )
                    BudgetQuickPill(
                        label = "₹90k – ₹1.6L",
                        selected = minPrice == 90000 && maxPrice == 160000,
                        onClick = {
                            sliderPositions = BudgetScaleHelper.priceToSlider(90000)..BudgetScaleHelper.priceToSlider(160000)
                            onUpdatePriceRange(90000, 160000)
                        }
                    )
                    BudgetQuickPill(
                        label = "Pro ₹1.6L – ₹10L",
                        selected = minPrice == 160000 && maxPrice == 1_000_000,
                        onClick = {
                            sliderPositions = BudgetScaleHelper.priceToSlider(160000)..BudgetScaleHelper.priceToSlider(1_000_000)
                            onUpdatePriceRange(160000, 1_000_000)
                        }
                    )
                    BudgetQuickPill(
                        label = "World's Costliest",
                        selected = minPrice == 1_000_000 && maxPrice == LaptopCatalogRepository.CATALOG_MAX_PRICE,
                        onClick = {
                            val max = LaptopCatalogRepository.CATALOG_MAX_PRICE
                            sliderPositions = BudgetScaleHelper.priceToSlider(1_000_000)..BudgetScaleHelper.priceToSlider(max)
                            onUpdatePriceRange(1_000_000, max)
                        }
                    )
                }

                if (isDurabilityPrioritized) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Durability prioritized for your budget — tough builds & honest value ranked first.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetQuickPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) }
    )
}

@Composable
private fun <T> QuickDropdownChip(
    prefix: String,
    selectedLabel: String,
    isActive: Boolean,
    options: List<Pair<String, T>>,
    onSelect: (T) -> Unit,
    testTag: String
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        FilterChip(
            selected = isActive,
            onClick = { expanded = true },
            label = {
                Text(
                    text = if (isActive) "$prefix: $selectedLabel" else "$prefix: Any",
                    style = MaterialTheme.typography.labelMedium
                )
            },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = "Choose $prefix",
                    modifier = Modifier.size(18.dp)
                )
            },
            modifier = Modifier.testTag(testTag)
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (displayText, value) ->
                DropdownMenuItem(
                    text = { Text(displayText) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun BudgetFallbackNoticeCard(
    minPrice: Int,
    maxPrice: Int,
    inBudgetCount: Int,
    onClearSpecsKeepBudget: () -> Unit,
    onResetFilters: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "No exact match for every spec combined",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Showing all $inBudgetCount laptops available in your ${formatCompactInr(minPrice)} – ${formatCompactInr(maxPrice)} budget below so you never miss an option.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onClearSpecsKeepBudget,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("clear_specs_keep_budget_button")
                ) {
                    Text("Keep Budget, Clear Specs")
                }
                OutlinedButton(
                    onClick = onResetFilters,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Reset All")
                }
            }
        }
    }
}

@Composable
private fun EmptyFilterResultsCard(onResetFilters: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.LaptopMac,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "No laptops in this exact price window",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Try widening your price slider or resetting filters.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onResetFilters,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_reset_filters_button")
            ) {
                Text("Reset All Filters")
            }
        }
    }
}

@Composable
private fun BestLaptopInBudgetSpotlightCard(
    laptop: Laptop,
    winSummary: String,
    minPrice: Int,
    maxPrice: Int,
    isFallback: Boolean,
    cachedThumbnail: CachedStoreThumbnail?,
    isFetchingThumbnail: Boolean,
    onRequestThumbnail: () -> Unit,
    onBuyDirectly: () -> Unit,
    onPreOrder: () -> Unit,
    onOpenDetail: () -> Unit
) {
    val semantic = LocalLaptopScoutColors.current
    val bestOffer = laptop.bestInStockOffer
    val buyVerdict = remember(laptop.id, bestOffer?.storeName, bestOffer?.price) {
        BenchmarkEngine.evaluateGoodOrBadBuy(laptop, bestOffer)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("best_in_budget_spotlight_card")
            .clickable(onClick = onOpenDetail),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.06f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = if (isFallback) "BEST IN BUDGET (ALL SPECS)" else "BEST IN BUDGET",
                    icon = Icons.Filled.EmojiEvents,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
                Text(
                    text = "${formatCompactInr(minPrice)} – ${formatCompactInr(maxPrice)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LaptopProductImage(
                    laptop = laptop,
                    cachedThumbnail = cachedThumbnail,
                    isFetchingThumbnail = isFetchingThumbnail,
                    onRequestThumbnail = onRequestThumbnail,
                    modifier = Modifier
                        .size(width = 112.dp, height = 84.dp)
                        .clip(RoundedCornerShape(14.dp))
                )

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "${laptop.brand.uppercase()} · ${laptop.companyName}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${laptop.userRating} (${formatReviewCount(laptop.reviewCount)})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = laptop.fullDisplayName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = winSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    StatusPill(
                        text = buyVerdict.badgeText,
                        icon = when (buyVerdict.rating) {
                            BuyVerdictRating.GOOD_BUY -> Icons.Filled.Verified
                            BuyVerdictRating.FAIR_BUY -> Icons.Filled.WarningAmber
                            BuyVerdictRating.BAD_BUY -> Icons.Filled.ErrorOutline
                        },
                        containerColor = when (buyVerdict.rating) {
                            BuyVerdictRating.GOOD_BUY -> semantic.trustedContainer
                            BuyVerdictRating.FAIR_BUY -> semantic.cautionContainer
                            BuyVerdictRating.BAD_BUY -> MaterialTheme.colorScheme.errorContainer
                        },
                        contentColor = when (buyVerdict.rating) {
                            BuyVerdictRating.GOOD_BUY -> semantic.onTrustedContainer
                            BuyVerdictRating.FAIR_BUY -> semantic.onCautionContainer
                            BuyVerdictRating.BAD_BUY -> MaterialTheme.colorScheme.onErrorContainer
                        }
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formatInr(laptop.lowestPriceOverall),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (bestOffer != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (bestOffer.isRecommendedTrusted) {
                                    Icon(
                                        imageVector = Icons.Filled.Verified,
                                        contentDescription = "Recommended Trusted Store",
                                        tint = semantic.trustedGreen,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = "${bestOffer.storeName} (${bestOffer.storeRating}★) · Top score in budget",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (bestOffer.isRecommendedTrusted) semantic.trustedGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    TextButton(
                        onClick = onOpenDetail,
                        modifier = Modifier.height(40.dp)
                    ) {
                        Text("Inspect", style = MaterialTheme.typography.labelLarge)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (laptop.hasAnyInStock) {
                        Button(
                            onClick = onBuyDirectly,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("spotlight_buy_in_app_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ShoppingBag,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Buy In App", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = onPreOrder,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("spotlight_preorder_button"),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EventAvailable,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (laptop.hasAnyInStock) "Pre-Order" else "Pre-Order / Notify",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WhyKeepReturningCard() {
    val reasons = remember {
        listOf(
            "Daily Drop Alerts" to "Pick any date to spot real INR sale lows vs fake MRP tricks.",
            "Benchmarks & Upgrade Check" to "Every component scored clearly — know right away if a PC needs replacing.",
            "Direct In-App Store + Bundles" to "Buy from any store inside the app and bundle mice, stickers & warranty.",
            "Submit Your Find" to "Paste any computer you spotted to check scores, get store links & add it here."
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Why Shoppers Keep Returning",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            reasons.forEach { (title, subtitle) ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.width(220.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

