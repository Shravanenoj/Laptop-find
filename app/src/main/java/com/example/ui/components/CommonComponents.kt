package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import coil.compose.AsyncImage
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.example.data.BenchmarkEngine
import com.example.data.BuyVerdictRating
import com.example.data.CachedStoreThumbnail
import com.example.data.PriceDateHelper
import com.example.data.StoreThumbnailRepository
import com.example.model.Accessory
import com.example.model.AccessoryCategory
import com.example.model.DurabilityTier
import com.example.model.Laptop
import com.example.model.OUT_OF_STOCK_MESSAGE
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLaptopScoutColors
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

fun formatInr(amount: Int): String {
    val indiaLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()
    val formatter = NumberFormat.getIntegerInstance(indiaLocale)
    return "₹${formatter.format(amount)}"
}

fun formatCompactInr(amount: Int): String {
    return when {
        amount >= 10_000_000 -> {
            val cr = amount / 10_000_000.0
            val rounded = ((cr * 10).toInt()) / 10.0
            val label = if (rounded % 1.0 == 0.0) "${rounded.toInt()}" else "$rounded"
            "₹$label Cr"
        }
        amount >= 100_000 -> {
            val lakh = amount / 100_000.0
            val rounded = ((lakh * 10).toInt()) / 10.0
            val label = if (rounded % 1.0 == 0.0) "${rounded.toInt()}" else "$rounded"
            "₹$label L"
        }
        else -> formatInr(amount)
    }
}

