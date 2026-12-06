package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BudgetScaleHelper
import com.example.data.LaptopCatalogRepository
import com.example.model.BatteryTier
import com.example.model.ChipBrand
import com.example.model.DisplayPanelFilter
import com.example.model.DurabilityTier
import com.example.model.FixabilityTier
import com.example.model.GraphicsType
import com.example.model.LaptopFilterState
import com.example.model.LaptopFormFactorFilter
import com.example.model.OsType
import com.example.model.RamSizeOption
import com.example.model.RamType
import com.example.model.RefreshRateFilter
import com.example.model.ReleaseGeneration
import com.example.model.ScreenSizeCategory
import com.example.model.StorageCapacityOption
import com.example.model.StorageType
import com.example.model.WeightTier
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.roundToInt

data class FilterSheetCallbacks(
    val onSelectBrand: (String) -> Unit,
    val onSelectFormFactor: (LaptopFormFactorFilter) -> Unit,
    val onSelectReleaseGeneration: (ReleaseGeneration) -> Unit,
    val onSelectChip: (ChipBrand) -> Unit,
    val onUpdatePriceRange: (Int, Int) -> Unit,
    val onSelectRamSize: (RamSizeOption) -> Unit,
    val onSelectRamType: (RamType) -> Unit,
    val onSelectStorageType: (StorageType) -> Unit,
    val onSelectStorageCapacity: (StorageCapacityOption) -> Unit,
    val onSelectDurability: (DurabilityTier) -> Unit,
    val onSelectFixability: (FixabilityTier) -> Unit = {},
    val onSelectScreenSize: (ScreenSizeCategory) -> Unit,
    val onSelectDisplayPanel: (DisplayPanelFilter) -> Unit,
    val onSelectRefreshRate: (RefreshRateFilter) -> Unit,
    val onSelectWeightTier: (WeightTier) -> Unit,
    val onSelectGraphics: (GraphicsType) -> Unit,
    val onSelectOs: (OsType) -> Unit,
    val onSelectBattery: (BatteryTier) -> Unit,
    val onSelectStore: (String) -> Unit,
    val onToggleInStockOnly: (Boolean) -> Unit,
    val onToggleUpgradeableRam: (Boolean) -> Unit,
    val onToggleUpgradeableStorage: (Boolean) -> Unit,
    val onToggleTouchscreen: (Boolean) -> Unit,
    val onToggleBacklitKeyboard: (Boolean) -> Unit,
    val onToggleThunderboltUsb4: (Boolean) -> Unit,
    val onToggleFullPorts: (Boolean) -> Unit,
    val onToggleCopilotAiNpu: (Boolean) -> Unit,
    val onToggleSingleStoreListings: (Boolean) -> Unit,
    val onResetAll: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterBottomSheet(
    filterState: LaptopFilterState,
    availableBrands: List<String>,
    availableStores: List<String>,
    matchingCount: Int,
    onDismiss: () -> Unit,
    callbacks: FilterSheetCallbacks
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Customize Every Spec",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Pick any brand, year, screen, port, store, or leave on Any",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = callbacks.onResetAll,
                    modifier = Modifier.testTag("sheet_reset_filters_button")
                ) {
                    Text("Reset All")
                }
            }

            HorizontalDivider(modifier = Modifier.padding(top = 8.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 1. Price Range (smooth everyday precision + Luxury up to World's Most Expensive ₹30 Cr)
                var sheetSliderPosition by remember(filterState.minPrice, filterState.maxPrice) {
                    mutableStateOf(
                        BudgetScaleHelper.priceToSlider(filterState.minPrice)..BudgetScaleHelper.priceToSlider(filterState.maxPrice)
                    )
                }
                val sheetMinPrice = BudgetScaleHelper.sliderToPrice(sheetSliderPosition.start)
                val sheetMaxPrice = BudgetScaleHelper.sliderToPrice(sheetSliderPosition.endInclusive)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Price Range",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${formatCompactInr(sheetMinPrice)} – ${formatCompactInr(sheetMaxPrice)}",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    RangeSlider(
                        value = sheetSliderPosition,
                        onValueChange = { range -> sheetSliderPosition = range },
                        onValueChangeFinished = {
                            callbacks.onUpdatePriceRange(
                                BudgetScaleHelper.sliderToPrice(sheetSliderPosition.start),
                                BudgetScaleHelper.sliderToPrice(sheetSliderPosition.endInclusive)
                            )
                        },
                        valueRange = 0f..1f,
                        modifier = Modifier.testTag("sheet_price_slider")
                    )
                }

                // 2. Laptop Brand
                FilterSection(title = "Laptop Brand", subtitle = "Choose any maker or keep all") {
                    availableBrands.forEach { brand ->
                        SimpleFilterChip(
                            label = if (brand == "Any") "All Brands" else brand,
                            selected = filterState.selectedBrand.equals(brand, ignoreCase = true),
                            onClick = { callbacks.onSelectBrand(brand) }
                        )
                    }
                }

                // 3. Laptop Type / Form Factor
                FilterSection(title = "Laptop Type", subtitle = filterState.formFactor.plainDesc) {
                    LaptopFormFactorFilter.entries.forEach { ff ->
                        SimpleFilterChip(
                            label = ff.label,
                            selected = filterState.formFactor == ff,
                            onClick = { callbacks.onSelectFormFactor(ff) }
                        )
                    }
                }

                // 4. Release Year / Newest Models
                FilterSection(title = "Model Release Year", subtitle = "Include newest 2025–2026 laptops or proven value") {
                    ReleaseGeneration.entries.forEach { gen ->
                        SimpleFilterChip(
                            label = gen.label,
                            selected = filterState.releaseGeneration == gen,
                            onClick = { callbacks.onSelectReleaseGeneration(gen) }
                        )
                    }
                }

                // 5. Processor
                FilterSection(title = "Processor (Chip)", subtitle = "AMD, Intel, Apple Silicon, or Snapdragon") {
                    ChipBrand.entries.forEach { brand ->
                        SimpleFilterChip(
                            label = brand.label,
                            selected = filterState.chipBrand == brand,
                            onClick = { callbacks.onSelectChip(brand) }
                        )
                    }
                }

                // 6. RAM Size
                FilterSection(title = "RAM Size (Memory)", subtitle = "From 4 GB study laptops to 64 GB+ workstations") {
                    RamSizeOption.entries.forEach { size ->
                        SimpleFilterChip(
                            label = size.label,
                            selected = filterState.ramSize == size,
                            onClick = { callbacks.onSelectRamSize(size) }
                        )
                    }
                }

                // 7. RAM Type
                FilterSection(title = "RAM Type", subtitle = filterState.ramType.plainHint) {
                    RamType.entries.forEach { type ->
                        SimpleFilterChip(
                            label = type.label,
                            selected = filterState.ramType == type,
                            onClick = { callbacks.onSelectRamType(type) }
                        )
                    }
                }

                // 8. Storage Space
                FilterSection(title = "Storage Space", subtitle = "From 128 GB to 4 TB+") {
                    StorageCapacityOption.entries.forEach { cap ->
                        SimpleFilterChip(
                            label = cap.label,
                            selected = filterState.storageCapacity == cap,
                            onClick = { callbacks.onSelectStorageCapacity(cap) }
                        )
                    }
                }

                // 9. Storage Type
                FilterSection(title = "Storage Type", subtitle = filterState.storageType.plainHint) {
                    StorageType.entries.forEach { st ->
                        SimpleFilterChip(
                            label = st.label,
                            selected = filterState.storageType == st,
                            onClick = { callbacks.onSelectStorageType(st) }
                        )
                    }
                }

                // 10. Display Panel & Refresh Rate
                FilterSection(title = "Display Panel", subtitle = filterState.displayPanel.plainHint) {
                    DisplayPanelFilter.entries.forEach { panel ->
                        SimpleFilterChip(
                            label = panel.label,
                            selected = filterState.displayPanel == panel,
                            onClick = { callbacks.onSelectDisplayPanel(panel) }
                        )
                    }
                }

                FilterSection(title = "Screen Smoothness (Refresh Rate)", subtitle = "120Hz+ feels extra smooth for scrolling & gaming") {
                    RefreshRateFilter.entries.forEach { hz ->
                        SimpleFilterChip(
                            label = hz.label,
                            selected = filterState.refreshRateTier == hz,
                            onClick = { callbacks.onSelectRefreshRate(hz) }
                        )
                    }
                }

                // 11. Screen Size
                FilterSection(title = "Screen Size", subtitle = "Compact is easiest to carry; larger gives more workspace") {
                    ScreenSizeCategory.entries.forEach { size ->
                        val text = if (size == ScreenSizeCategory.ANY) size.label else "${size.label} (${size.rangeDesc})"
                        SimpleFilterChip(
                            label = text,
                            selected = filterState.screenSize == size,
                            onClick = { callbacks.onSelectScreenSize(size) }
                        )
                    }
                }

                // 12. Graphics
                FilterSection(title = "Graphics (GPU)", subtitle = filterState.graphicsType.plainHint) {
                    GraphicsType.entries.forEach { gpu ->
                        SimpleFilterChip(
                            label = gpu.label,
                            selected = filterState.graphicsType == gpu,
                            onClick = { callbacks.onSelectGraphics(gpu) }
                        )
                    }
                }

                // 13. Durability, Fixability & Weight
                FilterSection(title = "Durability & Build Quality", subtitle = filterState.durabilityTier.plainDesc) {
                    DurabilityTier.entries.forEach { tier ->
                        SimpleFilterChip(
                            label = tier.label,
                            selected = filterState.durabilityTier == tier,
                            onClick = { callbacks.onSelectDurability(tier) }
                        )
                    }
                }

                FilterSection(
                    title = "Fixability & Repairability",
                    subtitle = "How easily RAM, SSD & battery can be upgraded or repaired"
                ) {
                    FixabilityTier.entries.forEach { tier ->
                        SimpleFilterChip(
                            label = tier.label,
                            selected = filterState.fixabilityTier == tier,
                            onClick = { callbacks.onSelectFixability(tier) }
                        )
                    }
                }

                FilterSection(title = "Weight & Portability", subtitle = "How light it feels in a backpack") {
                    WeightTier.entries.forEach { wt ->
                        SimpleFilterChip(
                            label = wt.label,
                            selected = filterState.weightTier == wt,
                            onClick = { callbacks.onSelectWeightTier(wt) }
                        )
                    }
                }

                // 14. OS & Battery
                FilterSection(title = "Operating System", subtitle = "Choose your preferred system") {
                    OsType.entries.forEach { os ->
                        SimpleFilterChip(
                            label = os.label,
                            selected = filterState.osType == os,
                            onClick = { callbacks.onSelectOs(os) }
                        )
                    }
                }

                FilterSection(title = "Battery Life", subtitle = "Estimated unplugged everyday use") {
                    BatteryTier.entries.forEach { battery ->
                        SimpleFilterChip(
                            label = battery.label,
                            selected = filterState.batteryTier == battery,
                            onClick = { callbacks.onSelectBattery(battery) }
                        )
                    }
                }

                // 15. Retailer / Website
                FilterSection(title = "Store / Website", subtitle = "All stores shown by default, including single-website listings") {
                    availableStores.forEach { store ->
                        SimpleFilterChip(
                            label = if (store == "Any") "All Websites" else store,
                            selected = filterState.selectedStore.equals(store, ignoreCase = true),
                            onClick = { callbacks.onSelectStore(store) }
                        )
                    }
                }

                // 16. Ports & Hardware Toggles
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Ports, Screen & Hardware Extras",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SwitchRowItem(
                        title = "Touchscreen Display",
                        subtitle = "Tap, draw, or fold flat with finger/stylus",
                        checked = filterState.onlyTouchscreen,
                        onCheckedChange = callbacks.onToggleTouchscreen
                    )
                    SwitchRowItem(
                        title = "Backlit Keyboard",
                        subtitle = "Lit keys for typing in dim rooms",
                        checked = filterState.onlyBacklitKeyboard,
                        onCheckedChange = callbacks.onToggleBacklitKeyboard
                    )
                    SwitchRowItem(
                        title = "Upgradeable RAM",
                        subtitle = "Add more memory yourself later",
                        checked = filterState.onlyUpgradeableRam,
                        onCheckedChange = callbacks.onToggleUpgradeableRam
                    )
                    SwitchRowItem(
                        title = "Upgradeable Storage",
                        subtitle = "Swap in a bigger SSD later",
                        checked = filterState.onlyUpgradeableStorage,
                        onCheckedChange = callbacks.onToggleUpgradeableStorage
                    )
                    SwitchRowItem(
                        title = "Thunderbolt / USB4 Port",
                        subtitle = "Fast external monitors, docks & SSDs",
                        checked = filterState.onlyThunderboltUsb4,
                        onCheckedChange = callbacks.onToggleThunderboltUsb4
                    )
                    SwitchRowItem(
                        title = "Full-Size Ports (HDMI / SD / LAN)",
                        subtitle = "Connect monitors & drives without dongles",
                        checked = filterState.onlyFullPorts,
                        onCheckedChange = callbacks.onToggleFullPorts
                    )
                    SwitchRowItem(
                        title = "AI NPU / Copilot+ Ready",
                        subtitle = "Built-in neural chip for on-device AI",
                        checked = filterState.onlyCopilotAiNpu,
                        onCheckedChange = callbacks.onToggleCopilotAiNpu
                    )
                    SwitchRowItem(
                        title = "Only show in-stock laptops",
                        subtitle = "Hide models sold out on every store",
                        checked = filterState.inStockOnly,
                        onCheckedChange = callbacks.onToggleInStockOnly
                    )
                    SwitchRowItem(
                        title = "Only single-website exclusives",
                        subtitle = "Filter to models sold on just 1 website",
                        checked = filterState.onlySingleStoreListings,
                        onCheckedChange = callbacks.onToggleSingleStoreListings
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            HorizontalDivider()

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .height(52.dp)
                    .testTag("sheet_apply_filters_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Text(
                    text = "Show $matchingCount ${if (matchingCount == 1) "Laptop" else "Laptops"}",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSection(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun SimpleFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label, style = MaterialTheme.typography.labelLarge) },
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null
                )
            }
        } else null
    )
}

@Composable
private fun SwitchRowItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
