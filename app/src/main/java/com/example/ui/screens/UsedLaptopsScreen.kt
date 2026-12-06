package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BenchmarkEngine
import com.example.data.BuyVerdictRating
import com.example.data.CachedStoreThumbnail
import com.example.model.Laptop
import com.example.model.UsedConditionGrade
import com.example.model.UsedLaptop
import com.example.model.UsedLaptopSortOption
import com.example.ui.components.LaptopProductImage
import com.example.ui.components.SpecMiniPill
import com.example.ui.components.StatusPill
import com.example.ui.components.UsedLaptopDetailDialog
import com.example.ui.components.formatInr
import com.example.ui.components.formatReviewCount
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLaptopScoutColors
import com.example.viewmodel.UsedLaptopsUiState

@Composable
fun UsedLaptopsScreen(
    uiState: UsedLaptopsUiState,
    storeThumbnails: Map<String, CachedStoreThumbnail>,
    fetchingThumbnailIds: Set<String>,
    thumbnailVerificationErrors: Map<String, String>,
    thumbnailStatusNotes: Map<String, String> = emptyMap(),
    showSimpleTips: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectCondition: (UsedConditionGrade) -> Unit,
    onSelectMaxPrice: (Int?) -> Unit,
    onToggleTrustedOnly: () -> Unit,
    onToggleEasyToFix: () -> Unit,
    onSelectSortOption: (UsedLaptopSortOption) -> Unit,
    onResetFilters: () -> Unit,
    onOpenUsedDetail: (String) -> Unit,
    onDismissUsedDetail: () -> Unit,
    onRequestThumbnail: (Laptop) -> Unit,
    onRetryThumbnail: (Laptop) -> Unit,
    onBuyDirectlyAtStore: (Laptop, String) -> Unit,
    onPreOrder: (Laptop) -> Unit,
    modifier: Modifier = Modifier
) {
    val filter = uiState.filterState
    var showSortMenu by remember { mutableStateOf(false) }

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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Used Laptops",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${uiState.filteredUsedLaptops.size} of ${uiState.allUsedCount} certified used & refurbished laptops · From ${formatInr(uiState.lowestUsedPriceInr)} (Save up to ${uiState.maxSavingsPercent}%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                UsedAntiScamBanner()
            }

            item {
                OutlinedTextField(
                    value = filter.searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("used_search_input"),
                    placeholder = {
                        Text("Search ThinkPad, Latitude, MacBook Air, Cashify, 16GB...")
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = "Search used laptops")
                    },
                    trailingIcon = {
                        if (filter.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear search")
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

            // Used Budget Caps
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Used Budget",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val budgetOptions = listOf(
                            null to "All Prices",
                            15000 to "Under ₹15k",
                            25000 to "Under ₹25k",
                            40000 to "Under ₹40k",
                            70000 to "Under ₹70k"
                        )
                        budgetOptions.forEach { (cap, label) ->
                            val selected = filter.maxPriceInr == cap
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectMaxPrice(cap) },
                                label = { Text(label) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Filled.Check, null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("used_budget_${cap ?: "all"}")
                            )
                        }
                    }
                }
            }

            // Condition Grade & Safety Toggles
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Condition Grade & Safety",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UsedConditionGrade.entries.forEach { grade ->
                            val selected = filter.conditionGrade == grade
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectCondition(grade) },
                                label = { Text(grade.shortLabel) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Filled.Check, null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("used_condition_${grade.name.lowercase()}")
                            )
                        }
                        FilterChip(
                            selected = filter.onlyTrustedSellers,
                            onClick = onToggleTrustedOnly,
                            label = { Text("Trusted Warranty Stores") },
                            leadingIcon = {
                                Icon(Icons.Filled.Verified, null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("used_trusted_only_chip")
                        )
                        FilterChip(
                            selected = filter.onlyEasyToFix,
                            onClick = onToggleEasyToFix,
                            label = { Text("Easy to Fix (8+/10)") },
                            leadingIcon = {
                                Icon(Icons.Filled.Build, null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("used_easy_fix_chip")
                        )
                    }
                }
            }

            // Sort Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${uiState.filteredUsedLaptops.size} used laptops ready",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Box {
                        TextButton(
                            onClick = { showSortMenu = true },
                            modifier = Modifier.testTag("used_sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = "Sort used laptops",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(filter.sortOption.label)
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            UsedLaptopSortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    leadingIcon = if (option == filter.sortOption) {
                                        { Icon(Icons.Filled.Check, contentDescription = null) }
                                    } else null,
                                    onClick = {
                                        onSelectSortOption(option)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.filteredUsedLaptops.isEmpty()) {
                item {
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
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LaptopMac,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "No used laptops match those exact filters",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Try loosening your budget or condition filter to see certified ThinkPads, Latitudes & MacBooks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onResetFilters,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("used_reset_filters_button")
                            ) {
                                Text("Reset Used Filters")
                            }
                        }
                    }
                }
            } else if (isWideLayout) {
                val rows = uiState.filteredUsedLaptops.chunked(2)
                items(rows, key = { pair -> pair.joinToString("-") { it.id } }) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { used ->
                            UsedLaptopCard(
                                usedLaptop = used,
                                cachedThumbnail = storeThumbnails[used.id],
                                isFetchingThumbnail = used.id in fetchingThumbnailIds,
                                onRequestThumbnail = onRequestThumbnail,
                                onInspect = { onOpenUsedDetail(used.id) },
                                onBuyDirectly = { catalog, store -> onBuyDirectlyAtStore(catalog, store) },
                                onPreOrder = onPreOrder,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(uiState.filteredUsedLaptops, key = { it.id }) { used ->
                    UsedLaptopCard(
                        usedLaptop = used,
                        cachedThumbnail = storeThumbnails[used.id],
                        isFetchingThumbnail = used.id in fetchingThumbnailIds,
                        onRequestThumbnail = onRequestThumbnail,
                        onInspect = { onOpenUsedDetail(used.id) },
                        onBuyDirectly = { catalog, store -> onBuyDirectlyAtStore(catalog, store) },
                        onPreOrder = onPreOrder
                    )
                }
            }
        }
    }

    val detail = uiState.selectedDetailUsedLaptop
    if (detail != null) {
        UsedLaptopDetailDialog(
            usedLaptop = detail,
            cachedThumbnail = storeThumbnails[detail.id],
            isFetchingThumbnail = detail.id in fetchingThumbnailIds,
            thumbnailVerificationError = thumbnailVerificationErrors[detail.id],
            thumbnailStatusNote = thumbnailStatusNotes[detail.id],
            showSimpleTips = showSimpleTips,
            onRequestThumbnail = onRequestThumbnail,
            onRetryThumbnail = onRetryThumbnail,
            onBuyDirectlyAtStore = onBuyDirectlyAtStore,
            onPreOrder = onPreOrder,
            onDismiss = onDismissUsedDetail
        )
    }
}

