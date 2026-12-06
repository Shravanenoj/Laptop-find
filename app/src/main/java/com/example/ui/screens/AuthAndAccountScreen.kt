package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.signOutFromAccount
import com.example.auth.switchGoogleAccount
import com.example.model.AccessoryOrder
import com.example.model.AccessoryOrderStatus
import com.example.model.AppUpgradeRequest
import com.example.model.AppUpgradeStatus
import com.example.model.LaptopPreOrder
import com.example.model.PreOrderStatus
import com.example.model.SavedPriceDate
import com.example.model.SubmittedLaptop
import com.example.model.UserAccountProfile
import com.example.ui.components.GoogleSignInButton
import com.example.ui.components.StatusPill
import com.example.ui.components.formatInr
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLaptopScoutColors
import com.example.viewmodel.FirestoreUiState
import com.google.firebase.auth.FirebaseUser

@Composable
fun AuthScreen(
    formattedSelectedDate: String,
    onAuthSuccess: () -> Unit,
    onOpenUpgradeAppDialog: () -> Unit = {},
    isDarkMode: Boolean = false,
    onToggleDarkMode: (Boolean) -> Unit = {},
    showSimpleTips: Boolean = true,
    onToggleSimpleTips: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var authError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Your Account",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Sign in or create an account using Google / Gmail",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                        MaterialTheme.colorScheme.surface
                                    )
                                )
                            )
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MailOutline,
                                    contentDescription = "Google and Gmail account",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Gmail & Google Account",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "One tap to sign in or set up a new Google account on your device.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        GoogleSignInButton(
                            label = "Continue with Google / Gmail",
                            onAuthSuccess = {
                                authError = null
                                onAuthSuccess()
                            },
                            onAuthError = { msg -> authError = msg }
                        )

                        if (authError != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = authError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                AppearanceAndTipsCard(
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = onToggleDarkMode,
                    showSimpleTips = showSimpleTips,
                    onToggleSimpleTips = onToggleSimpleTips
                )
            }

            item {
                AccountUpgradeAppHighlightCard(onOpenUpgradeAppDialog = onOpenUpgradeAppDialog)
            }

            item {
                AccountFeatureCard(
                    icon = Icons.Filled.CalendarMonth,
                    title = "Save Price-Check Dates",
                    description = "Bookmark target dates like $formattedSelectedDate or festive sale days so you can re-check honest prices with one tap."
                )
            }

            item {
                AccountFeatureCard(
                    icon = Icons.Filled.ShoppingBag,
                    title = "Pre-Order Any Laptop",
                    description = "Reserve your preferred laptop configuration, store, and target purchase date under your Gmail account."
                )
            }
        }
    }
}

@Composable
private fun AccountUpgradeAppHighlightCard(
    onOpenUpgradeAppDialog: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Upgrade the App",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "+ Upgrade the App",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Type what you want upgraded — Gemini checks it's a real computer & builds your Next-Day Plan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Button(
                onClick = onOpenUpgradeAppDialog,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("account_upgrade_app_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Upgrade the App")
            }
        }
    }
}

