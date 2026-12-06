package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AccessoryCatalogRepository
import com.example.data.BenchmarkEngine
import com.example.data.BuyVerdictRating
import com.example.model.Accessory
import com.example.model.AccessoryCartItem
import com.example.model.AccessoryCategory
import com.example.model.Laptop
import com.example.model.StoreOffer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLaptopScoutColors
import com.google.firebase.auth.FirebaseUser

data class PlacedLaptopBundleReceipt(
    val orderCode: String,
    val laptopName: String,
    val chosenStoreName: String,
    val itemsSummary: String,
    val totalPriceInr: Int,
    val paymentMethod: String,
    val shippingCity: String,
    val gstInvoiceRequested: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DirectLaptopBundleCheckoutDialog(
    laptop: Laptop,
    initialStoreName: String?,
    accessoryCartItems: List<AccessoryCartItem>,
    firebaseUser: FirebaseUser?,
    isSubmitting: Boolean,
    placedReceipt: PlacedLaptopBundleReceipt?,
    onAuthSuccess: () -> Unit,
    onPlaceBundleOrder: (
        chosenOffer: StoreOffer,
        bundledAccessories: List<AccessoryCartItem>,
        totalPriceInr: Int,
        paymentMethod: String,
        shippingCity: String,
        gstInvoiceRequested: Boolean,
        buyerNote: String
    ) -> Unit,
    onViewOrdersInAccount: () -> Unit,
    onDismiss: () -> Unit
) {
    val semanticColors = LocalLaptopScoutColors.current
    val context = LocalContext.current
    val allOffers = remember(laptop.id) { laptop.sortedOffers }
    val lowestInStockPrice = laptop.bestInStockOffer?.price
    val defaultStore = remember(laptop.id, initialStoreName) {
        allOffers.firstOrNull { it.storeName.equals(initialStoreName, ignoreCase = true) }
            ?: laptop.bestInStockOffer
            ?: allOffers.firstOrNull()
    }
    var selectedStoreName by remember(laptop.id, initialStoreName) {
        mutableStateOf(defaultStore?.storeName ?: "")
    }
    val chosenOffer = allOffers.firstOrNull { it.storeName == selectedStoreName } ?: defaultStore
    val buyVerdict = remember(laptop.id, chosenOffer?.storeName, chosenOffer?.price) {
        BenchmarkEngine.evaluateGoodOrBadBuy(laptop, chosenOffer)
    }

    // Bundle state: maps accessory ID -> qty
    val bundleQty = remember(laptop.id) { mutableStateMapOf<String, Int>() }
    var bundleSearchQuery by remember { mutableStateOf("") }
    var shippingCity by remember { mutableStateOf("Bengaluru 560001") }
    var paymentMethod by remember { mutableStateOf("UPI") }
    var gstInvoiceRequested by remember { mutableStateOf(true) }
    var buyerNote by remember { mutableStateOf("") }
    var authError by remember { mutableStateOf<String?>(null) }

    // Pre-picked beginner essentials from real catalog
    val allAccessories = remember { AccessoryCatalogRepository.allAccessories }
    val byId = remember(allAccessories) { allAccessories.associateBy { it.id } }

    val essentialMouse = remember(allAccessories) {
        allAccessories.firstOrNull { it.category == AccessoryCategory.MICE && it.autoSelectedOffer != null }
    }
    val essentialKeyboard = remember(allAccessories) {
        allAccessories.firstOrNull { it.category == AccessoryCategory.KEYBOARDS && it.autoSelectedOffer != null }
    }
    val essentialMicroSticker = remember(allAccessories) {
        allAccessories.firstOrNull { it.id.startsWith("micro-sticker-") && it.autoSelectedOffer != null }
            ?: allAccessories.firstOrNull { it.category == AccessoryCategory.STICKERS && it.autoSelectedOffer != null }
    }
    val essentialStickerPack = remember(allAccessories) {
        allAccessories.firstOrNull { it.id.startsWith("sticker-pack-") && it.autoSelectedOffer != null }
    }
    val essentialWarranty = remember(allAccessories) {
        allAccessories.firstOrNull { it.category == AccessoryCategory.EXTENDED_WARRANTY && it.autoSelectedOffer != null }
    }
    val essentialStand = remember(allAccessories) {
        allAccessories.firstOrNull { it.category == AccessoryCategory.STANDS_COOLING && it.autoSelectedOffer != null }
    }

    val searchMatches = remember(bundleSearchQuery, allAccessories) {
        val q = bundleSearchQuery.trim().lowercase()
        if (q.isEmpty()) {
            allAccessories.take(4)
        } else {
            allAccessories.filter {
                it.name.lowercase().contains(q) ||
                    it.brand.lowercase().contains(q) ||
                    it.category.label.lowercase().contains(q)
            }.take(6)
        }
    }

    val bundledList: List<AccessoryCartItem> = bundleQty.entries.mapNotNull { (id, qty) ->
        val acc = byId[id] ?: return@mapNotNull null
        if (qty <= 0) null else AccessoryCartItem(acc, qty)
    }

    val laptopPrice = chosenOffer?.price ?: laptop.lowestPriceOverall
    val accessoriesTotal = bundledList.sumOf { it.lineTotalInr }
    val grandTotal = (laptopPrice.toLong() + accessoriesTotal.toLong()).coerceAtMost(350_000_000L).toInt()

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        icon = {
            Icon(
                imageVector = if (placedReceipt != null) Icons.Filled.CheckCircle else Icons.Filled.ShoppingBag,
                contentDescription = null,
                tint = semanticColors.trustedGreen
            )
        },
        title = {
            Text(
                text = if (placedReceipt != null) {
                    "Direct In-App Order Placed!"
                } else {
                    "Buy Directly In App"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (placedReceipt != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = semanticColors.trustedContainer,
                        border = BorderStroke(1.dp, semanticColors.trustedGreen.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Order #${placedReceipt.orderCode}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.onTrustedContainer
                            )
                            Text(
                                text = placedReceipt.itemsSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = semanticColors.onTrustedContainer
                            )
                            HorizontalDivider(color = semanticColors.trustedGreen.copy(alpha = 0.25f))
                            Text(
                                text = "Fulfilled by Store: ${placedReceipt.chosenStoreName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = semanticColors.onTrustedContainer
                            )
                            Text(
                                text = "Total (${placedReceipt.paymentMethod}): ${formatInr(placedReceipt.totalPriceInr)}",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                color = semanticColors.onTrustedContainer
                            )
                            Text(
                                text = "Delivering to ${placedReceipt.shippingCity}" +
                                    if (placedReceipt.gstInvoiceRequested) " · GST Invoice Requested" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = semanticColors.onTrustedContainer.copy(alpha = 0.9f)
                            )
                        }
                    }
                    Text(
                        text = "Track or cancel anytime inside your Account tab.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    // Verdict banner showing whether the chosen laptop & price are Good or Bad
                    val (vBg, vFg, vIcon) = when (buyVerdict.rating) {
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
                            Icons.Filled.WarningAmber
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = vBg,
                        border = BorderStroke(1.dp, vFg.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checkout_good_or_bad_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(vIcon, contentDescription = null, tint = vFg, modifier = Modifier.size(18.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = buyVerdict.badgeText,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = vFg
                                )
                                Text(
                                    text = buyVerdict.detailExplanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = vFg.copy(alpha = 0.92f)
                                )
                            }
                        }
                    }

                    // 1. Choose ANY Price & Store Directly Inside the App
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "1. Choose Your Price & Store (${allOffers.size} Live Options)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        allOffers.forEach { offer ->
                            val selected = chosenOffer?.storeName == offer.storeName
                            val priceDiff = if (offer.inStock && lowestInStockPrice != null && offer.price > lowestInStockPrice) {
                                offer.price - lowestInStockPrice
                            } else 0
                            val optionBorder = when {
                                selected -> MaterialTheme.colorScheme.primary
                                offer.isScamRisk -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            }
                            Surface(
                                onClick = { selectedStoreName = offer.storeName },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                },
                                border = BorderStroke(if (selected) 1.75.dp else 1.dp, optionBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("inapp_store_chip_${offer.storeName.lowercase().replace(" ", "_")}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = { selectedStoreName = offer.storeName }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${offer.storeName} · ${offer.storeRating}★",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = when {
                                                !offer.inStock -> "Out of stock"
                                                offer.isScamRisk -> "Warning: High scam / no-warranty risk"
                                                offer.isRecommendedTrusted && priceDiff == 0 -> "Lowest Trusted Price · Official GST"
                                                offer.isRecommendedTrusted -> "Trusted · +${formatInr(priceDiff)} vs cheapest"
                                                else -> "Unverified seller · +${formatInr(priceDiff)}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                offer.isScamRisk || !offer.inStock -> MaterialTheme.colorScheme.error
                                                offer.isRecommendedTrusted -> semanticColors.trustedGreen
                                                else -> semanticColors.cautionAmber
                                            }
                                        )
                                    }
                                    Text(
                                        text = formatInr(offer.price),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // 2. Live In-App Listing Card for the chosen store
                    if (chosenOffer != null) {
                        val listingBg = when {
                            chosenOffer.isScamRisk -> MaterialTheme.colorScheme.errorContainer
                            chosenOffer.isRecommendedTrusted -> semanticColors.trustedContainer
                            else -> semanticColors.cautionContainer
                        }
                        val listingFg = when {
                            chosenOffer.isScamRisk -> MaterialTheme.colorScheme.onErrorContainer
                            chosenOffer.isRecommendedTrusted -> semanticColors.onTrustedContainer
                            else -> semanticColors.onCautionContainer
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = listingBg,
                            border = BorderStroke(1.dp, listingFg.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("inapp_store_listing_card")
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
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = when {
                                                chosenOffer.isScamRisk -> Icons.Filled.WarningAmber
                                                chosenOffer.isRecommendedTrusted -> Icons.Filled.Verified
                                                else -> Icons.Filled.Storefront
                                            },
                                            contentDescription = null,
                                            tint = listingFg,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "${chosenOffer.storeName} (${chosenOffer.storeRating}★)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = listingFg
                                        )
                                    }
                                    Text(
                                        text = formatInr(chosenOffer.price),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = listingFg
                                    )
                                }
                                Text(
                                    text = "${laptop.fullDisplayName} · Seller: ${chosenOffer.sellerCompany}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = listingFg
                                )
                                Text(
                                    text = "${chosenOffer.shippingNote} · ${chosenOffer.warrantyNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = listingFg.copy(alpha = 0.9f)
                                )
                                Text(
                                    text = chosenOffer.buyerSafetyNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (chosenOffer.isScamRisk) FontWeight.Bold else FontWeight.Normal,
                                    color = listingFg
                                )
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(chosenOffer.url)))
                                        }
                                    }
                                ) {
                                    Text("Inspect Original Store Page", color = listingFg)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        tint = listingFg,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 3. Bundle With Anything Section
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "2. Bundle With Anything (Keyboard, Mouse, Stickers, Warranty...)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (essentialMouse != null && essentialKeyboard != null) {
                                OutlinedButton(
                                    onClick = {
                                        bundleQty[essentialMouse.id] = (bundleQty[essentialMouse.id] ?: 0) + 1
                                        bundleQty[essentialKeyboard.id] = (bundleQty[essentialKeyboard.id] ?: 0) + 1
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("bundle_add_keyboard_mouse_button")
                                ) {
                                    Icon(Icons.Filled.Keyboard, null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("+ Keyboard & Mouse Combo")
                                }
                            }
                            if (essentialMicroSticker != null) {
                                OutlinedButton(
                                    onClick = {
                                        bundleQty[essentialMicroSticker.id] = (bundleQty[essentialMicroSticker.id] ?: 0) + 1
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("+ Micro Stickers (${formatInr(essentialMicroSticker.autoPickPrice)})")
                                }
                            }
                            if (essentialStickerPack != null) {
                                OutlinedButton(
                                    onClick = {
                                        bundleQty[essentialStickerPack.id] = (bundleQty[essentialStickerPack.id] ?: 0) + 1
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("+ Lid Stickers (${formatInr(essentialStickerPack.autoPickPrice)})")
                                }
                            }
                            if (essentialWarranty != null) {
                                OutlinedButton(
                                    onClick = {
                                        bundleQty[essentialWarranty.id] = (bundleQty[essentialWarranty.id] ?: 0) + 1
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("+ Longer Warranty (${formatInr(essentialWarranty.autoPickPrice)})")
                                }
                            }
                            if (essentialStand != null) {
                                OutlinedButton(
                                    onClick = {
                                        bundleQty[essentialStand.id] = (bundleQty[essentialStand.id] ?: 0) + 1
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("+ Stand (${formatInr(essentialStand.autoPickPrice)})")
                                }
                            }
                            if (accessoryCartItems.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        accessoryCartItems.forEach { ci ->
                                            bundleQty[ci.accessory.id] = (bundleQty[ci.accessory.id] ?: 0) + ci.quantity
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("+ Pull My Cart (${accessoryCartItems.sumOf { it.quantity }})")
                                }
                            }
                        }

                        OutlinedTextField(
                            value = bundleSearchQuery,
                            onValueChange = { bundleSearchQuery = it },
                            label = { Text("Search 550+ accessories to bundle (mouse, pad, light, SSD...)") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bundle_accessory_search_input")
                        )

                        searchMatches.forEach { acc ->
                            val qty = bundleQty[acc.id] ?: 0
                            BundleAccessoryPickerRow(
                                accessory = acc,
                                qty = qty,
                                onAdd = { bundleQty[acc.id] = qty + 1 },
                                onRemove = {
                                    if (qty <= 1) bundleQty.remove(acc.id) else bundleQty[acc.id] = qty - 1
                                }
                            )
                        }

                        if (bundledList.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "In Your Bundle (${bundledList.sumOf { it.quantity }} add-ons + laptop)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    bundledList.forEach { ci ->
                                        Text(
                                            text = "• ${ci.accessory.name} ×${ci.quantity} (${formatInr(ci.lineTotalInr)} via ${ci.chosenStoreName})",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Text(
                                        text = "Combined Total: ${formatInr(grandTotal)}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    // 4. Sign-In or Direct Payment Form
                    if (firebaseUser == null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Sign in with Google / Gmail to place your direct order",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                GoogleSignInButton(
                                    label = "Continue with Google / Gmail",
                                    onAuthSuccess = {
                                        authError = null
                                        onAuthSuccess()
                                    },
                                    onAuthError = { authError = it }
                                )
                                if (authError != null) {
                                    Text(
                                        text = authError!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = shippingCity,
                            onValueChange = { if (it.length <= 160) shippingCity = it },
                            label = { Text("Delivery City / PIN Code") },
                            leadingIcon = { Icon(Icons.Filled.LocalShipping, null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.Payments, null, modifier = Modifier.size(16.dp))
                                Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "UPI" to "UPI",
                                    "CARD" to "Card",
                                    "NETBANKING" to "NetBanking",
                                    "COD" to "COD"
                                ).forEach { (code, label) ->
                                    FilterChip(
                                        selected = paymentMethod == code,
                                        onClick = { paymentMethod = code },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, modifier = Modifier.size(18.dp))
                                Text("Include Official GST Invoice", style = MaterialTheme.typography.labelLarge)
                            }
                            Switch(
                                checked = gstInvoiceRequested,
                                onCheckedChange = { gstInvoiceRequested = it }
                            )
                        }

                        OutlinedTextField(
                            value = buyerNote,
                            onValueChange = { if (it.length <= 300) buyerNote = it },
                            label = { Text("Delivery / bundle note (optional)") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (placedReceipt != null) {
                Button(onClick = onViewOrdersInAccount) {
                    Text("View in Account")
                }
            } else if (firebaseUser != null && chosenOffer != null) {
                Button(
                    onClick = {
                        onPlaceBundleOrder(
                            chosenOffer,
                            bundledList,
                            grandTotal,
                            paymentMethod,
                            shippingCity,
                            gstInvoiceRequested,
                            buyerNote
                        )
                    },
                    enabled = !isSubmitting && chosenOffer.inStock && shippingCity.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("confirm_direct_laptop_bundle_order")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(
                            if (chosenOffer.inStock) {
                                "Buy Directly · ${formatInr(grandTotal)}"
                            } else {
                                "Chosen Store Out of Stock"
                            }
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(if (placedReceipt != null) "Close" else "Cancel")
            }
        }
    )
}

@Composable
private fun BundleAccessoryPickerRow(
    accessory: Accessory,
    qty: Int,
    onAdd: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = accessory.name,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${accessory.category.shortLabel} · ${formatInr(accessory.autoPickPrice)} (${accessory.autoSelectedOffer?.storeName ?: "Trusted"})",
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalLaptopScoutColors.current.trustedGreen
                )
            }
            if (qty == 0) {
                TextButton(onClick = onAdd) {
                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                    Text("Bundle")
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Filled.Remove, contentDescription = "Remove from bundle")
                    }
                    Text(
                        text = "$qty",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onAdd) {
                        Icon(Icons.Filled.Add, contentDescription = "Add more to bundle")
                    }
                }
            }
        }
    }
}
