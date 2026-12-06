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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AccessoryCatalogRepository
import com.example.data.CachedStoreThumbnail
import com.example.data.StoreThumbnailRepository
import com.example.model.Accessory
import com.example.model.AccessoryCategory
import com.example.model.AccessorySortOption
import com.example.ui.components.AccessoryProductImage
import com.example.ui.components.SpecMiniPill
import com.example.ui.components.StatusPill
import com.example.ui.components.formatInr
import com.example.ui.components.formatReviewCount
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLaptopScoutColors
import com.example.viewmodel.AccessoriesUiState
import kotlin.math.roundToInt

@Composable
fun AccessoriesScreen(
    uiState: AccessoriesUiState,
    storeThumbnails: Map<String, CachedStoreThumbnail> = emptyMap(),
    fetchingThumbnailIds: Set<String> = emptySet(),
    onRequestAccessoryThumbnail: (Accessory) -> Unit = {},
    onSelectCategory: (AccessoryCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectBrand: (String) -> Unit,
    onSelectSort: (AccessorySortOption) -> Unit,
    onSelectMaxPrice: (Int) -> Unit,
    onResetFilters: () -> Unit,
    onIncrementCart: (String) -> Unit,
    onDecrementCart: (String) -> Unit,
    onBuyNow: (Accessory) -> Unit,
    onOpenCartCheckout: () -> Unit,
    onOpenDetail: (Accessory) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSortMenu by remember { mutableStateOf(false) }

    val cartQuantities = uiState.cartQuantities
    val featuredMouse = remember(uiState.totalCatalogCount) {
        AccessoryCatalogRepository.allAccessories.firstOrNull {
            it.category == AccessoryCategory.MICE && it.autoSelectedOffer != null
        }
    }
    val featuredKeyboard = remember(uiState.totalCatalogCount) {
        AccessoryCatalogRepository.allAccessories.firstOrNull {
            it.category == AccessoryCategory.KEYBOARDS && it.autoSelectedOffer != null
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWideLayout = maxWidth >= 720.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp)
                .align(Alignment.TopCenter)
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hero Header mirroring Laptop Explore Screen
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Accessories & Gear",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${uiState.totalCatalogCount} gear items · Mice, keyboards, micro stickers, stands & warranties",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (uiState.selectedCategory != AccessoryCategory.ALL ||
                            uiState.selectedBrand != "All Brands" ||
                            uiState.searchQuery.isNotBlank() ||
                            uiState.maxPriceInr < AccessoryCatalogRepository.ACCESSORY_MAX_PRICE
                        ) {
                            OutlinedButton(
                                onClick = onResetFilters,
                                modifier = Modifier.height(44.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Show All (${uiState.totalCatalogCount})")
                            }
                        } else {
                            StatusPill(
                                text = "Direct Buy",
                                icon = Icons.Filled.ShoppingBag,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                // Everyone Buys a Keyboard & Mouse Starter Spotlight Card
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.05f),
                                            MaterialTheme.colorScheme.surface
                                        )
                                    )
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = "EVERYONE'S #1 ESSENTIAL SETUP",
                                    icon = Icons.Filled.Keyboard,
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                                val semanticColors = LocalLaptopScoutColors.current
                                StatusPill(
                                    text = "Trusted 4.5★+ Auto-Pick",
                                    icon = Icons.Filled.Verified,
                                    containerColor = semanticColors.trustedContainer,
                                    contentColor = semanticColors.onTrustedContainer
                                )
                            }
                            Text(
                                text = "Grab a Keyboard & Mouse First!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Almost nobody enjoys using a laptop without a proper mouse & keyboard (even dads invest in good ones!). Plus add micro stickers, stands, or extended warranty in 1 tap.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (featuredMouse != null && featuredKeyboard != null) {
                                    Button(
                                        onClick = {
                                            onIncrementCart(featuredMouse.id)
                                            onIncrementCart(featuredKeyboard.id)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("add_starter_keyboard_mouse_combo")
                                    ) {
                                        Icon(Icons.Filled.AddShoppingCart, null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            "+ Bundle Mouse & Keyboard (${formatInr(featuredMouse.autoPickPrice + featuredKeyboard.autoPickPrice)})"
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onSelectCategory(AccessoryCategory.MICE) },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Filled.Mouse, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Browse Mice")
                                }
                                OutlinedButton(
                                    onClick = { onSelectCategory(AccessoryCategory.KEYBOARDS) },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Filled.Keyboard, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Keyboards")
                                }
                                OutlinedButton(
                                    onClick = { onSelectCategory(AccessoryCategory.STICKERS) },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Filled.AutoFixHigh, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Micro Stickers & Stickers")
                                }
                            }
                        }
                    }
                }

                // Search Field (Mirroring Laptop Search Bar)
                item {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("accessories_search_input"),
                        placeholder = {
                            Text("Search mouse, keyboard, micro sticker, sticker, stand, warranty...")
                        },
                        leadingIcon = {
                            Icon(imageVector = Icons.Filled.Search, contentDescription = "Search accessories")
                        },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(imageVector = Icons.Filled.Clear, contentDescription = "Clear search")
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

                // Category Pills Strip (Easy for Beginners)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Choose Category",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(AccessoryCategory.entries, key = { it.name }) { category ->
                                val selected = uiState.selectedCategory == category
                                val count = uiState.categoryCounts[category] ?: 0
                                CategoryPillCard(
                                    category = category,
                                    count = count,
                                    selected = selected,
                                    onClick = { onSelectCategory(category) }
                                )
                            }
                        }
                        Text(
                            text = "${uiState.selectedCategory.label}: ${uiState.selectedCategory.helperSubtitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Budget Slider Card (Mirrors ExploreScreen BudgetSliderCard!)
                item {
                    AccessoryBudgetSliderCard(
                        maxPriceInr = uiState.maxPriceInr,
                        onSelectMaxPrice = onSelectMaxPrice
                    )
                }

                // Laptop-Style Spec / Brand / Sort Chips Row
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AccessoryQuickDropdownChip(
                                prefix = "Category",
                                selectedLabel = uiState.selectedCategory.shortLabel,
                                isActive = uiState.selectedCategory != AccessoryCategory.ALL,
                                options = AccessoryCategory.entries.map { it.label to it },
                                onSelect = onSelectCategory,
                                testTag = "accessories_category_dropdown_chip"
                            )
                            AccessoryQuickDropdownChip(
                                prefix = "Brand",
                                selectedLabel = uiState.selectedBrand,
                                isActive = uiState.selectedBrand != "All Brands",
                                options = uiState.availableBrands.map { it to it },
                                onSelect = onSelectBrand,
                                testTag = "accessories_brand_button"
                            )
                            FilterChip(
                                selected = uiState.selectedCategory == AccessoryCategory.STICKERS,
                                onClick = {
                                    onSelectCategory(
                                        if (uiState.selectedCategory == AccessoryCategory.STICKERS) {
                                            AccessoryCategory.ALL
                                        } else {
                                            AccessoryCategory.STICKERS
                                        }
                                    )
                                },
                                label = { Text("Micro Stickers & Stickers") },
                                leadingIcon = {
                                    Icon(Icons.Filled.AutoFixHigh, null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("quick_stickers_chip")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${uiState.accessories.size} of ${uiState.totalCatalogCount} gear items",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Box {
                                TextButton(
                                    onClick = { showSortMenu = true },
                                    modifier = Modifier.testTag("accessories_sort_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Sort,
                                        contentDescription = "Sort accessories",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(uiState.sortOption.label)
                                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }
                                ) {
                                    AccessorySortOption.entries.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option.label) },
                                            leadingIcon = if (option == uiState.sortOption) {
                                                { Icon(Icons.Filled.Check, contentDescription = null) }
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
                }

                if (uiState.accessories.isEmpty()) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "No matching accessories in this filter",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Try widening your budget slider or tapping Show All.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(onClick = onResetFilters) {
                                    Text("Reset All Filters")
                                }
                            }
                        }
                    }
                } else if (isWideLayout) {
                    val rows = uiState.accessories.chunked(2)
                    items(rows, key = { pair -> pair.joinToString("-") { it.id } }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { accessory ->
                                val cacheKey = StoreThumbnailRepository.accessoryThumbnailKey(accessory.id)
                                AccessoryCard(
                                    accessory = accessory,
                                    cartQty = cartQuantities[accessory.id] ?: 0,
                                    cachedThumbnail = storeThumbnails[cacheKey],
                                    isFetchingThumbnail = cacheKey in fetchingThumbnailIds,
                                    onRequestThumbnail = { onRequestAccessoryThumbnail(accessory) },
                                    onCardClick = { onOpenDetail(accessory) },
                                    onIncrementCart = { onIncrementCart(accessory.id) },
                                    onDecrementCart = { onDecrementCart(accessory.id) },
                                    onBuyNow = { onBuyNow(accessory) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(uiState.accessories, key = { it.id }) { accessory ->
                        val cacheKey = StoreThumbnailRepository.accessoryThumbnailKey(accessory.id)
                        AccessoryCard(
                            accessory = accessory,
                            cartQty = cartQuantities[accessory.id] ?: 0,
                            cachedThumbnail = storeThumbnails[cacheKey],
                            isFetchingThumbnail = cacheKey in fetchingThumbnailIds,
                            onRequestThumbnail = { onRequestAccessoryThumbnail(accessory) },
                            onCardClick = { onOpenDetail(accessory) },
                            onIncrementCart = { onIncrementCart(accessory.id) },
                            onDecrementCart = { onDecrementCart(accessory.id) },
                            onBuyNow = { onBuyNow(accessory) }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(if (uiState.totalCartCount > 0) 76.dp else 16.dp)) }
            }

            if (uiState.totalCartCount > 0) {
                Surface(
                    tonalElevation = 6.dp,
                    shadowElevation = 6.dp,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${uiState.totalCartCount} item${if (uiState.totalCartCount > 1) "s" else ""} · ${formatInr(uiState.totalCartPriceInr)}",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Auto-picked 4.5★+ lowest trusted stores",
                                style = MaterialTheme.typography.labelSmall,
                                color = LocalLaptopScoutColors.current.trustedGreen
                            )
                        }
                        Button(
                            onClick = onOpenCartCheckout,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("accessories_cart_checkout_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ShoppingBag,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Checkout Directly")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessoryBudgetSliderCard(
    maxPriceInr: Int,
    onSelectMaxPrice: (Int) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Max Accessory Budget",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Slide from ₹149 stickers to pro monitors",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = if (maxPriceInr >= AccessoryCatalogRepository.ACCESSORY_MAX_PRICE) {
                            "All Prices"
                        } else {
                            "Up to ${formatInr(maxPriceInr)}"
                        },
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Slider(
                value = maxPriceInr.toFloat(),
                onValueChange = { onSelectMaxPrice(it.roundToInt()) },
                valueRange = AccessoryCatalogRepository.ACCESSORY_MIN_PRICE.toFloat()..AccessoryCatalogRepository.ACCESSORY_MAX_PRICE.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("accessory_max_price_slider")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "All Prices" to AccessoryCatalogRepository.ACCESSORY_MAX_PRICE,
                    "Under ₹500" to 500,
                    "Under ₹1,500" to 1500,
                    "Under ₹5,000" to 5000,
                    "Under ₹15k" to 15000
                ).forEach { (label, cap) ->
                    FilterChip(
                        selected = maxPriceInr == cap,
                        onClick = { onSelectMaxPrice(cap) },
                        label = { Text(label) }
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> AccessoryQuickDropdownChip(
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
private fun CategoryPillCard(
    category: AccessoryCategory,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        modifier = Modifier.testTag("accessory_category_${category.name}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = categoryIcon(category),
                contentDescription = category.label,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = "${category.shortLabel} ($count)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun categoryIcon(category: AccessoryCategory): ImageVector = when (category) {
    AccessoryCategory.ALL -> Icons.Filled.Apps
    AccessoryCategory.MICE -> Icons.Filled.Mouse
    AccessoryCategory.KEYBOARDS -> Icons.Filled.Keyboard
    AccessoryCategory.STICKERS -> Icons.Filled.AutoFixHigh
    AccessoryCategory.MOUSEPADS_MATS -> Icons.Filled.AspectRatio
    AccessoryCategory.STANDS_COOLING -> Icons.Filled.SupportAgent
    AccessoryCategory.LIGHTS_AMBIENT -> Icons.Filled.Lightbulb
    AccessoryCategory.EXTENDED_WARRANTY -> Icons.Filled.VerifiedUser
    AccessoryCategory.DOCKS_CABLES -> Icons.Filled.Cable
    AccessoryCategory.CHARGERS_POWER -> Icons.Filled.BatteryChargingFull
    AccessoryCategory.BAGS_SLEEVES -> Icons.Filled.Backpack
    AccessoryCategory.AUDIO_WEBCAMS -> Icons.Filled.Headset
    AccessoryCategory.STORAGE_UPGRADES -> Icons.Filled.SdStorage
    AccessoryCategory.DESK_CLEANING -> Icons.Filled.DesktopWindows
    AccessoryCategory.NOVELTY_QUIRKY -> Icons.Filled.AutoAwesome
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccessoryCard(
    accessory: Accessory,
    cartQty: Int,
    cachedThumbnail: CachedStoreThumbnail? = null,
    isFetchingThumbnail: Boolean = false,
    onRequestThumbnail: () -> Unit = {},
    onCardClick: () -> Unit,
    onIncrementCart: () -> Unit,
    onDecrementCart: () -> Unit,
    onBuyNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val autoOffer = accessory.autoSelectedOffer

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("accessory_card_${accessory.id}")
            .clickable(onClick = onCardClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    StatusPill(
                        text = accessory.category.shortLabel,
                        icon = categoryIcon(accessory.category),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = accessory.brand,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${accessory.userRating} (${formatReviewCount(accessory.reviewCount)})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AccessoryProductImage(
                    accessory = accessory,
                    fallbackIcon = categoryIcon(accessory.category),
                    cachedThumbnail = cachedThumbnail,
                    isFetchingThumbnail = isFetchingThumbnail,
                    onRequestThumbnail = onRequestThumbnail,
                    modifier = Modifier
                        .size(width = 110.dp, height = 84.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = accessory.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = accessory.tagline,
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
                SpecMiniPill(icon = null, label = accessory.connectionOrSpec)
                SpecMiniPill(icon = null, label = accessory.warrantyLabel)
            }

            if (autoOffer != null) {
                val semanticColors = LocalLaptopScoutColors.current
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semanticColors.trustedContainer,
                    border = BorderStroke(1.dp, semanticColors.trustedGreen.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Verified,
                                    contentDescription = "Auto-picked trusted seller",
                                    tint = semanticColors.trustedGreen,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Auto-Picked: ${autoOffer.storeName} (${autoOffer.storeRating}★)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = semanticColors.onTrustedContainer
                                )
                            }
                            Text(
                                text = buildString {
                                    append("Best trusted price")
                                    if (accessory.savingsVsCostliestTrusted > 0) {
                                        append(" · Saves ${formatInr(accessory.savingsVsCostliestTrusted)}")
                                    }
                                    if (accessory.skippedRiskyOfferCount > 0) {
                                        append(" · Skipped risky offer")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = semanticColors.onTrustedContainer.copy(alpha = 0.9f)
                            )
                        }
                        Text(
                            text = formatInr(autoOffer.price),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge,
                            color = semanticColors.onTrustedContainer
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (cartQty <= 0) {
                    OutlinedButton(
                        onClick = onIncrementCart,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_cart_accessory_${accessory.id}"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddShoppingCart,
                            contentDescription = "Add ${accessory.name} to cart",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add")
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onDecrementCart,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Remove,
                                    contentDescription = "Decrease quantity"
                                )
                            }
                            Text(
                                text = "$cartQty",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(
                                onClick = onIncrementCart,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Increase quantity"
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onBuyNow,
                    enabled = autoOffer != null,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("buy_now_accessory_${accessory.id}"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ShoppingBag,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Buy Directly")
                }
            }
        }
    }
}
