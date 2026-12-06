package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.onGoogleSignInClicked
import com.example.data.BenchmarkEngine
import com.example.data.BuyVerdictRating
import com.example.model.Laptop
import com.example.model.StoreOffer
import com.example.ui.theme.LocalLaptopScoutColors
import com.example.viewmodel.AppUpgradePlanResult
import com.example.viewmodel.AppUpgradePlannerUiState

@Composable
fun GoogleSignInButton(
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Continue with Google / Gmail"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }

    Button(
        onClick = {
            isLoading = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isLoading = false
                    onAuthError(msg)
                },
                scope = scope,
                onAuthCancelled = { isLoading = false }
            )
        },
        enabled = !isLoading,
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("google_sign_in_button"),
        shape = RoundedCornerShape(14.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = Icons.Filled.AccountCircle,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(label)
        }
    }
}

@Composable
fun RequireAccountDialog(
    actionTitle: String,
    actionDescription: String,
    onAuthSuccess: () -> Unit,
    onOpenAccountTab: () -> Unit,
    onDismiss: () -> Unit
) {
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.AccountCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(actionTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = actionDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Sign in or create an account with your Gmail or Google account so your saved dates and laptop pre-orders stay backed up.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GoogleSignInButton(
                    onAuthSuccess = {
                        errorMessage = null
                        onAuthSuccess()
                    },
                    onAuthError = { msg -> errorMessage = msg }
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenAccountTab) {
                Text("Open Account Page")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun SavePriceDateDialog(
    dateLabel: String,
    laptop: Laptop?,
    isSaving: Boolean,
    onConfirm: (note: String) -> Unit,
    onDismiss: () -> Unit
) {
    var note by remember {
        mutableStateOf(
            if (laptop != null) "Check ${laptop.fullDisplayName} deals" else ""
        )
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Filled.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Save Price-Check Date") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (laptop != null) {
                            Text(
                                text = "${laptop.fullDisplayName} · ${formatInr(laptop.lowestPriceOverall)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 200) note = it },
                    label = { Text("Reminder note (optional)") },
                    placeholder = { Text("e.g. Watch for festive bank discount") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_date_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(note) },
                enabled = !isSaving,
                modifier = Modifier.testTag("confirm_save_date_button")
            ) {
                Text(if (isSaving) "Saving..." else "Save Date")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreOrderLaptopDialog(
    laptop: Laptop,
    selectedDateMillis: Long,
    formattedSelectedDate: String,
    isSubmitting: Boolean,
    onChangeDateClick: () -> Unit,
    onConfirmPreOrder: (offer: StoreOffer, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    val semanticColors = LocalLaptopScoutColors.current
    val offers = remember(laptop) { laptop.sortedOffers }
    var chosenOfferIndex by remember(laptop.id) { mutableStateOf(0) }
    val preOrderModes = remember {
        listOf(
            "Launch / Priority Pre-Order",
            "Restock Notification",
            "Sale Price-Lock"
        )
    }
    val initialMode = remember(laptop.id, laptop.hasAnyInStock) {
        if (laptop.hasAnyInStock) preOrderModes[2] else preOrderModes[1]
    }
    var selectedMode by remember(laptop.id) { mutableStateOf(initialMode) }
    var notes by remember { mutableStateOf("") }
    val selectedOffer = offers.getOrNull(chosenOfferIndex) ?: offers.firstOrNull()
    val buyVerdict = remember(laptop.id, selectedOffer?.storeName, selectedOffer?.price) {
        BenchmarkEngine.evaluateGoodOrBadBuy(laptop, selectedOffer)
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Filled.ShoppingBag,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Pre-Order & Reserve Laptop") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${laptop.fullDisplayName} (${laptop.companyName})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Good / Fair / Bad Buy banner
                val (vBg, vFg, vIcon) = when (buyVerdict.rating) {
                    BuyVerdictRating.GOOD_BUY -> Triple(
                        semanticColors.trustedContainer,
                        semanticColors.onTrustedContainer,
                        Icons.Filled.Verified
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
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = vBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vIcon,
                            contentDescription = buyVerdict.badgeText,
                            tint = vFg,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = buyVerdict.badgeText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = vFg
                            )
                            Text(
                                text = buyVerdict.shortReason,
                                style = MaterialTheme.typography.bodySmall,
                                color = vFg.copy(alpha = 0.9f)
                            )
                        }
                    }
                }

                // Target Date selector
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Target Date",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = formattedSelectedDate,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        OutlinedButton(onClick = onChangeDateClick) {
                            Text("Change")
                        }
                    }
                }

                // Pre-Order Mode Selector
                Text(
                    text = "Pre-Order Mode",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    preOrderModes.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                // Store Picker with Trust Badges
                Text(
                    text = "Choose Store (${offers.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                offers.forEachIndexed { idx, offer ->
                    val isSelected = idx == chosenOfferIndex
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            offer.isScamRisk && isSelected -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                            isSelected -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        border = if (offer.isScamRisk) {
                            BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
                        } else null,
                        onClick = { chosenOfferIndex = idx },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { chosenOfferIndex = idx }
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = offer.storeName,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = when {
                                            offer.isScamRisk -> MaterialTheme.colorScheme.errorContainer
                                            offer.isRecommendedTrusted -> semanticColors.trustedContainer
                                            else -> semanticColors.cautionContainer
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = null,
                                                tint = if (offer.isScamRisk) {
                                                    MaterialTheme.colorScheme.error
                                                } else if (offer.isRecommendedTrusted) {
                                                    semanticColors.trustedGreen
                                                } else {
                                                    semanticColors.cautionAmber
                                                },
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Text(
                                                text = "${offer.storeRating}★ · " + when {
                                                    offer.isScamRisk -> "SCAM RISK"
                                                    offer.isRecommendedTrusted -> "Recommended Trusted"
                                                    else -> "Check seller"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = when {
                                                    offer.isScamRisk -> MaterialTheme.colorScheme.onErrorContainer
                                                    offer.isRecommendedTrusted -> semanticColors.onTrustedContainer
                                                    else -> semanticColors.onCautionContainer
                                                }
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (offer.inStock) {
                                        "${formatInr(offer.price)} · In Stock"
                                    } else {
                                        "${formatInr(offer.price)} · Notify when back in stock"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (offer.isScamRisk) {
                                        "Warning: Unverified/scam-risk site — no official warranty guarantee."
                                    } else {
                                        "Official GST invoice & brand warranty eligible"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (offer.isScamRisk) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        semanticColors.trustedGreen
                                    }
                                )
                            }
                        }
                    }
                }

                // Beginner-friendly Pre-Order Protection note
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = semanticColors.trustedContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, semanticColors.trustedGreen.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "Pre-Order Protection",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = semanticColors.onTrustedContainer
                        )
                        Text(
                            text = "• ₹0 upfront booking fee — only reserves your price & alert\n• Cancel anytime from your Account tab\n• Choose 4.5★+ Recommended stores for GST invoice & warranty",
                            style = MaterialTheme.typography.bodySmall,
                            color = semanticColors.onTrustedContainer
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { if (it.length <= 250) notes = it },
                    label = { Text("Pre-order note (optional)") },
                    placeholder = { Text("e.g. Hold price or preferred delivery window") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preorder_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedOffer != null) {
                        val trimmed = notes.trim()
                        val combinedNotes = if (trimmed.isEmpty()) {
                            "[$selectedMode]"
                        } else {
                            "[$selectedMode] $trimmed"
                        }.take(300)
                        onConfirmPreOrder(selectedOffer, combinedNotes)
                    }
                },
                enabled = !isSubmitting && selectedOffer != null && selectedDateMillis > 0L,
                modifier = Modifier.testTag("confirm_preorder_button")
            ) {
                Text(if (isSubmitting) "Reserving..." else "Confirm Pre-Order")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpgradeAppIdeaDialog(
    plannerState: AppUpgradePlannerUiState,
    isSignedIn: Boolean,
    isSaving: Boolean,
    onSubmitIdea: (String) -> Unit,
    onSaveForNextDay: (AppUpgradePlanResult) -> Unit,
    onDismiss: () -> Unit
) {
    var ideaInput by remember { mutableStateOf("") }
    val quickExamples = remember {
        listOf(
            "Add Dell OptiPlex 7020 Micro & Dell 316LT 1989 specs",
            "Track Lenovo IdeaPad Slim 5 Gen 10 OLED deals",
            "Compare Apple MacBook Air M4 15-inch India stores"
        )
    }
    val isGenerating = plannerState is AppUpgradePlannerUiState.Generating

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("+ Upgrade the App (Real Computer)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Type what you want to upgrade in LaptopScout. Gemini checks that it is a real, existing computer and prepares a Next-Day Upgrade Plan you can tell us tomorrow.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickExamples.forEach { sample ->
                        SuggestionChip(
                            onClick = { ideaInput = sample },
                            label = {
                                Text(
                                    text = sample.take(34) + if (sample.length > 34) "…" else "",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = ideaInput,
                    onValueChange = { if (it.length <= 500) ideaInput = it },
                    label = { Text("What do you want to upgrade?") },
                    placeholder = { Text("e.g. Add Dell OptiPlex 7020 SFF or HP EliteBook 840 G11...") },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isGenerating && !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upgrade_app_idea_input")
                )

                Button(
                    onClick = { onSubmitIdea(ideaInput) },
                    enabled = !isGenerating && !isSaving && ideaInput.trim().length >= 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("upgrade_app_submit_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ask Gemini & Verify Real Computer")
                }

                when (plannerState) {
                    is AppUpgradePlannerUiState.Idle -> Unit
                    is AppUpgradePlannerUiState.Generating -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text(
                                    text = plannerState.statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    is AppUpgradePlannerUiState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = plannerState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    is AppUpgradePlannerUiState.Ready -> {
                        val semanticColors = LocalLaptopScoutColors.current
                        val res = plannerState.result
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (res.realComputerConfirmed) {
                                    semanticColors.trustedContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                                }
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (res.realComputerConfirmed) {
                                    semanticColors.onTrustedContainer.copy(alpha = 0.35f)
                                } else {
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (res.realComputerConfirmed) {
                                            Icons.Filled.CheckCircle
                                        } else {
                                            Icons.Filled.WarningAmber
                                        },
                                        contentDescription = null,
                                        tint = if (res.realComputerConfirmed) {
                                            semanticColors.onTrustedContainer
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (res.realComputerConfirmed) {
                                            "Real Computer Verified: ${res.realComputerName}"
                                        } else {
                                            "Needs a Real Computer Name"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (res.realComputerConfirmed) {
                                            semanticColors.onTrustedContainer
                                        } else {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        }
                                    )
                                }
                                Text(
                                    text = "${res.manufacturer} · ${res.verificationNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (res.realComputerConfirmed) {
                                        semanticColors.onTrustedContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    }
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Tell LaptopScout this tomorrow:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = res.nextDayPlan,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }

                        if (!isSignedIn) {
                            Text(
                                text = "Sign in with Google / Gmail on the Account tab to save this Next-Day Plan.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Button(
                                onClick = { onSaveForNextDay(res) },
                                enabled = res.savedUpgradeId == null && !isSaving,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("upgrade_app_save_plan_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    when {
                                        isSaving -> "Saving Plan..."
                                        res.savedUpgradeId != null -> "Saved for Tomorrow"
                                        else -> "Save Next-Day Plan to Account"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Done")
            }
        }
    )
}
