package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BenchmarkEngine
import com.example.data.CachedStoreThumbnail
import com.example.model.Laptop
import com.example.model.OUT_OF_STOCK_MESSAGE
import com.example.ui.components.LaptopProductImage
import com.example.ui.components.formatInr
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun CompareScreen(
    compareLaptops: List<Laptop>,
    storeThumbnails: Map<String, CachedStoreThumbnail>,
    fetchingThumbnailIds: Set<String>,
    onRequestThumbnail: (Laptop) -> Unit,
    onOpenLaptopDetail: (String) -> Unit,
    onRemoveCompare: (String) -> Unit,
    onClearCompare: () -> Unit,
    onGoToExplore: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Compare Laptops",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Side-by-side specs & best store prices (up to 10)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (compareLaptops.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onClearCompare,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("clear_compare_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "Clear comparison",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear")
                        }
                    }
                }
            }

            if (compareLaptops.isEmpty()) {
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
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Pick 2 or 3 laptops to compare",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap the compare arrows icon on any laptop card to place them side by side.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onGoToExplore,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("compare_browse_button")
                            ) {
                                Text("Browse Laptops")
                            }
                        }
                    }
                }
            } else {
                val lowestPriceInSelection = compareLaptops.filter { it.hasAnyInStock }.minOfOrNull { it.lowestPriceOverall }
                val highestRam = compareLaptops.maxOfOrNull { it.ramGb }
                val highestStorage = compareLaptops.maxOfOrNull { it.storageGb }
                val highestBattery = compareLaptops.maxOfOrNull { it.batteryHours }
                val highestDurability = compareLaptops.maxOfOrNull { it.durabilityTier.level }
                val fixabilityByLaptop = compareLaptops.associate { it.id to BenchmarkEngine.evaluateFixability(it) }
                val highestFixability = fixabilityByLaptop.values.maxOfOrNull { it.scoreOutOf10 }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        compareLaptops.forEach { laptop ->
                            val fixabilityReport = fixabilityByLaptop[laptop.id]
                            CompareColumnCard(
                                laptop = laptop,
                                cachedThumbnail = storeThumbnails[laptop.id],
                                isFetchingThumbnail = laptop.id in fetchingThumbnailIds,
                                onRequestThumbnail = { onRequestThumbnail(laptop) },
                                isCheapest = lowestPriceInSelection != null && laptop.hasAnyInStock && laptop.lowestPriceOverall == lowestPriceInSelection,
                                isTopRam = laptop.ramGb == highestRam && compareLaptops.size > 1,
                                isTopStorage = laptop.storageGb == highestStorage && compareLaptops.size > 1,
                                isTopBattery = laptop.batteryHours == highestBattery && compareLaptops.size > 1,
                                isTopDurability = laptop.durabilityTier.level == highestDurability && compareLaptops.size > 1,
                                fixabilityValue = fixabilityReport?.let { "${it.scoreOutOf10}/10 · ${it.tierLabel}" } ?: "5/10",
                                isTopFixability = fixabilityReport?.scoreOutOf10 == highestFixability && compareLaptops.size > 1,
                                onOpenDetail = { onOpenLaptopDetail(laptop.id) },
                                onRemove = { onRemoveCompare(laptop.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareColumnCard(
    laptop: Laptop,
    cachedThumbnail: CachedStoreThumbnail?,
    isFetchingThumbnail: Boolean,
    onRequestThumbnail: () -> Unit,
    isCheapest: Boolean,
    isTopRam: Boolean,
    isTopStorage: Boolean,
    isTopBattery: Boolean,
    isTopDurability: Boolean,
    fixabilityValue: String,
    isTopFixability: Boolean,
    onOpenDetail: () -> Unit,
    onRemove: () -> Unit
) {
    val bestOffer = laptop.bestInStockOffer

    Card(
        modifier = Modifier
            .width(248.dp)
            .clickable(onClick = onOpenDetail)
            .testTag("compare_column_${laptop.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${laptop.brand.uppercase()} · ${laptop.companyName}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Remove ${laptop.fullDisplayName}"
                    )
                }
            }

            LaptopProductImage(
                laptop = laptop,
                cachedThumbnail = cachedThumbnail,
                isFetchingThumbnail = isFetchingThumbnail,
                onRequestThumbnail = onRequestThumbnail,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(12.dp))
            )

            Text(
                text = laptop.fullDisplayName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            HorizontalDivider()

            if (bestOffer != null) {
                CompareSpecRow(
                    label = "Best Store Price",
                    value = "${formatInr(bestOffer.price)} (${bestOffer.storeName} · ${bestOffer.storeRating}★)",
                    highlight = isCheapest
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f)
                ) {
                    Text(
                        text = OUT_OF_STOCK_MESSAGE,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            CompareSpecRow(
                label = "User Rating",
                value = "${laptop.userRating}★ (${com.example.ui.components.formatReviewCount(laptop.reviewCount)} reviews)"
            )
            CompareSpecRow(label = "Company", value = laptop.companyName)
            CompareSpecRow(label = "Chip", value = laptop.chipModel)
            CompareSpecRow(
                label = "RAM",
                value = "${laptop.ramGb} GB ${laptop.ramType.label}",
                highlight = isTopRam
            )
            CompareSpecRow(
                label = "Storage",
                value = "${laptop.formattedStorage} ${laptop.storageType.label}",
                highlight = isTopStorage
            )
            CompareSpecRow(
                label = "Durability",
                value = laptop.durabilityTier.label,
                highlight = isTopDurability
            )
            CompareSpecRow(
                label = "Fixability",
                value = fixabilityValue,
                highlight = isTopFixability
            )
            CompareSpecRow(label = "Screen", value = "${laptop.screenInches}\"")
            CompareSpecRow(label = "Graphics", value = laptop.graphicsModel)
            CompareSpecRow(
                label = "Battery",
                value = "${laptop.batteryHours} hrs",
                highlight = isTopBattery
            )
            CompareSpecRow(label = "OS", value = laptop.os.label)
        }
    }
}

@Composable
private fun CompareSpecRow(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = if (label == "Best Store Price") JetBrainsMonoFamily else null,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
            color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
        )
    }
}
