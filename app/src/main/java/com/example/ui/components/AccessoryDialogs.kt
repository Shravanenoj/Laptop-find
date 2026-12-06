package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.example.data.CachedStoreThumbnail
import com.example.model.Accessory
import com.example.model.AccessoryCartItem
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLaptopScoutColors
import com.google.firebase.auth.FirebaseUser

data class PlacedAccessoryReceipt(
    val orderCode: String,
    val itemsSummary: String,
    val storeSummary: String,
    val totalPriceInr: Int,
    val paymentMethod: String,
    val shippingCity: String,
    val gstInvoiceRequested: Boolean
)

@Composable
fun AccessoryQuickDetailDialog(
    accessory: Accessory,
    inCartQty: Int,
    cachedThumbnail: CachedStoreThumbnail? = null,
    isFetchingThumbnail: Boolean = false,
    thumbnailVerificationError: String? = null,
    thumbnailStatusNote: String? = null,
    onRequestThumbnail: () -> Unit = {},
    onRetryThumbnail: () -> Unit = {},
    onAddToCart: () -> Unit,
    onBuyNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val semanticColors = LocalLaptopScoutColors.current
    val autoPick = accessory.autoSelectedOffer
    val allOffers = remember(accessory.id) { accessory.sortedOffers }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = null,
                tint = semanticColors.trustedGreen
            )
        },
        title = {
            Text(
                text = accessory.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AccessoryProductImage(
                    accessory = accessory,
                    fallbackIcon = Icons.Filled.ShoppingBag,
                    cachedThumbnail = cachedThumbnail,
                    isFetchingThumbnail = isFetchingThumbnail,
                    onRequestThumbnail = onRequestThumbnail,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                )

                OutlinedButton(
                    onClick = onRetryThumbnail,
                    enabled = !isFetchingThumbnail,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("accessory_retry_thumbnail_${accessory.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Double-check or replace accessory photo",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isFetchingThumbnail) "Checking Store & Gemini..." else "Wrong Photo? Find & Verify Another",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                if (!thumbnailStatusNote.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = semanticColors.trustedContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = thumbnailStatusNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = semanticColors.onTrustedContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                if (!thumbnailVerificationError.isNullOrBlank()) {
                    Text(
                        text = "Security check note: $thumbnailVerificationError",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        text = accessory.category.label,
                        icon = null,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${accessory.userRating} (${formatReviewCount(accessory.reviewCount)})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Text(
                    text = accessory.tagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Specs: ${accessory.connectionOrSpec}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = "Fits: ${accessory.compatibility}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Warranty: ${accessory.warrantyLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (autoPick != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semanticColors.trustedContainer,
                        border = BorderStroke(1.dp, semanticColors.trustedGreen.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "AUTO-PICKED BEST TRUSTED PRICE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.trustedGreen
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${autoPick.storeName} (${autoPick.storeRating}★)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.onTrustedContainer
                                    )
                                    Text(
                                        text = accessory.autoSelectionReason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semanticColors.onTrustedContainer.copy(alpha = 0.9f)
                                    )
                                }
                                Text(
                                    text = formatInr(autoPick.price),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = semanticColors.onTrustedContainer
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "All Checked Stores (${allOffers.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                allOffers.forEach { offer ->
                    val isAutoPicked = autoPick?.storeName == offer.storeName && autoPick.price == offer.price
                    val bgColor = when {
                        offer.isScamRisk -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                        isAutoPicked -> semanticColors.trustedContainer.copy(alpha = 0.7f)
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = bgColor,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (offer.isScamRisk) {
                                        Icon(
                                            imageVector = Icons.Filled.Warning,
                                            contentDescription = "Risky seller skipped",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    } else if (offer.isRecommendedTrusted) {
                                        Icon(
                                            imageVector = Icons.Filled.Verified,
                                            contentDescription = "Trusted seller",
                                            tint = semanticColors.trustedGreen,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = "${offer.storeName} · ${offer.storeRating}★",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (offer.isScamRisk) {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                                Text(
                                    text = when {
                                        offer.isScamRisk -> "Skipped automatically · ${offer.buyerSafetyNote}"
                                        isAutoPicked -> "Auto-selected for in-app checkout · ${offer.shippingNote}"
                                        else -> offer.shippingNote
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (offer.isScamRisk) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            Text(
                                text = formatInr(offer.price),
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (offer.isScamRisk) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onBuyNow,
                enabled = autoPick != null,
                modifier = Modifier.testTag("detail_buy_now_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.ShoppingBag,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Buy Directly · ${formatInr(accessory.autoPickPrice)}")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(onClick = onAddToCart) {
                    Icon(
                        imageVector = Icons.Filled.AddShoppingCart,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (inCartQty > 0) "In Cart ($inCartQty)" else "Add to Cart")
                }
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DirectAccessoryCheckoutDialog(
    items: List<AccessoryCartItem>,
    totalPriceInr: Int,
    totalItemCount: Int,
    totalSavingsInr: Int,
    firebaseUser: FirebaseUser?,
    isSubmitting: Boolean,
    placedReceipt: PlacedAccessoryReceipt?,
    onAuthSuccess: () -> Unit,
    onPlaceOrder: (
        paymentMethod: String,
        shippingCity: String,
        gstInvoice: Boolean,
        buyerNote: String
    ) -> Unit,
    onViewOrdersInAccount: () -> Unit,
    onDismiss: () -> Unit
) {
    val semanticColors = LocalLaptopScoutColors.current
    var shippingCity by remember { mutableStateOf("Bengaluru 560001") }
    var paymentMethod by remember { mutableStateOf("UPI") }
    var gstInvoiceRequested by remember { mutableStateOf(false) }
    var buyerNote by remember { mutableStateOf("") }
    var authError by remember { mutableStateOf<String?>(null) }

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
                    "Order Confirmed!"
                } else {
                    "Direct In-App Checkout"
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
                                text = "Receipt #${placedReceipt.orderCode}",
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
                                text = "Auto-Fulfilled By: ${placedReceipt.storeSummary}",
                                style = MaterialTheme.typography.labelLarge,
                                color = semanticColors.onTrustedContainer
                            )
                            Text(
                                text = "Total Paid (${placedReceipt.paymentMethod}): ${formatInr(placedReceipt.totalPriceInr)}",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                color = semanticColors.onTrustedContainer
                            )
                            Text(
                                text = "Delivering to: ${placedReceipt.shippingCity}" +
                                    if (placedReceipt.gstInvoiceRequested) " · GST Tax Invoice Included" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = semanticColors.onTrustedContainer.copy(alpha = 0.9f)
                            )
                        }
                    }
                    Text(
                        text = "Your direct order receipt is saved securely under your Gmail account in the Account tab.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = semanticColors.trustedContainer,
                        border = BorderStroke(1.dp, semanticColors.trustedGreen.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = null,
                                tint = semanticColors.trustedGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Hassle-Free Auto-Pick: Locked to the lowest 4.5★+ trusted Indian store per item" +
                                    if (totalSavingsInr > 0) " (saving ${formatInr(totalSavingsInr)}!)." else ".",
                                style = MaterialTheme.typography.bodySmall,
                                color = semanticColors.onTrustedContainer
                            )
                        }
                    }

                    items.forEach { cartItem ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${cartItem.accessory.name} ×${cartItem.quantity}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${cartItem.chosenStoreName} (${cartItem.chosenStoreRating}★ Trusted)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semanticColors.trustedGreen
                                    )
                                }
                                Text(
                                    text = formatInr(cartItem.lineTotalInr),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                        }
                    }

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
                                    text = "One-tap sign in to complete your direct purchase",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Your order receipt & warranty status will sync straight to your Gmail account.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                GoogleSignInButton(
                                    label = "Sign in with Google / Gmail",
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
                            leadingIcon = {
                                Icon(imageVector = Icons.Filled.LocalShipping, contentDescription = null)
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("checkout_city_input")
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Payments,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Payment Method",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "UPI" to "UPI Instant",
                                    "CARD" to "Card",
                                    "NETBANKING" to "NetBanking",
                                    "COD" to "Pay on Delivery"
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
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "Request GST Tax Invoice",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = "Official 4.5★+ retailer tax bill",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = gstInvoiceRequested,
                                onCheckedChange = { gstInvoiceRequested = it }
                            )
                        }

                        OutlinedTextField(
                            value = buyerNote,
                            onValueChange = { if (it.length <= 300) buyerNote = it },
                            label = { Text("Delivery instructions (optional)") },
                            placeholder = { Text("e.g. Open-box check on delivery") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (placedReceipt != null) {
                Button(
                    onClick = onViewOrdersInAccount,
                    modifier = Modifier.testTag("checkout_view_account_orders_button")
                ) {
                    Text("View in Account")
                }
            } else if (firebaseUser != null) {
                Button(
                    onClick = {
                        onPlaceOrder(paymentMethod, shippingCity, gstInvoiceRequested, buyerNote)
                    },
                    enabled = !isSubmitting && items.isNotEmpty() && shippingCity.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("confirm_place_accessory_order")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text("Pay & Order ($totalItemCount) · ${formatInr(totalPriceInr)}")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting
            ) {
                Text(if (placedReceipt != null) "Continue Shopping" else "Cancel")
            }
        }
    )
}
