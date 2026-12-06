package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LaptopCatalogRepository
import com.example.model.Laptop
import com.example.ui.components.ComponentBenchmarkCard
import com.example.ui.components.formatInr
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalLaptopScoutColors
import com.example.viewmodel.CheckedComputerResult
import com.example.viewmodel.SubmitCheckUiState
import com.example.viewmodel.UpgradeCenterViewModel
import com.example.viewmodel.UploadedPhotoGuardState
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UpgradeAndSubmitScreen(
    upgradeViewModel: UpgradeCenterViewModel,
    initialLaptopId: String?,
    allCatalogLaptops: List<Laptop>,
    firebaseUser: FirebaseUser?,
    showSimpleTips: Boolean,
    isMutatingAccount: Boolean,
    onSaveCheckedToAccount: (CheckedComputerResult, Boolean) -> Unit,
    onAddLaptopToCatalog: (CheckedComputerResult) -> Unit,
    onBuyDirectlyWithBundle: (Laptop) -> Unit,
    onOpenLaptopDetail: (String) -> Unit,
    onOpenMessageOwner: (prefillSubject: String, prefillMessage: String) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = showBackButton, onBack = onBack)

    val semantic = LocalLaptopScoutColors.current
    val context = LocalContext.current
    val uiScope = rememberCoroutineScope()
    val inputs by upgradeViewModel.inputs.collectAsStateWithLifecycle()
    val liveReport by upgradeViewModel.liveReport.collectAsStateWithLifecycle()
    val submitForm by upgradeViewModel.submitForm.collectAsStateWithLifecycle()
    val submitState by upgradeViewModel.submitState.collectAsStateWithLifecycle()
    val uploadedPhotoState by upgradeViewModel.uploadedPhotoState.collectAsStateWithLifecycle()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            uiScope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    decodeSafeUploadBitmap(context, uri)
                }
                if (decoded != null) {
                    upgradeViewModel.verifyAndAttachComputerPhoto(decoded)
                }
            }
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(initialLaptopId) {
        if (!initialLaptopId.isNullOrBlank()) {
            allCatalogLaptops.firstOrNull { it.id == initialLaptopId }?.let { laptop ->
                upgradeViewModel.selectCatalogLaptopForBenchmark(laptop)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Benchmarks & Add Computer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Higher score = better laptop · Instant upgrade advice",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("upgrade_center_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("1. Benchmark & Upgrade") },
                    icon = { Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("upgrade_tab_benchmark")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("2. Submit & Generate Links") },
                    icon = { Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("upgrade_tab_submit")
                )
            }

            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 880.dp)
                        .align(Alignment.TopCenter),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (selectedTab == 0) {
                        // Presets & Simple Explanation
                        item {
                            Card(
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Check Any Computer's Component Scores",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Celeron is Level 1 (weakest chip sold today). Anything lower scores 0 -> You Lose & Must Upgrade! Try Dell's first computer (316LT 1989), Dell OptiPlex, or test scores like 3 or 9:",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(
                                            selected = inputs.singleCoreInput == "0" && inputs.loadedReferenceLabel?.contains("316LT") == true,
                                            onClick = {
                                                upgradeViewModel.applyBenchmarkPreset(
                                                    name = "Dell's 1st Laptop: Dell 316LT (1989 Intel 386SX)",
                                                    singleCore = 0,
                                                    multiCore = 0,
                                                    gpuScore = 0,
                                                    ramGb = 1,
                                                    storageGb = 40,
                                                    ageYears = 37
                                                )
                                            },
                                            label = { Text("Dell 1st PC: 316LT (Score 0)") },
                                            modifier = Modifier.testTag("preset_dell_first_316lt")
                                        )
                                        FilterChip(
                                            selected = inputs.loadedReferenceLabel?.contains("Vintage Dell OptiPlex") == true,
                                            onClick = {
                                                upgradeViewModel.applyBenchmarkPreset(
                                                    name = "Vintage Dell OptiPlex 755 (Core 2 Duo)",
                                                    singleCore = 190,
                                                    multiCore = 340,
                                                    gpuScore = 45,
                                                    ramGb = 4,
                                                    storageGb = 250,
                                                    ageYears = 17
                                                )
                                            },
                                            label = { Text("Dell OptiPlex Old (0 · Lose)") },
                                            modifier = Modifier.testTag("preset_dell_optiplex_old")
                                        )
                                        FilterChip(
                                            selected = inputs.singleCoreInput == "690",
                                            onClick = {
                                                upgradeViewModel.applyBenchmarkPreset(
                                                    name = "Intel Celeron N4500 (Level 1 Weakest Chip Today)",
                                                    singleCore = 690,
                                                    multiCore = 1650,
                                                    gpuScore = 420,
                                                    ramGb = 8,
                                                    storageGb = 256,
                                                    ageYears = 3
                                                )
                                            },
                                            label = { Text("Celeron N4500 (Level 1)") },
                                            modifier = Modifier.testTag("preset_celeron_floor")
                                        )
                                        FilterChip(
                                            selected = inputs.loadedReferenceLabel?.contains("OptiPlex 7020") == true,
                                            onClick = {
                                                upgradeViewModel.applyBenchmarkPreset(
                                                    name = "Modern Dell OptiPlex 7020 (Core i5-14500T)",
                                                    singleCore = 2290,
                                                    multiCore = 9800,
                                                    gpuScore = 2400,
                                                    ramGb = 16,
                                                    storageGb = 512,
                                                    ageYears = 1
                                                )
                                            },
                                            label = { Text("Dell OptiPlex 7020 (i5)") },
                                            modifier = Modifier.testTag("preset_dell_optiplex_modern")
                                        )
                                        FilterChip(
                                            selected = inputs.singleCoreInput == "3",
                                            onClick = {
                                                upgradeViewModel.applyBenchmarkPreset(
                                                    name = "Super Slow PC (Score 3)",
                                                    singleCore = 3,
                                                    multiCore = 9,
                                                    gpuScore = 40,
                                                    ramGb = 2,
                                                    storageGb = 128,
                                                    ageYears = 9
                                                )
                                            },
                                            label = { Text("Test Score: 3") },
                                            modifier = Modifier.testTag("preset_score_3")
                                        )
                                        FilterChip(
                                            selected = inputs.singleCoreInput == "9",
                                            onClick = {
                                                upgradeViewModel.applyBenchmarkPreset(
                                                    name = "Slow Laptop (Score 9)",
                                                    singleCore = 9,
                                                    multiCore = 28,
                                                    gpuScore = 150,
                                                    ramGb = 4,
                                                    storageGb = 256,
                                                    ageYears = 6
                                                )
                                            },
                                            label = { Text("Test Score: 9") },
                                            modifier = Modifier.testTag("preset_score_9")
                                        )
                                        FilterChip(
                                            selected = inputs.singleCoreInput == "2180",
                                            onClick = {
                                                upgradeViewModel.applyBenchmarkPreset(
                                                    name = "Modern Office Core i5",
                                                    singleCore = 2180,
                                                    multiCore = 10400,
                                                    gpuScore = 2400,
                                                    ramGb = 16,
                                                    storageGb = 512,
                                                    ageYears = 1
                                                )
                                            },
                                            label = { Text("Modern i5 (2180)") }
                                        )
                                        FilterChip(
                                            selected = inputs.singleCoreInput == "3680",
                                            onClick = {
                                                upgradeViewModel.applyBenchmarkPreset(
                                                    name = "Apple M4 Pro-Tier",
                                                    singleCore = 3680,
                                                    multiCore = 14600,
                                                    gpuScore = 6800,
                                                    ramGb = 24,
                                                    storageGb = 1024,
                                                    ageYears = 0
                                                )
                                            },
                                            label = { Text("Apple M4 (3680)") }
                                        )
                                    }

                                    Text(
                                        text = "Or Check a Laptop From Catalog:",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        allCatalogLaptops.take(12).forEach { laptop ->
                                            val isSelected = inputs.selectedCatalogLaptopId == laptop.id
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = { upgradeViewModel.selectCatalogLaptopForBenchmark(laptop) },
                                                label = { Text(laptop.name) }
                                            )
                                        }
                                    }

                                    if (!inputs.loadedReferenceLabel.isNullOrBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Reference scores loaded from: ${inputs.loadedReferenceLabel}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = inputs.computerName,
                                        onValueChange = { v -> upgradeViewModel.updateBenchmarkInputs { it.copy(computerName = v) } },
                                        label = { Text("Your Device") },
                                        placeholder = { Text("Your Device") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("benchmark_your_device_input")
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = inputs.singleCoreInput,
                                            onValueChange = { v ->
                                                upgradeViewModel.updateBenchmarkInputs { it.copy(singleCoreInput = v.filter(Char::isDigit)) }
                                            },
                                            label = { Text("Single-Core") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("benchmark_single_core_input")
                                        )
                                        OutlinedTextField(
                                            value = inputs.multiCoreInput,
                                            onValueChange = { v ->
                                                upgradeViewModel.updateBenchmarkInputs { it.copy(multiCoreInput = v.filter(Char::isDigit)) }
                                            },
                                            label = { Text("Multi-Core") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = inputs.gpuInput,
                                            onValueChange = { v ->
                                                upgradeViewModel.updateBenchmarkInputs { it.copy(gpuInput = v.filter(Char::isDigit)) }
                                            },
                                            label = { Text("GPU Score") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = inputs.ramGbInput,
                                            onValueChange = { v ->
                                                upgradeViewModel.updateBenchmarkInputs { it.copy(ramGbInput = v.filter(Char::isDigit)) }
                                            },
                                            label = { Text("RAM (GB)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = inputs.storageGbInput,
                                            onValueChange = { v ->
                                                upgradeViewModel.updateBenchmarkInputs { it.copy(storageGbInput = v.filter(Char::isDigit)) }
                                            },
                                            label = { Text("SSD (GB)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = inputs.ageYearsInput,
                                            onValueChange = { v ->
                                                upgradeViewModel.updateBenchmarkInputs { it.copy(ageYearsInput = v.filter(Char::isDigit)) }
                                            },
                                            label = { Text("Age (Yrs)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        // Live Component Benchmark Card + Verdict
                        item {
                            ComponentBenchmarkCard(
                                report = liveReport,
                                showSimpleTips = showSimpleTips
                            )
                        }

                        // Jump to Tab 2 CTA
                        item {
                            OutlinedButton(
                                onClick = { selectedTab = 1 },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Want to Submit a Laptop, Get Store Links & Add It to App? Go to Tab 2")
                            }
                        }
                    } else {
                        // TAB 2: Submit Computer -> Gemini Check + Store Links + Add to Catalog
                        item {
                            Card(
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Found a Computer? Send It to Check & Generate Store Links",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Type any computer you spotted online or in the app. Gemini checks every component score, generates Amazon/Flipkart/Croma/Brand store links, and lets you add it directly into LaptopScout.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("HP", "Lenovo", "Dell", "ASUS", "Acer", "Apple", "MSI", "Samsung", "Sony").forEach { brand ->
                                            FilterChip(
                                                selected = submitForm.brand.equals(brand, ignoreCase = true),
                                                onClick = { upgradeViewModel.updateSubmitForm { it.copy(brand = brand) } },
                                                label = { Text(brand) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                                )
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = submitForm.name,
                                        onValueChange = { v -> upgradeViewModel.updateSubmitForm { it.copy(name = v) } },
                                        label = { Text("Laptop / Computer Name (e.g. Victus 16 RTX 4060)") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("submit_computer_name_input")
                                    )

                                    OutlinedTextField(
                                        value = submitForm.chipModel,
                                        onValueChange = { v -> upgradeViewModel.updateSubmitForm { it.copy(chipModel = v) } },
                                        label = { Text("Processor / Chip (e.g. Ryzen 7 7840HS / Core Ultra 5)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = submitForm.ramGb,
                                            onValueChange = { v ->
                                                upgradeViewModel.updateSubmitForm { it.copy(ramGb = v.filter(Char::isDigit)) }
                                            },
                                            label = { Text("RAM (GB)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = submitForm.storageGb,
                                            onValueChange = { v ->
                                                upgradeViewModel.updateSubmitForm { it.copy(storageGb = v.filter(Char::isDigit)) }
                                            },
                                            label = { Text("SSD (GB)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = submitForm.estimatedPriceInr,
                                            onValueChange = { v ->
                                                upgradeViewModel.updateSubmitForm { it.copy(estimatedPriceInr = v.filter(Char::isDigit)) }
                                            },
                                            label = { Text("Price (₹)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    OutlinedTextField(
                                        value = submitForm.graphicsModel,
                                        onValueChange = { v -> upgradeViewModel.updateSubmitForm { it.copy(graphicsModel = v) } },
                                        label = { Text("Graphics (e.g. NVIDIA RTX 4050 6GB or Integrated)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    OutlinedTextField(
                                        value = submitForm.notes,
                                        onValueChange = { v -> upgradeViewModel.updateSubmitForm { it.copy(notes = v) } },
                                        label = { Text("Optional question (e.g. Worth upgrading from 2019 laptop?)") },
                                        maxLines = 2,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    // Safe Product Photo Upload Guard (Blocks Wrong Uploads Before Attaching)
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Shield,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Optional Product Photo (Wrong-Upload Guard)",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Text(
                                                text = "Gemini inspects your selected photo and blocks accidental wrong images (wrong brand, MacBook Neo on a Windows laptop, mouse/sticker, selfie, or banner) before it can be attached.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )

                                            when (val photoState = uploadedPhotoState) {
                                                is UploadedPhotoGuardState.Idle -> {
                                                    OutlinedButton(
                                                        onClick = {
                                                            photoPickerLauncher.launch(
                                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                            )
                                                        },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .testTag("pick_upload_photo_button"),
                                                        shape = RoundedCornerShape(12.dp)
                                                    ) {
                                                        Icon(Icons.Filled.AddPhotoAlternate, null, modifier = Modifier.size(18.dp))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text("Pick & Verify Computer Photo")
                                                    }
                                                }
                                                is UploadedPhotoGuardState.Checking -> {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                                        Text(
                                                            text = "Checking image match with Gemini...",
                                                            style = MaterialTheme.typography.bodySmall
                                                        )
                                                    }
                                                }
                                                is UploadedPhotoGuardState.Approved -> {
                                                    Surface(
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = semantic.trustedContainer,
                                                        border = BorderStroke(1.dp, semantic.trustedGreen.copy(alpha = 0.4f)),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(10.dp),
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Image(
                                                                bitmap = photoState.bitmap.asImageBitmap(),
                                                                contentDescription = "Verified uploaded computer photo",
                                                                contentScale = ContentScale.Crop,
                                                                modifier = Modifier
                                                                    .size(64.dp)
                                                                    .clip(RoundedCornerShape(10.dp))
                                                            )
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = "Verified Match (${photoState.confidence}%)",
                                                                    style = MaterialTheme.typography.labelLarge,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = semantic.onTrustedContainer
                                                                )
                                                                Text(
                                                                    text = photoState.reason,
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    color = semantic.onTrustedContainer
                                                                )
                                                            }
                                                            IconButton(onClick = { upgradeViewModel.clearUploadedPhoto() }) {
                                                                Icon(
                                                                    imageVector = Icons.Filled.Close,
                                                                    contentDescription = "Remove attached photo"
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                is UploadedPhotoGuardState.Rejected -> {
                                                    Surface(
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = MaterialTheme.colorScheme.errorContainer,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(10.dp),
                                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Text(
                                                                text = photoState.reason,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                                modifier = Modifier.testTag("upload_photo_rejected_text")
                                                            )
                                                            OutlinedButton(
                                                                onClick = {
                                                                    photoPickerLauncher.launch(
                                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                                    )
                                                                },
                                                                modifier = Modifier.testTag("retry_pick_upload_photo_button")
                                                            ) {
                                                                Text("Choose Correct Computer Photo")
                                                            }
                                                        }
                                                    }
                                                }
                                                is UploadedPhotoGuardState.Error -> {
                                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        Text(
                                                            text = photoState.message,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.error
                                                        )
                                                        OutlinedButton(
                                                            onClick = {
                                                                photoPickerLauncher.launch(
                                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                                )
                                                            }
                                                        ) {
                                                            Text("Try Another Photo")
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = { upgradeViewModel.submitAndVerifyComputer() },
                                        enabled = submitState !is SubmitCheckUiState.Checking,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("submit_send_check_button"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Send to Check & Generate Store Links")
                                    }
                                }
                            }
                        }

                        // Verification Status / Result
                        when (val state = submitState) {
                            is SubmitCheckUiState.Idle -> Unit
                            is SubmitCheckUiState.Checking -> {
                                item {
                                    Card(
                                        shape = MaterialTheme.shapes.large,
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(20.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                            Text(
                                                text = state.statusText,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    }
                                }
                            }
                            is SubmitCheckUiState.Error -> {
                                item {
                                    Card(
                                        shape = MaterialTheme.shapes.large,
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = state.message,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            OutlinedButton(
                                                onClick = { upgradeViewModel.submitAndVerifyComputer() }
                                            ) {
                                                Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Retry Check")
                                            }
                                        }
                                    }
                                }
                            }
                            is SubmitCheckUiState.Checked -> {
                                val res = state.result
                                item {
                                    Card(
                                        shape = MaterialTheme.shapes.large,
                                        colors = CardDefaults.cardColors(containerColor = semantic.trustedContainer),
                                        border = BorderStroke(1.dp, semantic.trustedGreen.copy(alpha = 0.45f))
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
                                                Icon(Icons.Filled.CheckCircle, null, tint = semantic.trustedGreen)
                                                Text(
                                                    text = "Checked: ${res.laptopName}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = semantic.onTrustedContainer
                                                )
                                            }
                                            Text(
                                                text = res.aiReviewSummary,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = semantic.onTrustedContainer
                                            )
                                            Text(
                                                text = "Estimated Fair India Price: ${formatInr(res.estimatedPriceInr)}",
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = semantic.onTrustedContainer
                                            )
                                        }
                                    }
                                }

                                item {
                                    ComponentBenchmarkCard(
                                        report = res.report,
                                        showSimpleTips = showSimpleTips
                                    )
                                }

                                item {
                                    Card(
                                        shape = MaterialTheme.shapes.large,
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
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
                                                Icon(Icons.Filled.Storefront, null, tint = MaterialTheme.colorScheme.primary)
                                                Text(
                                                    text = "Generated Trusted Store Links",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            res.storeLinks.forEach { link ->
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = "${link.storeName} · ${formatInr(link.estimatedPriceInr)}",
                                                                style = MaterialTheme.typography.titleSmall,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                            Text(
                                                                text = link.safetyNote,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = semantic.trustedGreen
                                                            )
                                                        }
                                                        TextButton(
                                                            onClick = {
                                                                runCatching {
                                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
                                                                }
                                                            }
                                                        ) {
                                                            Text("Open Link")
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(15.dp))
                                                        }
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(4.dp))

                                            Button(
                                                onClick = { onAddLaptopToCatalog(res) },
                                                enabled = !res.addedToAppCatalog,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(48.dp)
                                                    .testTag("add_checked_laptop_to_catalog_button"),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Icon(Icons.Filled.AddCircle, null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    if (res.addedToAppCatalog) {
                                                        "Added to App Catalog (${LaptopCatalogRepository.allLaptops.size} models)"
                                                    } else {
                                                        "Add Laptop to App Catalog Now"
                                                    }
                                                )
                                            }

                                            if (res.addedToAppCatalog) {
                                                OutlinedButton(
                                                    onClick = { onOpenLaptopDetail(res.builtLaptop.id) },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(44.dp),
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Text("Open ${res.laptopName} in App")
                                                }
                                            }

                                            FlowRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = { onBuyDirectlyWithBundle(res.builtLaptop) },
                                                    modifier = Modifier.weight(1f),
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Icon(Icons.Filled.ShoppingBag, null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Buy Directly & Bundle")
                                                }
                                                OutlinedButton(
                                                    onClick = { onSaveCheckedToAccount(res, res.addedToAppCatalog) },
                                                    enabled = !isMutatingAccount && res.savedSubmissionId == null,
                                                    modifier = Modifier.weight(1f),
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Text(
                                                        when {
                                                            res.savedSubmissionId != null -> "Saved in Account ✓"
                                                            firebaseUser == null -> "Sign In to Save"
                                                            else -> "Save to Account"
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.SupportAgent, null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "Spot a Wrong Photo, Missing Laptop or Glitch?",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Send a direct message to the app owner so we can fix wrong product images or listings fast.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = {
                                        val subject = if (submitForm.name.isNotBlank()) {
                                            "Listing/Photo Help: ${submitForm.brand} ${submitForm.name}".trim()
                                        } else {
                                            "Listing or Photo Fix Request"
                                        }
                                        val body = if (submitForm.name.isNotBlank()) {
                                            "Please check ${submitForm.brand} ${submitForm.name} (${submitForm.notes.ifBlank { "photo/listing issue" }})."
                                        } else {
                                            ""
                                        }
                                        onOpenMessageOwner(subject, body)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("add_page_message_owner_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Tell Owner & Get App Reply")
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}

private fun decodeSafeUploadBitmap(context: android.content.Context, uri: Uri): Bitmap? {
    return try {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val maxSide = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        var sampleSize = 1
        while (maxSide / sampleSize > 1024) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize.coerceAtLeast(1)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    } catch (_: Exception) {
        null
    }
}