@Composable
private fun AccountFeatureCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AccountSignedInScreen(
    firebaseUser: FirebaseUser,
    profileState: FirestoreUiState<UserAccountProfile?>,
    savedDatesState: FirestoreUiState<List<SavedPriceDate>>,
    preOrdersState: FirestoreUiState<List<LaptopPreOrder>>,
    accessoryOrdersState: FirestoreUiState<List<AccessoryOrder>>,
    submittedLaptopsState: FirestoreUiState<List<SubmittedLaptop>>,
    appUpgradesState: FirestoreUiState<List<AppUpgradeRequest>>,
    formattedSelectedDate: String,
    isMutating: Boolean,
    isDarkMode: Boolean = false,
    onToggleDarkMode: (Boolean) -> Unit = {},
    showSimpleTips: Boolean = true,
    onToggleSimpleTips: (Boolean) -> Unit = {},
    onSaveCurrentDateClick: () -> Unit,
    onApplySavedDate: (Long) -> Unit,
    onDeleteSavedDate: (String) -> Unit,
    onOpenLaptopDetail: (String) -> Unit,
    onCancelPreOrder: (String) -> Unit,
    onDeletePreOrder: (String) -> Unit,
    onBrowseLaptops: () -> Unit,
    onBrowseAccessories: () -> Unit,
    onOpenUpgradeCenter: () -> Unit,
    onOpenUpgradeAppDialog: () -> Unit,
    onMarkAppUpgradeApplied: (String) -> Unit,
    onDeleteAppUpgrade: (String) -> Unit,
    onCancelAccessoryOrder: (String) -> Unit,
    onDeleteAccessoryOrder: (String) -> Unit,
    onAddSubmittedToCatalog: (SubmittedLaptop) -> Unit,
    onDeleteSubmittedLaptop: (String) -> Unit,
    onAccountSwitched: () -> Unit = {},
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isSwitchingAccount by remember { mutableStateOf(false) }
    var switchAccountError by remember { mutableStateOf<String?>(null) }

    val profile = (profileState as? FirestoreUiState.Success)?.data
    val displayName = profile?.displayName?.takeIf { it.isNotBlank() }
        ?: firebaseUser.displayName?.takeIf { it.isNotBlank() }
        ?: firebaseUser.email?.substringBefore('@')
        ?: "LaptopScout Buyer"
    val displayEmail = profile?.email?.takeIf { it.isNotBlank() }
        ?: firebaseUser.email.orEmpty()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 900.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AccountCircle,
                                    contentDescription = "Signed-in account",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (displayEmail.isNotBlank()) {
                                    Text(
                                        text = displayEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                StatusPill(
                                    text = "Google / Gmail Synced",
                                    icon = Icons.Filled.CheckCircle,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    isSwitchingAccount = true
                                    switchAccountError = null
                                    switchGoogleAccount(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            isSwitchingAccount = false
                                            onAccountSwitched()
                                        },
                                        onAuthError = { msg ->
                                            isSwitchingAccount = false
                                            switchAccountError = msg
                                        },
                                        scope = scope,
                                        onAuthCancelled = {
                                            isSwitchingAccount = false
                                        }
                                    )
                                },
                                enabled = !isSwitchingAccount && !isMutating,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("account_switch_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                if (isSwitchingAccount) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.SwapHoriz,
                                        contentDescription = "Switch Google account",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Switch Account")
                            }

                            OutlinedButton(
                                onClick = {
                                    signOutFromAccount(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onSignOutComplete = onSignedOut
                                    )
                                },
                                enabled = !isSwitchingAccount,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("account_sign_out_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Sign out",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sign Out")
                            }
                        }

                        if (!switchAccountError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = switchAccountError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                AppearanceAndTipsCard(
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = onToggleDarkMode,
                    showSimpleTips = showSimpleTips,
                    onToggleSimpleTips = onToggleSimpleTips
                )
            }

            item {
                AccountUpgradeAppHighlightCard(onOpenUpgradeAppDialog = onOpenUpgradeAppDialog)
            }

            // My App Upgrades (Next-Day Plan via Gemini) Section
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
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "App Upgrades (Next-Day Plan)",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    TextButton(onClick = onOpenUpgradeAppDialog) {
                        Text("+ Upgrade the App")
                    }
                }
            }

            when (appUpgradesState) {
                is FirestoreUiState.Loading -> {
                    item { LoadingSectionCard("Loading app upgrade plans...") }
                }
                is FirestoreUiState.Error -> {
                    item { ErrorSectionCard(appUpgradesState.message) }
                }
                is FirestoreUiState.Success -> {
                    val upgrades = appUpgradesState.data
                    if (upgrades.isEmpty()) {
                        item {
                            EmptySectionCard(
                                title = "No app upgrade ideas saved yet",
                                body = "Tap \"+ Upgrade the App\" above, type a real computer upgrade you want, and Gemini will prepare your Next-Day Plan."
                            )
                        }
                    } else {
                        items(upgrades, key = { it.id }) { upgrade ->
                            AppUpgradeRequestCard(
                                upgrade = upgrade,
                                isMutating = isMutating,
                                onMarkApplied = { onMarkAppUpgradeApplied(upgrade.id) },
                                onDelete = { onDeleteAppUpgrade(upgrade.id) }
                            )
                        }
                    }
                }
            }

            // Saved Price-Check Dates Section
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
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Saved Price-Check Dates",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Button(
                        onClick = onSaveCurrentDateClick,
                        enabled = !isMutating,
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("account_save_current_date_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Date")
                    }
                }
            }

            when (savedDatesState) {
                is FirestoreUiState.Loading -> {
                    item { LoadingSectionCard("Loading saved dates...") }
                }
                is FirestoreUiState.Error -> {
                    item { ErrorSectionCard(savedDatesState.message) }
                }
                is FirestoreUiState.Success -> {
                    val dates = savedDatesState.data
                    if (dates.isEmpty()) {
                        item {
                            EmptySectionCard(
                                title = "No saved dates yet",
                                body = "Save $formattedSelectedDate or any upcoming sale day to jump straight back to that day's prices."
                            )
                        }
                    } else {
                        items(dates, key = { it.id }) { savedDate ->
                            SavedDateCard(
                                savedDate = savedDate,
                                isMutating = isMutating,
                                onApplyDate = { onApplySavedDate(savedDate.dateMillis) },
                                onDelete = { onDeleteSavedDate(savedDate.id) }
                            )
                        }
                    }
                }
            }

            // Pre-Orders Section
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
                            imageVector = Icons.Filled.ShoppingBag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "My Laptop Pre-Orders",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    TextButton(onClick = onBrowseLaptops) {
                        Text("Find Laptops")
                    }
                }
            }

            when (preOrdersState) {
                is FirestoreUiState.Loading -> {
                    item { LoadingSectionCard("Loading pre-orders...") }
                }
                is FirestoreUiState.Error -> {
                    item { ErrorSectionCard(preOrdersState.message) }
                }
                is FirestoreUiState.Success -> {
                    val orders = preOrdersState.data
                    if (orders.isEmpty()) {
                        item {
                            EmptySectionCard(
                                title = "No laptop pre-orders yet",
                                body = "Open any laptop from Find and tap \"Pre-Order Laptop\" to reserve your chosen store, price, and target date."
                            )
                        }
                    } else {
                        items(orders, key = { it.id }) { preOrder ->
                            PreOrderCard(
                                preOrder = preOrder,
                                isMutating = isMutating,
                                onOpenLaptop = { onOpenLaptopDetail(preOrder.laptopId) },
                                onCancel = { onCancelPreOrder(preOrder.id) },
                                onDelete = { onDeletePreOrder(preOrder.id) }
                            )
                        }
                    }
                }
            }

            // Direct Accessory Orders Section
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
                            imageVector = Icons.Filled.ShoppingBag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "My Accessory Orders",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    TextButton(onClick = onBrowseAccessories) {
                        Text("Shop Accessories")
                    }
                }
            }

            when (accessoryOrdersState) {
                is FirestoreUiState.Loading -> {
                    item { LoadingSectionCard("Loading accessory orders...") }
                }
                is FirestoreUiState.Error -> {
                    item { ErrorSectionCard(accessoryOrdersState.message) }
                }
                is FirestoreUiState.Success -> {
                    val accOrders = accessoryOrdersState.data
                    if (accOrders.isEmpty()) {
                        item {
                            EmptySectionCard(
                                title = "No accessory orders yet",
                                body = "Open the Accessories tab to buy mice, keyboards, longer warranty, or stands directly — LaptopScout automatically selects the lowest 4.5★+ trusted price."
                            )
                        }
                    } else {
                        items(accOrders, key = { it.id }) { order ->
                            AccessoryOrderCard(
                                order = order,
                                isMutating = isMutating,
                                onCancel = { onCancelAccessoryOrder(order.id) },
                                onDelete = { onDeleteAccessoryOrder(order.id) }
                            )
                        }
                    }
                }
            }

            // Submitted & Checked Computers Section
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
                            imageVector = Icons.Filled.LaptopMac,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "My Submitted Computers",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    TextButton(onClick = onOpenUpgradeCenter) {
                        Text("Check / Submit")
                    }
                }
            }

            when (submittedLaptopsState) {
                is FirestoreUiState.Loading -> {
                    item { LoadingSectionCard("Loading submitted computers...") }
                }
                is FirestoreUiState.Error -> {
                    item { ErrorSectionCard(submittedLaptopsState.message) }
                }
                is FirestoreUiState.Success -> {
                    val subs = submittedLaptopsState.data
                    if (subs.isEmpty()) {
                        item {
                            EmptySectionCard(
                                title = "No submitted computers yet",
                                body = "Found a laptop you want checked? Open Benchmarks & Add Computer to score every part, generate store links, and add it to the catalog."
                            )
                        }
                    } else {
                        items(subs, key = { it.id }) { sub ->
                            SubmittedLaptopAccountCard(
                                submitted = sub,
                                isMutating = isMutating,
                                onAddToCatalog = { onAddSubmittedToCatalog(sub) },
                                onOpenInApp = { onOpenLaptopDetail(sub.catalogLaptopId) },
                                onDelete = { onDeleteSubmittedLaptop(sub.id) }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SavedDateCard(
    savedDate: SavedPriceDate,
    isMutating: Boolean,
    onApplyDate: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = savedDate.dateLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!savedDate.laptopName.isNullOrBlank()) {
                    val priceText = savedDate.targetPriceInr?.let { " · ${formatInr(it.toInt())}" }.orEmpty()
                    Text(
                        text = "${savedDate.laptopName}$priceText",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (savedDate.note.isNotBlank()) {
                    Text(
                        text = savedDate.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            OutlinedButton(
                onClick = onApplyDate,
                modifier = Modifier.height(42.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Check")
            }
            IconButton(
                onClick = onDelete,
                enabled = !isMutating,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete saved date",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun PreOrderCard(
    preOrder: LaptopPreOrder,
    isMutating: Boolean,
    onOpenLaptop: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val status = preOrder.parsedStatus
    val isActive = status == PreOrderStatus.RESERVED

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = preOrder.companyName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = preOrder.laptopName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                StatusPill(
                    text = status.label,
                    icon = if (isActive) Icons.Filled.CheckCircle else null,
                    containerColor = if (isActive) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = if (isActive) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${preOrder.storeName} · ${preOrder.targetDateLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatInr(preOrder.priceInr.toInt()),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (preOrder.notes.isNotBlank()) {
                Text(
                    text = "Note: ${preOrder.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onOpenLaptop,
                    modifier = Modifier.height(42.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LaptopMac,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("View Laptop")
                }
                if (isActive) {
                    TextButton(
                        onClick = onCancel,
                        enabled = !isMutating,
                        modifier = Modifier.height(42.dp)
                    ) {
                        Text("Cancel Pre-Order", color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    TextButton(
                        onClick = onDelete,
                        enabled = !isMutating,
                        modifier = Modifier.height(42.dp)
                    ) {
                        Text("Remove")
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessoryOrderCard(
    order: AccessoryOrder,
    isMutating: Boolean,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalLaptopScoutColors.current
    val parsed = order.parsedStatus
    val isPlaced = parsed == AccessoryOrderStatus.PLACED

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isPlaced) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            }
        )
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
                Text(
                    text = "Order #${order.orderCode} · ${order.itemCount} item${if (order.itemCount > 1L) "s" else ""}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                StatusPill(
                    text = parsed.label,
                    icon = if (isPlaced) Icons.Filled.CheckCircle else null,
                    containerColor = if (isPlaced) semantic.trustedContainer else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (isPlaced) semantic.onTrustedContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = order.itemsSummary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Trusted Store: ${order.storeSummary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatInr(order.totalPriceInr.toInt()),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Text(
                text = "${order.paymentMethod} · ${order.shippingCity}" +
                    if (order.gstInvoiceRequested) " · GST Invoice" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (order.buyerNote.isNotBlank()) {
                Text(
                    text = "Note: ${order.buyerNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (isPlaced) {
                    TextButton(
                        onClick = onCancel,
                        enabled = !isMutating,
                        modifier = Modifier.height(42.dp)
                    ) {
                        Text("Cancel Order", color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    TextButton(
                        onClick = onDelete,
                        enabled = !isMutating,
                        modifier = Modifier.height(42.dp)
                    ) {
                        Text("Remove")
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingSectionCard(message: String) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Text(text = message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ErrorSectionCard(message: String) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun EmptySectionCard(title: String, body: String) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SubmittedLaptopAccountCard(
    submitted: SubmittedLaptop,
    isMutating: Boolean,
    onAddToCatalog: () -> Unit,
    onOpenInApp: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = submitted.brand,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = submitted.laptopName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = formatInr(submitted.estimatedPriceInr.toInt()),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Text(
                text = "${submitted.chipModel} · ${submitted.ramGb}GB RAM · ${submitted.storageGb}GB SSD · Single-Core ${submitted.singleCoreScore}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = submitted.upgradeVerdictText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = submitted.storeLinksSummary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!submitted.addedToCatalog) {
                    Button(
                        onClick = onAddToCatalog,
                        enabled = !isMutating,
                        modifier = Modifier.height(40.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Add to App Catalog")
                    }
                } else {
                    OutlinedButton(
                        onClick = onOpenInApp,
                        modifier = Modifier.height(40.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Open in App")
                    }
                }
                TextButton(
                    onClick = onDelete,
                    enabled = !isMutating,
                    modifier = Modifier.height(40.dp)
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun AppUpgradeRequestCard(
    upgrade: AppUpgradeRequest,
    isMutating: Boolean,
    onMarkApplied: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalLaptopScoutColors.current
    val status = upgrade.parsedStatus
    val isApplied = status == AppUpgradeStatus.APPLIED
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (upgrade.realComputerConfirmed) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = upgrade.manufacturer,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = upgrade.realComputerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                StatusPill(
                    text = status.label,
                    icon = if (upgrade.realComputerConfirmed) Icons.Filled.CheckCircle else null,
                    containerColor = when (status) {
                        AppUpgradeStatus.READY_NEXT_DAY -> semantic.trustedContainer
                        AppUpgradeStatus.APPLIED -> MaterialTheme.colorScheme.secondaryContainer
                        AppUpgradeStatus.NEEDS_REAL_COMPUTER -> MaterialTheme.colorScheme.errorContainer
                    },
                    contentColor = when (status) {
                        AppUpgradeStatus.READY_NEXT_DAY -> semantic.onTrustedContainer
                        AppUpgradeStatus.APPLIED -> MaterialTheme.colorScheme.onSecondaryContainer
                        AppUpgradeStatus.NEEDS_REAL_COMPUTER -> MaterialTheme.colorScheme.onErrorContainer
                    }
                )
            }

            Text(
                text = "Your Idea: ${upgrade.userIdea}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = upgrade.verificationNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "Next-Day Plan (tell LaptopScout tomorrow):",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = upgrade.nextDayPlan,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isApplied && upgrade.realComputerConfirmed) {
                    OutlinedButton(
                        onClick = onMarkApplied,
                        enabled = !isMutating,
                        modifier = Modifier.height(40.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Mark Applied")
                    }
                }
                TextButton(
                    onClick = onDelete,
                    enabled = !isMutating,
                    modifier = Modifier.height(40.dp)
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun AppearanceAndTipsCard(
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    showSimpleTips: Boolean,
    onToggleSimpleTips: (Boolean) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isDarkMode) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = if (isDarkMode) "Dark Mode (Black & Red)" else "Light Mode (Royal Cream)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Switch between Royal Cream & Purple or Pure Black & Red",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = isDarkMode,
                    onCheckedChange = onToggleDarkMode,
                    modifier = Modifier.testTag("account_dark_mode_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Beginner Tips",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Show plain-English hints on scores and specs",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = showSimpleTips,
                    onCheckedChange = onToggleSimpleTips,
                    modifier = Modifier.testTag("beginner_tips_switch")
                )
            }
        }
    }
}


