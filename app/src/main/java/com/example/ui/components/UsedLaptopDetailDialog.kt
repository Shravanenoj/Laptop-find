package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BenchmarkEngine
import com.example.data.CachedStoreThumbnail
import com.example.model.Laptop
import com.example.model.StoreOffer
import com.example.model.UsedLaptop
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLaptopScoutColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UsedLaptopDetailDialog(
    usedLaptop: UsedLaptop,
    cachedThumbnail: CachedStoreThumbnail?,
    isFetchingThumbnail: Boolean,
    thumbnailVerificationError: String?,
    thumbnailStatusNote: String? = null,
    showSimpleTips: Boolean,
    onRequestThumbnail: (Laptop) -> Unit,
    onRetryThumbnail: (Laptop) -> Unit,
    onBuyDirectlyAtStore: (Laptop, String) -> Unit,
    onPreOrder: (Laptop) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val semanticColors = LocalLaptopScoutColors.current
    val catalogLaptop = remember(usedLaptop) { usedLaptop.toCatalogLaptop() }
    val benchmarkReport = remember(catalogLaptop.id) { BenchmarkEngine.evaluateLaptop(catalogLaptop) }
    val fixability = remember(catalogLaptop.id) { BenchmarkEngine.evaluateFixability(catalogLaptop) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = usedLaptop.fullDisplayName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${usedLaptop.conditionGrade.label} · ${usedLaptop.brand} (${catalogLaptop.companyName})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                            .size(width = 120.dp, height = 90.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = formatInr(usedLaptop.lowestUsedPrice),
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "New was ${formatInr(usedLaptop.originalNewPriceInr)}",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.bodySmall,
                            textDecoration = TextDecoration.LineThrough,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        StatusPill(
                            text = "Save ${usedLaptop.savingsVsNewPercent}% (${formatInr(usedLaptop.savingsVsNewAmount)})",
                            icon = Icons.Filled.Verified,
                            containerColor = semanticColors.trustedContainer,
                            contentColor = semanticColors.onTrustedContainer
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { onRetryThumbnail(catalogLaptop) },
                        enabled = !isFetchingThumbnail,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("used_retry_thumbnail_${usedLaptop.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isFetchingThumbnail) "Verifying photo..." else "Wrong Photo? Find & Verify Another",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                if (!thumbnailStatusNote.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semanticColors.trustedContainer.copy(alpha = 0.72f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = thumbnailStatusNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = semanticColors.onTrustedContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                if (!thumbnailVerificationError.isNullOrBlank()) {
                    Text(
                        text = thumbnailVerificationError,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SpecMiniPill(
                        icon = Icons.Filled.BatteryChargingFull,
                        label = "${usedLaptop.batteryHealthPercent}% Battery Health"
                    )
                    SpecMiniPill(
                        icon = Icons.Filled.Shield,
                        label = if (usedLaptop.warrantyMonths > 0) "${usedLaptop.warrantyMonths}-Mo Warranty" else "No Seller Warranty"
                    )
                    SpecMiniPill(
                        icon = Icons.Filled.Build,
                        label = "${fixability.scoreOutOf10}/10 Fixability (${fixability.tierLabel})"
                    )
                }

                Text(
                    text = usedLaptop.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Pre-Buy Inspection Checklist
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Used Laptop Inspection Checklist",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        usedLaptop.inspectionChecklist.forEach { checkItem ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = semanticColors.trustedGreen,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(15.dp)
                                )
                                Text(
                                    text = checkItem,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Fixability & Upgradeability Breakdown
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "Fixability & Repair Report (${fixability.scoreOutOf10}/10)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = fixability.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Text("• RAM: ${fixability.ramRepairNote}", style = MaterialTheme.typography.bodySmall)
                        Text("• Storage: ${fixability.storageRepairNote}", style = MaterialTheme.typography.bodySmall)
                        Text("• Battery: ${fixability.batteryRepairNote}", style = MaterialTheme.typography.bodySmall)
                        Text("• India Parts: ${fixability.sparePartsIndiaNote}", style = MaterialTheme.typography.bodySmall)
                    }
                }

                // Component Benchmark Card
                ComponentBenchmarkCard(
                    report = benchmarkReport,
                    showSimpleTips = showSimpleTips
                )

                // Store Listings with Anti-Scam Warnings
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Used & Refurbished Store Listings (${usedLaptop.sortedOffers.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    usedLaptop.sortedOffers.forEach { offer ->
                        UsedStoreOfferRow(
                            offer = offer,
                            onBuyDirectly = { onBuyDirectlyAtStore(catalogLaptop, offer.storeName) },
                            onInspectUrl = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(offer.url)))
                                }
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onPreOrder(catalogLaptop) },
                    modifier = Modifier.testTag("used_detail_preorder_${usedLaptop.id}")
                ) {
                    Icon(Icons.Filled.EventAvailable, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pre-Order")
                }
                val primaryStore = usedLaptop.bestTrustedOffer?.storeName
                Button(
                    onClick = {
                        if (primaryStore != null) {
                            onBuyDirectlyAtStore(catalogLaptop, primaryStore)
                        }
                    },
                    enabled = primaryStore != null,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("used_detail_buy_${usedLaptop.id}")
                ) {
                    Icon(Icons.Filled.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Buy Used")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun UsedStoreOfferRow(
    offer: StoreOffer,
    onBuyDirectly: () -> Unit,
    onInspectUrl: () -> Unit
) {
    val semanticColors = LocalLaptopScoutColors.current
    val (bg, fg, icon) = when {
        offer.isScamRisk -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Filled.WarningAmber
        )
        offer.isRecommendedTrusted -> Triple(
            semanticColors.trustedContainer,
            semanticColors.onTrustedContainer,
            Icons.Filled.Verified
        )
        else -> Triple(
            semanticColors.cautionContainer,
            semanticColors.onCautionContainer,
            Icons.Filled.Storefront
        )
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
                    Text(
                        text = "${offer.storeName} (${offer.storeRating}★)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = formatInr(offer.price),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleSmall,
                    color = fg
                )
            }
            Text(
                text = "${offer.shippingNote} · ${offer.warrantyNote}",
                style = MaterialTheme.typography.bodySmall,
                color = fg.copy(alpha = 0.9f)
            )
            Text(
                text = offer.buyerSafetyNote,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (offer.isScamRisk) FontWeight.Bold else FontWeight.Normal,
                color = fg
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onInspectUrl,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("Visit Store", color = fg, style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Button(
                    onClick = onBuyDirectly,
                    enabled = offer.inStock,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (offer.isScamRisk) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (offer.isScamRisk) "Buy (Risky)" else "Buy In App",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