fun formatReviewCount(count: Int): String {
    val indiaLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()
    val formatter = NumberFormat.getIntegerInstance(indiaLocale)
    return formatter.format(count.coerceAtLeast(1))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LaptopDealCard(
    laptop: Laptop,
    isSaved: Boolean,
    isInCompare: Boolean,
    isDurabilityPrioritized: Boolean,
    onCardClick: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleCompare: () -> Unit,
    onBuyDirectly: (() -> Unit)? = null,
    onPreOrder: (() -> Unit)? = null,
    cachedThumbnail: CachedStoreThumbnail? = null,
    isFetchingThumbnail: Boolean = false,
    onRequestThumbnail: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalLaptopScoutColors.current
    val bestOffer = laptop.bestInStockOffer
    val inStockStoreCount = laptop.inStockOffers.size
    val buyVerdict = androidx.compose.runtime.remember(laptop.id, bestOffer?.storeName, bestOffer?.price) {
        BenchmarkEngine.evaluateGoodOrBadBuy(laptop, bestOffer)
    }
    val (verdictContainer, verdictContent, verdictIcon) = when (buyVerdict.rating) {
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

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("laptop_card_${laptop.id}")
            .clickable(onClick = onCardClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (laptop.hasAnyInStock && buyVerdict.rating == BuyVerdictRating.GOOD_BUY) 1.5.dp else 1.dp,
            color = if (buyVerdict.rating == BuyVerdictRating.BAD_BUY) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            } else if (laptop.hasAnyInStock && (laptop.realCrossStoreSavings >= 2000 || laptop.ramUpgradeable)) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Top Good/Bad Verdict + Save / Compare Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(
                        text = buyVerdict.badgeText,
                        icon = verdictIcon,
                        containerColor = verdictContainer,
                        contentColor = verdictContent,
                        modifier = Modifier.testTag("card_verdict_${laptop.id}")
                    )
                    if (bestOffer != null && bestOffer.isRecommendedTrusted) {
                        StatusPill(
                            text = "${bestOffer.storeRating}★ Trusted",
                            icon = Icons.Filled.Verified,
                            containerColor = semanticColors.trustedContainer,
                            contentColor = semanticColors.onTrustedContainer
                        )
                    }
                    if (laptop.releaseYear >= 2025) {
                        StatusPill(
                            text = "${laptop.releaseYear}",
                            icon = null,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleCompare,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("compare_button_${laptop.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                            contentDescription = if (isInCompare) "Remove ${laptop.name} from compare" else "Add ${laptop.name} to compare",
                            tint = if (isInCompare) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onToggleSave,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("save_button_${laptop.id}")
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = if (isSaved) "Unsave ${laptop.name}" else "Save ${laptop.name}",
                            tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Laptop Photo + Title + Rating
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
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

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            text = "${laptop.userRating} (${formatReviewCount(laptop.reviewCount)})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = laptop.fullDisplayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    Text(
                        text = buyVerdict.shortReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (buyVerdict.rating == BuyVerdictRating.BAD_BUY) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val fixability = androidx.compose.runtime.remember(laptop.id) {
                BenchmarkEngine.evaluateFixability(laptop)
            }

            // Plain-English Spec Pills (Concise)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SpecMiniPill(
                    icon = Icons.Filled.Memory,
                    label = laptop.chipModel
                )
                SpecMiniPill(
                    icon = null,
                    label = "${laptop.ramGb} GB ${laptop.ramType.label}"
                )
                SpecMiniPill(
                    icon = Icons.Filled.Storage,
                    label = "${laptop.formattedStorage} ${laptop.storageType.label}"
                )
                SpecMiniPill(
                    icon = null,
                    label = "${laptop.screenInches}\" · ${laptop.batteryHours}h"
                )
                SpecMiniPill(
                    icon = Icons.Filled.Build,
                    label = "${fixability.scoreOutOf10}/10 Fixable (${fixability.tierLabel})"
                )
                if (isDurabilityPrioritized && laptop.durabilityTier.level >= DurabilityTier.ALUMINUM_UNIBODY.level) {
                    SpecMiniPill(
                        icon = Icons.Filled.Shield,
                        label = laptop.durabilityTier.label
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Price & Multi-Store Availability + Direct In-App Purchase / Pre-Order Footer
            if (bestOffer != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = formatInr(bestOffer.price),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (bestOffer.originalPrice > bestOffer.price) {
                                    Text(
                                        text = "MRP ${formatInr(bestOffer.originalPrice)}",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (bestOffer.isRecommendedTrusted) Icons.Filled.Verified else Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (bestOffer.isRecommendedTrusted) semanticColors.trustedGreen else MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "${bestOffer.storeName} (${bestOffer.storeRating}★) · $inStockStoreCount store${if (inStockStoreCount > 1) "s" else ""}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (bestOffer.isRecommendedTrusted) semanticColors.onTrustedContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (onBuyDirectly != null || onPreOrder != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (onBuyDirectly != null) {
                                    Button(
                                        onClick = onBuyDirectly,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("card_buy_in_app_${laptop.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ShoppingBag,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Buy In App", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
                                if (onPreOrder != null) {
                                    OutlinedButton(
                                        onClick = onPreOrder,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .height(44.dp)
                                            .testTag("card_preorder_${laptop.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.EventAvailable,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Pre-Order", maxLines = 1)
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Storefront,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Text(
                                        text = if (inStockStoreCount > 1) "$inStockStoreCount stores" else "1 website",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutOfStockNoticeBox(
                        storeCount = laptop.offers.size
                    )
                    if (onPreOrder != null) {
                        OutlinedButton(
                            onClick = onPreOrder,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("card_preorder_${laptop.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EventAvailable,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Pre-Order / Notify When Back in Stock (${formatInr(laptop.lowestPriceOverall)})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AccessoryProductImage(
    accessory: Accessory,
    fallbackIcon: ImageVector,
    cachedThumbnail: CachedStoreThumbnail? = null,
    isFetchingThumbnail: Boolean = false,
    onRequestThumbnail: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalLaptopScoutColors.current
    LaunchedEffect(accessory.id, cachedThumbnail?.file?.path) {
        if (cachedThumbnail == null) {
            onRequestThumbnail()
        }
    }

    val bestOffer = accessory.autoSelectedOffer ?: accessory.sortedOffers.firstOrNull()
    val thumbFile = cachedThumbnail?.file?.takeIf { it.exists() && it.length() > 0L }

    if (thumbFile != null) {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surface)
        ) {
            AsyncImage(
                model = thumbFile,
                contentDescription = "${accessory.name} thumbnail from ${cachedThumbnail.storeName}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp),
                shape = RoundedCornerShape(999.dp),
                color = semanticColors.trustedContainer.copy(alpha = 0.94f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (cachedThumbnail.geminiVerified) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "Verified by Gemini",
                            tint = semanticColors.trustedGreen,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                    Text(
                        text = cachedThumbnail.storeName,
                        style = MaterialTheme.typography.labelSmall,
                        color = semanticColors.onTrustedContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isFetchingThumbnail) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = fallbackIcon,
                        contentDescription = "${accessory.brand} ${accessory.name}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = bestOffer?.storeName ?: accessory.brand,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isFetchingThumbnail) "Verifying photo..." else accessory.category.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun OutOfStockNoticeBox(
    storeCount: Int? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = "Out of stock",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = OUT_OF_STOCK_MESSAGE,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                if (storeCount != null && storeCount > 0) {
                    Text(
                        text = "Checked $storeCount Indian stores · Tap to view listings",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    icon: ImageVector?,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = contentColor
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
    }
}

@Composable
fun TrustedBuyerSafetyBanner(modifier: Modifier = Modifier) {
    val semanticColors = LocalLaptopScoutColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("trusted_buyer_safety_banner"),
        shape = RoundedCornerShape(16.dp),
        color = semanticColors.trustedContainer,
        border = BorderStroke(1.dp, semanticColors.trustedGreen.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = "Trusted Indian store safety notice",
                tint = semanticColors.trustedGreen,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Buyer Safety Tip · Stick to 4.5★+ Trusted Stores",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = semanticColors.onTrustedContainer
                )
                Text(
                    text = "Buying from 4.5★+ Recommended Trusted Stores (Official Brand Stores, Croma, Reliance Digital, Vijay Sales, Amazon.in & Flipkart Authorized) ensures a genuine GST invoice, valid Indian brand warranty & safe returns.",
                    style = MaterialTheme.typography.bodySmall,
                    color = semanticColors.onTrustedContainer.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
fun SpecMiniPill(
    icon: ImageVector?,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun LaptopProductImage(
    laptop: Laptop,
    cachedThumbnail: CachedStoreThumbnail? = null,
    isFetchingThumbnail: Boolean = false,
    onRequestThumbnail: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalLaptopScoutColors.current
    LaunchedEffect(laptop.id, cachedThumbnail?.file?.path) {
        if (cachedThumbnail == null) {
            onRequestThumbnail()
        }
    }

    val bestOffer = StoreThumbnailRepository.bestValueOfferFor(laptop)
    val thumbFile = cachedThumbnail?.file?.takeIf { it.exists() && it.length() > 0L }

    if (thumbFile != null) {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surface)
        ) {
            AsyncImage(
                model = thumbFile,
                contentDescription = "${laptop.fullDisplayName} thumbnail from ${cachedThumbnail.storeName}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp),
                shape = RoundedCornerShape(999.dp),
                color = semanticColors.trustedContainer.copy(alpha = 0.94f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (cachedThumbnail.geminiVerified) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "Verified by Gemini",
                            tint = semanticColors.trustedGreen,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    Text(
                        text = cachedThumbnail.storeName,
                        style = MaterialTheme.typography.labelSmall,
                        color = semanticColors.onTrustedContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isFetchingThumbnail) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.LaptopMac,
                        contentDescription = "${laptop.companyName} ${laptop.fullDisplayName}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = bestOffer?.storeName ?: laptop.brand,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isFetchingThumbnail) {
                        "Checking store & Gemini..."
                    } else {
                        "No verified photo yet"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun PriceDateSelectorCard(
    formattedDate: String,
    isViewingToday: Boolean,
    saleTag: String?,
    onOpenDatePicker: () -> Unit,
    onResetToToday: () -> Unit,
    onSaveDate: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (isViewingToday) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isViewingToday) {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            }
        )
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
                    imageVector = if (isViewingToday) Icons.Filled.EventAvailable else Icons.Filled.CalendarMonth,
                    contentDescription = "Selected price check date",
                    tint = if (isViewingToday) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = if (isViewingToday) {
                            "Current Prices · $formattedDate"
                        } else {
                            "Prices for $formattedDate"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = saleTag?.let { "$it active on this date" }
                            ?: if (isViewingToday) "Live today across Indian stores" else "Historical / projected date snapshot",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!isViewingToday) {
                    TextButton(
                        onClick = onResetToToday,
                        modifier = Modifier.testTag("reset_today_date_button")
                    ) {
                        Text("Today")
                    }
                }
                if (onSaveDate != null) {
                    TextButton(
                        onClick = onSaveDate,
                        modifier = Modifier.testTag("save_selected_date_button")
                    ) {
                        Text("Save")
                    }
                }
                OutlinedButton(
                    onClick = onOpenDatePicker,
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("choose_date_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Date")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LaptopPriceDatePickerDialog(
    selectedDateMillis: Long,
    todayDateMillis: Long,
    onDateSelected: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)

    // Precompute key upcoming Indian sale dates relative to today
    val salePresets = rememberSaleDatePresets(todayDateMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val chosen = datePickerState.selectedDateMillis ?: selectedDateMillis
                    onDateSelected(chosen)
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_date_button")
            ) {
                Text("Check Prices")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                salePresets.forEach { (label, millis) ->
                    FilterChip(
                        selected = PriceDateHelper.toEpochDay(datePickerState.selectedDateMillis ?: selectedDateMillis) ==
                            PriceDateHelper.toEpochDay(millis),
                        onClick = { datePickerState.selectedDateMillis = millis },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = if (millis == todayDateMillis) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Today,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null
                    )
                }
            }
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun rememberSaleDatePresets(todayUtcMillis: Long): List<Pair<String, Long>> {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = todayUtcMillis
    }
    val year = cal.get(Calendar.YEAR)

    fun utcMillisFor(y: Int, monthZeroBased: Int, day: Int): Long {
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, monthZeroBased, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val yearEndSale = utcMillisFor(year, Calendar.DECEMBER, 25)
    val republicDayNext = utcMillisFor(year + 1, Calendar.JANUARY, 26)
    return listOf(
        "Today (Current)" to todayUtcMillis,
        "In 7 Days" to PriceDateHelper.addDaysUtcMillis(todayUtcMillis, 7),
        "Year-End Sale (25 Dec)" to yearEndSale,
        "Republic Day Sale (26 Jan)" to republicDayNext
    )
}

