package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Monitor
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CachedStoreThumbnail
import com.example.data.RetailerAggregator
import com.example.data.StoreThumbnailRepository
import com.example.model.Laptop
import com.example.model.OUT_OF_STOCK_MESSAGE
import com.example.model.StoreOffer
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import com.example.data.BenchmarkEngine
import com.example.data.BuyVerdictRating
import com.example.ui.components.ComponentBenchmarkCard
import com.example.ui.components.LaptopPriceDatePickerDialog
import com.example.ui.components.LaptopProductImage
import com.example.ui.components.OutOfStockNoticeBox
import com.example.ui.components.PriceDateSelectorCard
import com.example.ui.components.PriceHistoryChartCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TrustedBuyerSafetyBanner
import com.example.ui.components.formatInr
import com.example.ui.components.formatReviewCount
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLaptopScoutColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LaptopDetailScreen(
    laptop: Laptop,
    cachedThumbnail: CachedStoreThumbnail?,
    isFetchingThumbnail: Boolean,
    formattedSelectedDate: String,
    isViewingToday: Boolean,
    activeSaleWindowTag: String?,
    selectedDateMillis: Long,
    todayDateMillis: Long,
    isSaved: Boolean,
    isInCompare: Boolean,
    onBack: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleCompare: () -> Unit,
    onRequestThumbnail: () -> Unit,
    onRetryThumbnail: () -> Unit,
    onSelectPriceDate: (Long) -> Unit,
    onResetToToday: () -> Unit,
    onSaveDateClick: () -> Unit,
    onPreOrderClick: () -> Unit,
    onBuyDirectlyAtStore: (storeName: String?) -> Unit = {},
    onOpenUpgradeCenter: (laptopId: String) -> Unit = {},
    showSimpleTips: Boolean = true,
    thumbnailVerificationError: String? = null,
    thumbnailStatusNote: String? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val semantic = LocalLaptopScoutColors.current
    val sortedOffers = remember(laptop) { laptop.sortedOffers }
    val honestNotes = remember(laptop) { RetailerAggregator.honestBuyerNotes(laptop) }
    val lowestInStockPrice = laptop.bestInStockOffer?.price
    val buyVerdict = remember(laptop.id, laptop.bestInStockOffer?.storeName, laptop.bestInStockOffer?.price) {
        BenchmarkEngine.evaluateGoodOrBadBuy(laptop, laptop.bestInStockOffer)
    }
    var showDatePicker by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = laptop.brand,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to laptops"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onToggleCompare,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_compare_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                            contentDescription = if (isInCompare) "Remove from compare" else "Add to compare",
                            tint = if (isInCompare) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onToggleSave,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_save_button")
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = if (isSaved) "Unsave laptop" else "Save laptop",
                            tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero Photo & Name Card
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            LaptopProductImage(
                                laptop = laptop,
                                cachedThumbnail = cachedThumbnail,
                                isFetchingThumbnail = isFetchingThumbnail,
                                onRequestThumbnail = onRequestThumbnail,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            val bestValueStore = StoreThumbnailRepository.bestValueOfferFor(laptop)
                            if (cachedThumbnail != null) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = semantic.trustedContainer.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, semantic.trustedGreen.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Verified,
                                            contentDescription = "Gemini security verified laptop thumbnail",
                                            tint = semantic.trustedGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Gemini Verified Laptop Photo · from ${cachedThumbnail.storeName}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = semantic.onTrustedContainer
                                            )
                                            if (cachedThumbnail.verificationNote.isNotBlank()) {
                                                Text(
                                                    text = cachedThumbnail.verificationNote,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = semantic.onTrustedContainer.copy(alpha = 0.85f),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = onRetryThumbnail,
                                    enabled = !isFetchingThumbnail,
                                    modifier = Modifier
                                        .height(44.dp)
                                        .testTag("detail_reverify_photo_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Re-verify or replace store thumbnail",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isFetchingThumbnail) "Checking Store & Gemini..." else "Wrong Photo? Find & Verify Another",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                                if (!thumbnailStatusNote.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = semantic.trustedContainer.copy(alpha = 0.72f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = thumbnailStatusNote,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semantic.onTrustedContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            } else {
                                if (!thumbnailStatusNote.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = semantic.trustedContainer.copy(alpha = 0.72f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 6.dp)
                                    ) {
                                        Text(
                                            text = thumbnailStatusNote,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semantic.onTrustedContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                if (!thumbnailVerificationError.isNullOrBlank()) {
                                    Text(
                                        text = "Security check note: $thumbnailVerificationError",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                }
                                if (bestValueStore != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = onRetryThumbnail,
                                            enabled = !isFetchingThumbnail,
                                            modifier = Modifier
                                                .height(44.dp)
                                                .testTag("detail_retry_photo_button"),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Refresh,
                                                contentDescription = "Retry store thumbnail",
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (isFetchingThumbnail) "Checking Store & Gemini..." else "Verify ${bestValueStore.storeName} Photo",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                try {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(bestValueStore.url))
                                                    )
                                                } catch (_: Exception) {
                                                    coroutineScope.launch {
                                                        snackbarHostState.showSnackbar("Could not open ${bestValueStore.storeName}")
                                                    }
                                                }
                                            },
                                            modifier = Modifier.height(44.dp)
                                        ) {
                                            Text("Open Store Photos")
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${laptop.brand.uppercase()} · ${laptop.companyName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${laptop.userRating} / 5.0 (${formatReviewCount(laptop.reviewCount)} reviews)",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = laptop.fullDisplayName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = laptop.tagline,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            if (!laptop.hasAnyInStock) {
                                OutOfStockNoticeBox(storeCount = laptop.offers.size)
                            } else {
                                laptop.bestInStockOffer?.let { best ->
                                    Row(
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "From ${formatInr(best.price)}",
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        if (best.originalPrice > best.price) {
                                            Text(
                                                text = "Official MRP ${formatInr(best.originalPrice)}",
                                                fontFamily = JetBrainsMonoFamily,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Button(
                                onClick = { onBuyDirectlyAtStore(null) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("detail_buy_directly_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ShoppingBag,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Buy Directly In App & Bundle")
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onPreOrderClick,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("detail_preorder_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(
                                        text = "Pre-Order ($formattedSelectedDate)",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onOpenUpgradeCenter(laptop.id) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("detail_upgrade_check_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Speed,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Benchmarks",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Prominent Good / Bad Buy Verdict Card
                item {
                    val verdictContainer = when (buyVerdict.rating) {
                        BuyVerdictRating.GOOD_BUY -> semantic.trustedContainer
                        BuyVerdictRating.FAIR_BUY -> semantic.cautionContainer
                        BuyVerdictRating.BAD_BUY -> MaterialTheme.colorScheme.errorContainer
                    }
                    val verdictContent = when (buyVerdict.rating) {
                        BuyVerdictRating.GOOD_BUY -> semantic.onTrustedContainer
                        BuyVerdictRating.FAIR_BUY -> semantic.onCautionContainer
                        BuyVerdictRating.BAD_BUY -> MaterialTheme.colorScheme.onErrorContainer
                    }
                    val verdictAccent = when (buyVerdict.rating) {
                        BuyVerdictRating.GOOD_BUY -> semantic.trustedGreen
                        BuyVerdictRating.FAIR_BUY -> semantic.cautionAmber
                        BuyVerdictRating.BAD_BUY -> MaterialTheme.colorScheme.error
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("detail_good_or_bad_card"),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = verdictContainer),
                        border = BorderStroke(1.dp, verdictAccent.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = when (buyVerdict.rating) {
                                        BuyVerdictRating.GOOD_BUY -> Icons.Filled.Verified
                                        BuyVerdictRating.FAIR_BUY -> Icons.Filled.WarningAmber
                                        BuyVerdictRating.BAD_BUY -> Icons.Filled.ErrorOutline
                                    },
                                    contentDescription = buyVerdict.badgeText,
                                    tint = verdictAccent
                                )
                                Text(
                                    text = "Is This Laptop Good or Bad? · ${buyVerdict.badgeText}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = verdictContent
                                )
                            }
                            Text(
                                text = buyVerdict.detailExplanation,
                                style = MaterialTheme.typography.bodyMedium,
                                color = verdictContent
                            )
                        }
                    }
                }

                // Interactive INR Price History Chart (30D / 3M / 6M + Deal Verdict Badge)
                item {
                    PriceHistoryChartCard(
                        laptop = laptop,
                        referenceUtcMillis = selectedDateMillis
                    )
                }

                // Component-by-Component Benchmark Scores + Upgrade Verdict
                item {
                    val benchmarkReport = remember(laptop) { BenchmarkEngine.evaluateLaptop(laptop) }
                    ComponentBenchmarkCard(
                        report = benchmarkReport,
                        showSimpleTips = showSimpleTips
                    )
                }

                // Durability & Longevity Card
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = "Durability rating",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(26.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Build & Durability: ${laptop.durabilityTier.label}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = laptop.durabilityNotes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = buildString {
                                        append("Repairability: ")
                                        append(if (laptop.ramUpgradeable) "RAM upgradeable" else "RAM soldered")
                                        append(" · ")
                                        append(if (laptop.storageUpgradeable) "SSD upgradeable" else "SSD fixed")
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Fixability Score & Repair Breakdown Card
                item {
                    val fixability = remember(laptop.id, laptop.ramUpgradeable, laptop.storageUpgradeable) {
                        BenchmarkEngine.evaluateFixability(laptop)
                    }
                    val fixContainer = when {
                        fixability.scoreOutOf10 >= 8 -> semantic.trustedContainer.copy(alpha = 0.65f)
                        fixability.scoreOutOf10 >= 5 -> semantic.cautionContainer.copy(alpha = 0.6f)
                        else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                    }
                    val fixAccent = when {
                        fixability.scoreOutOf10 >= 8 -> semantic.trustedGreen
                        fixability.scoreOutOf10 >= 5 -> semantic.cautionAmber
                        else -> MaterialTheme.colorScheme.error
                    }
                    val fixTextColor = when {
                        fixability.scoreOutOf10 >= 8 -> semantic.onTrustedContainer
                        fixability.scoreOutOf10 >= 5 -> semantic.onCautionContainer
                        else -> MaterialTheme.colorScheme.onErrorContainer
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("detail_fixability_card"),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = fixContainer),
                        border = BorderStroke(1.dp, fixAccent.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Build,
                                        contentDescription = "Fixability score",
                                        tint = fixAccent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = "Fixability & Repair Score",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = fixTextColor
                                    )
                                }
                                StatusPill(
                                    text = "${fixability.scoreOutOf10}/10 · ${fixability.tierLabel}",
                                    icon = Icons.Filled.Build,
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    contentColor = fixAccent
                                )
                            }
                            Text(
                                text = fixability.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = fixTextColor
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "• RAM Upgrade: ${fixability.ramRepairNote}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "• Storage / SSD: ${fixability.storageRepairNote}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "• Battery Swap: ${fixability.batteryRepairNote}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "• India Spare Parts: ${fixability.sparePartsIndiaNote}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Honest Buyer Check Card
                if (honestNotes.isNotEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.testTag("honest_buyer_check_card"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Honest buyer check",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = "Honest Buyer Check",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                honestNotes.forEach { note ->
                                    Text(
                                        text = "• $note",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Date Selector for Checking Prices on Any Day
                item {
                    PriceDateSelectorCard(
                        formattedDate = formattedSelectedDate,
                        isViewingToday = isViewingToday,
                        saleTag = activeSaleWindowTag,
                        onOpenDatePicker = { showDatePicker = true },
                        onResetToToday = onResetToToday,
                        onSaveDate = onSaveDateClick
                    )
                }

                // Multiple Places to Buy Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (sortedOffers.size == 1) {
                                    "Where to Buy (1 Website Listing)"
                                } else {
                                    "Where to Buy (${sortedOffers.size} Places)"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Text(
                            text = "Trusted 4.5★+ stores first",
                            style = MaterialTheme.typography.labelMedium,
                            color = semantic.trustedGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Friendly Buyer Safety Encouragement Banner
                item {
                    TrustedBuyerSafetyBanner()
                }

                // Store Offers List
                itemsIndexed(sortedOffers, key = { index, offer -> "${offer.storeName}_$index" }) { index, offer ->
                    val isTopBestDeal = index == 0 && offer.inStock
                    StoreOfferCard(
                        offer = offer,
                        isBestDeal = isTopBestDeal,
                        lowestInStockPrice = lowestInStockPrice,
                        onBuyInApp = { onBuyDirectlyAtStore(offer.storeName) },
                        onOpenStore = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(offer.url))
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Could not open ${offer.storeName} link")
                                }
                            }
                        }
                    )
                }

                // Plain-English Full Specs
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Full Specs in Plain English",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            SpecDetailRow(
                                icon = Icons.Filled.Business,
                                label = "Company (From Product Listing)",
                                value = "${laptop.companyName} (Brand: ${laptop.brand})"
                            )
                            SpecDetailRow(
                                icon = Icons.Filled.Memory,
                                label = "Processor (Chip)",
                                value = "${laptop.chipModel} (${laptop.chipBrand.label})"
                            )
                            SpecDetailRow(
                                icon = Icons.Filled.Memory,
                                label = "RAM Size & Type",
                                value = "${laptop.ramGb} GB ${laptop.ramType.label} — ${laptop.ramType.plainHint}"
                            )
                            SpecDetailRow(
                                icon = Icons.Filled.Storage,
                                label = "Storage Size & Type",
                                value = "${laptop.formattedStorage} ${laptop.storageType.label} — ${laptop.storageType.plainHint}"
                            )
                            SpecDetailRow(
                                icon = Icons.Filled.Monitor,
                                label = "Display & Features",
                                value = buildString {
                                    append(laptop.screenSummary)
                                    append(" · ${laptop.displayPanel.label}")
                                    if (laptop.touchscreen) append(" · Touchscreen")
                                }
                            )
                            SpecDetailRow(
                                icon = Icons.Filled.Monitor,
                                label = "Graphics",
                                value = "${laptop.graphicsModel} (${laptop.graphicsType.label})"
                            )
                            SpecDetailRow(
                                icon = Icons.Filled.BatteryChargingFull,
                                label = "Battery, Weight & Release",
                                value = "Up to ${laptop.batteryHours} hrs · ${laptop.weightKg} kg · ${laptop.releaseYear} Model (${laptop.formFactor.label})"
                            )
                            SpecDetailRow(
                                icon = Icons.Filled.CheckCircle,
                                label = "Operating System & AI",
                                value = if (laptop.hasAiNpu) "${laptop.os.label} · AI NPU / Copilot+ Ready" else laptop.os.label
                            )
                            SpecDetailRow(
                                icon = Icons.Filled.CheckCircle,
                                label = "Ports & Keyboard",
                                value = "${laptop.portsSummary}${if (laptop.backlitKeyboard) " · Backlit Keyboard" else ""}"
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    if (showDatePicker) {
        LaptopPriceDatePickerDialog(
            selectedDateMillis = selectedDateMillis,
            todayDateMillis = todayDateMillis,
            onDateSelected = onSelectPriceDate,
            onDismiss = { showDatePicker = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StoreOfferCard(
    offer: StoreOffer,
    isBestDeal: Boolean,
    lowestInStockPrice: Int?,
    onBuyInApp: () -> Unit,
    onOpenStore: () -> Unit
) {
    val semantic = LocalLaptopScoutColors.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("store_offer_${offer.storeName.lowercase().replace(" ", "_")}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (!offer.inStock) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isBestDeal) 2.dp else 1.dp,
            color = when {
                offer.isScamRisk -> MaterialTheme.colorScheme.error.copy(alpha = 0.75f)
                isBestDeal -> MaterialTheme.colorScheme.secondary
                !offer.inStock -> MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = offer.storeName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusPill(
                            text = "${offer.storeRating}★",
                            icon = Icons.Filled.Star,
                            containerColor = when {
                                offer.isScamRisk -> MaterialTheme.colorScheme.errorContainer
                                offer.isRecommendedTrusted -> semantic.trustedContainer
                                else -> semantic.cautionContainer
                            },
                            contentColor = when {
                                offer.isScamRisk -> MaterialTheme.colorScheme.onErrorContainer
                                offer.isRecommendedTrusted -> semantic.onTrustedContainer
                                else -> semantic.onCautionContainer
                            }
                        )
                        if (offer.isRecommendedTrusted) {
                            StatusPill(
                                text = "Recommended Trusted Store",
                                icon = Icons.Filled.Verified,
                                containerColor = semantic.trustedContainer,
                                contentColor = semantic.onTrustedContainer
                            )
                        } else if (offer.isScamRisk) {
                            StatusPill(
                                text = offer.trustBadgeLabel,
                                icon = Icons.Filled.ErrorOutline,
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        } else {
                            StatusPill(
                                text = offer.trustBadgeLabel,
                                icon = Icons.Filled.WarningAmber,
                                containerColor = semantic.cautionContainer,
                                contentColor = semantic.onCautionContainer
                            )
                        }
                        if (isBestDeal) {
                            StatusPill(
                                text = "BEST TRUSTED DEAL",
                                icon = Icons.Filled.LocalOffer,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Listing company: ${offer.sellerCompany}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${offer.shippingNote} · ${offer.warrantyNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = offer.buyerSafetyNote,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (offer.isScamRisk) FontWeight.Bold else FontWeight.Normal,
                        color = when {
                            offer.isScamRisk -> MaterialTheme.colorScheme.error
                            offer.isRecommendedTrusted -> semantic.trustedGreen
                            else -> semantic.cautionAmber
                        }
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatInr(offer.price),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (offer.inStock) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    if (offer.inStock && isBestDeal) {
                        Text(
                            text = if (offer.originalPrice > offer.price) {
                                "Cheapest store · MRP ${formatInr(offer.originalPrice)}"
                            } else {
                                "Cheapest store"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } else if (offer.inStock && lowestInStockPrice != null && offer.price > lowestInStockPrice) {
                        Text(
                            text = "+${formatInr(offer.price - lowestInStockPrice)} vs lowest",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (offer.originalPrice > offer.price) {
                        Text(
                            text = "MRP ${formatInr(offer.originalPrice)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (offer.inStock) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onBuyInApp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("store_buy_inapp_${offer.storeName.lowercase().replace(" ", "_")}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = if (isBestDeal) {
                            ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                        } else {
                            ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ShoppingBag,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buy Directly at ${offer.storeName} In App")
                    }
                    OutlinedButton(
                        onClick = onOpenStore,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Open ${offer.storeName} Listing")
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = "Out of stock",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = OUT_OF_STOCK_MESSAGE,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecDetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