@Composable
private fun UsedAntiScamBanner() {
    val semanticColors = LocalLaptopScoutColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = semanticColors.trustedContainer,
        border = BorderStroke(1.dp, semanticColors.trustedGreen.copy(alpha = 0.38f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("used_anti_scam_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = "Used laptop scam protection",
                tint = semanticColors.trustedGreen,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Safe Used Buying · Beat ₹11,990 Celerons & Photo Scams",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = semanticColors.onTrustedContainer
                )
                Text(
                    text = "Certified used business ThinkPads & Latitudes (₹14k–₹25k) run circles around brand-new ₹12k Celerons. Always pick 6–12 month warranty stores and avoid prepaid UPI classifieds.",
                    style = MaterialTheme.typography.bodySmall,
                    color = semanticColors.onTrustedContainer.copy(alpha = 0.92f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UsedLaptopCard(
    usedLaptop: UsedLaptop,
    cachedThumbnail: CachedStoreThumbnail?,
    isFetchingThumbnail: Boolean,
    onRequestThumbnail: (Laptop) -> Unit,
    onInspect: () -> Unit,
    onBuyDirectly: (Laptop, String) -> Unit,
    onPreOrder: (Laptop) -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalLaptopScoutColors.current
    val catalogLaptop = remember(usedLaptop) { usedLaptop.toCatalogLaptop() }
    val bestOffer = usedLaptop.bestTrustedOffer
    val buyVerdict = remember(catalogLaptop.id, bestOffer?.storeName, bestOffer?.price) {
        BenchmarkEngine.evaluateGoodOrBadBuy(catalogLaptop, bestOffer)
    }
    val fixability = remember(catalogLaptop.id) { BenchmarkEngine.evaluateFixability(catalogLaptop) }
    val (verdictBg, verdictFg, verdictIcon) = when (buyVerdict.rating) {
        BuyVerdictRating.GOOD_BUY -> Triple(
            semanticColors.trustedContainer,
            semanticColors.onTrustedContainer,
            Icons.Filled.ThumbUp
        )
        BuyVerdictRating.FAIR_BUY -> Triple(
            semanticColors.cautionContainer,
            semanticColors.onCautionContainer,
            Icons.Filled.WarningAmber
        )
        BuyVerdictRating.BAD_BUY -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Filled.ErrorOutline
        )
    }
    val conditionBg = when (usedLaptop.conditionGrade) {
        UsedConditionGrade.MINT -> semanticColors.trustedContainer
        UsedConditionGrade.GOOD -> MaterialTheme.colorScheme.primaryContainer
        else -> semanticColors.cautionContainer
    }
    val conditionFg = when (usedLaptop.conditionGrade) {
        UsedConditionGrade.MINT -> semanticColors.onTrustedContainer
        UsedConditionGrade.GOOD -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> semanticColors.onCautionContainer
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("used_card_${usedLaptop.id}")
            .clickable(onClick = onInspect),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (buyVerdict.rating == BuyVerdictRating.GOOD_BUY) 1.5.dp else 1.dp,
            color = if (buyVerdict.rating == BuyVerdictRating.BAD_BUY) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(
                    text = usedLaptop.conditionGrade.shortLabel,
                    icon = Icons.Filled.CheckCircle,
                    containerColor = conditionBg,
                    contentColor = conditionFg
                )
                StatusPill(
                    text = buyVerdict.badgeText,
                    icon = verdictIcon,
                    containerColor = verdictBg,
                    contentColor = verdictFg
                )
                if (usedLaptop.savingsVsNewPercent >= 20) {
                    StatusPill(
                        text = "-${usedLaptop.savingsVsNewPercent}% vs New",
                        icon = null,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LaptopProductImage(
                    laptop = catalogLaptop,
                    cachedThumbnail = cachedThumbnail,
                    isFetchingThumbnail = isFetchingThumbnail,
                    onRequestThumbnail = { onRequestThumbnail(catalogLaptop) },
                    modifier = Modifier
                        .size(width = 110.dp, height = 82.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "${usedLaptop.brand.uppercase()} · ${usedLaptop.releaseYear}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${usedLaptop.userRating} (${formatReviewCount(usedLaptop.reviewCount)})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = usedLaptop.fullDisplayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = usedLaptop.tagline,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SpecMiniPill(icon = Icons.Filled.Memory, label = usedLaptop.chipModel)
                SpecMiniPill(icon = null, label = "${usedLaptop.ramGb} GB · ${usedLaptop.formattedStorage}")
                SpecMiniPill(
                    icon = Icons.Filled.BatteryChargingFull,
                    label = "${usedLaptop.batteryHealthPercent}% Battery"
                )
                SpecMiniPill(
                    icon = Icons.Filled.Shield,
                    label = if (usedLaptop.warrantyMonths > 0) "${usedLaptop.warrantyMonths}-Mo Warranty" else "No Warranty"
                )
                SpecMiniPill(
                    icon = Icons.Filled.Build,
                    label = "${fixability.scoreOutOf10}/10 Fixable"
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = formatInr(usedLaptop.lowestUsedPrice),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "New ${formatInr(usedLaptop.originalNewPriceInr)}",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    textDecoration = TextDecoration.LineThrough,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (bestOffer != null) {
                                Text(
                                    text = "${bestOffer.storeName} (${bestOffer.storeRating}★) · ${usedLaptop.sortedOffers.size} listing(s)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (bestOffer.isRecommendedTrusted) {
                                        semanticColors.onTrustedContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                        TextButton(
                            onClick = onInspect,
                            modifier = Modifier.testTag("used_inspect_${usedLaptop.id}")
                        ) {
                            Text("Checklist & Stores")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val store = bestOffer?.storeName
                                if (store != null) {
                                    onBuyDirectly(catalogLaptop, store)
                                } else {
                                    onInspect()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("used_buy_${usedLaptop.id}")
                        ) {
                            Icon(Icons.Filled.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Buy Used", fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onPreOrder(catalogLaptop) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("used_preorder_${usedLaptop.id}")
                        ) {
                            Icon(Icons.Filled.EventAvailable, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Pre-Order", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
