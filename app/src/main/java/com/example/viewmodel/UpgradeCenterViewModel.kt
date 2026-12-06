package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BenchmarkEngine
import com.example.data.LaptopBenchmarkReport
import com.example.data.LaptopCatalogRepository
import com.example.data.RetailerAggregator
import com.example.data.StoreThumbnailRepository
import com.example.data.ThumbnailVerificationOutcome
import com.example.model.ChipBrand
import com.example.model.DurabilityTier
import com.example.model.GraphicsType
import com.example.model.Laptop
import com.example.model.LaptopCategory
import com.example.model.LaptopCompanyDirectory
import com.example.model.OsType
import com.example.model.RamType
import com.example.model.RawRetailerListing
import com.example.model.StorageType
import com.example.model.StoreOffer
import com.example.model.SubmittedLaptop
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "UpgradeCenterVM"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class GeneratedStoreLink(
    val storeName: String,
    val url: String,
    val estimatedPriceInr: Int,
    val safetyNote: String
)

data class CheckedComputerResult(
    val catalogLaptopId: String,
    val laptopName: String,
    val brand: String,
    val chipModel: String,
    val ramGb: Int,
    val storageGb: Int,
    val graphicsModel: String,
    val estimatedPriceInr: Int,
    val aiReviewSummary: String,
    val report: LaptopBenchmarkReport,
    val storeLinks: List<GeneratedStoreLink>,
    val builtLaptop: Laptop,
    val savedSubmissionId: String? = null,
    val addedToAppCatalog: Boolean = false
)

sealed interface SubmitCheckUiState {
    data object Idle : SubmitCheckUiState
    data class Checking(val statusText: String) : SubmitCheckUiState
    data class Checked(val result: CheckedComputerResult) : SubmitCheckUiState
    data class Error(val message: String) : SubmitCheckUiState
}

sealed interface UploadedPhotoGuardState {
    data object Idle : UploadedPhotoGuardState
    data class Checking(val fileLabel: String) : UploadedPhotoGuardState
    data class Approved(
        val bitmap: Bitmap,
        val reason: String,
        val confidence: Int
    ) : UploadedPhotoGuardState
    data class Rejected(val reason: String) : UploadedPhotoGuardState
    data class Error(val message: String) : UploadedPhotoGuardState
}

data class CustomBenchmarkInputs(
    val computerName: String = "Your Device",
    val singleCoreInput: String = "9",
    val multiCoreInput: String = "28",
    val gpuInput: String = "150",
    val ramGbInput: String = "8",
    val storageGbInput: String = "256",
    val ageYearsInput: String = "5",
    val selectedCatalogLaptopId: String? = null,
    val loadedReferenceLabel: String? = null
)

data class SubmitComputerForm(
    val name: String = "",
    val brand: String = "HP",
    val chipModel: String = "",
    val ramGb: String = "16",
    val storageGb: String = "512",
    val estimatedPriceInr: String = "54990",
    val graphicsModel: String = "Integrated Graphics",
    val notes: String = ""
)

class UpgradeCenterViewModel(application: Application) : AndroidViewModel(application) {

    private val thumbnailRepo = StoreThumbnailRepository.getInstance(application.applicationContext)

    private val _inputs = MutableStateFlow(CustomBenchmarkInputs())
    val inputs: StateFlow<CustomBenchmarkInputs> = _inputs.asStateFlow()

    private val _liveReport = MutableStateFlow(computeLiveReport(_inputs.value))
    val liveReport: StateFlow<LaptopBenchmarkReport> = _liveReport.asStateFlow()

    private val _submitForm = MutableStateFlow(SubmitComputerForm())
    val submitForm: StateFlow<SubmitComputerForm> = _submitForm.asStateFlow()

    private val _submitState = MutableStateFlow<SubmitCheckUiState>(SubmitCheckUiState.Idle)
    val submitState: StateFlow<SubmitCheckUiState> = _submitState.asStateFlow()

    private val _uploadedPhotoState = MutableStateFlow<UploadedPhotoGuardState>(UploadedPhotoGuardState.Idle)
    val uploadedPhotoState: StateFlow<UploadedPhotoGuardState> = _uploadedPhotoState.asStateFlow()

    private val checkComputerSchema = Schema.obj(
        properties = mapOf(
            "normalizedName" to Schema.string(description = "Clean full model name of the computer."),
            "normalizedBrand" to Schema.string(description = "Manufacturer brand e.g. HP, Lenovo, Dell, ASUS, Apple."),
            "normalizedChip" to Schema.string(description = "Processor model string."),
            "normalizedGraphics" to Schema.string(description = "Graphics processor name."),
            "singleCoreScore" to Schema.integer(description = "Realistic Geekbench 6 single-core score (0 for below-Celeron/1980s/vintage chips like Dell 316LT, 690 for Celeron level 1, 2180 for i5-13th, 3680 for M4)."),
            "multiCoreScore" to Schema.integer(description = "Realistic Geekbench 6 multi-core score (0 if below-Celeron vintage hardware)."),
            "gpuScore" to Schema.integer(description = "Realistic OpenCL/Metal GPU score (0 if legacy/no shader GPU)."),
            "estimatedPriceInr" to Schema.integer(description = "Realistic fair Indian street price in INR."),
            "aiReviewSummary" to Schema.string(description = "2-3 plain-English beginner sentences checking value, upgradeability, and honest pros/cons."),
            "amazonPriceInr" to Schema.integer(description = "Estimated price in INR on Amazon.in."),
            "flipkartPriceInr" to Schema.integer(description = "Estimated price in INR on Flipkart."),
            "cromaPriceInr" to Schema.integer(description = "Estimated price in INR on Croma."),
            "officialStorePriceInr" to Schema.integer(description = "Estimated price in INR on Official Brand Store.")
        )
    )

    private fun createCheckModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                responseMimeType = "application/json"
                responseSchema = checkComputerSchema
                maxOutputTokens = 2048
            },
            systemInstruction = content {
                text(
                    "You are LaptopScout India's hardware verification & benchmark checker. When a user submits a computer they found (even old or unusual like Dell 316LT or Dell OptiPlex), evaluate realistic Geekbench 6 scores (Celeron is baseline level 1 at 690; anything slower scores 0), give honest Indian INR pricing, and verify whether it is worth buying or upgrading."
                )
            }
        )

    private val primaryModel by lazy { createCheckModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val fallbackModel by lazy { createCheckModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }

    init {
        LaptopCatalogRepository.init(application)
    }

    fun selectCatalogLaptopForBenchmark(laptop: Laptop) {
        val current = _inputs.value
        val preservedDeviceName = current.computerName
            .takeIf { it.isNotBlank() && it != current.loadedReferenceLabel && it != "My Current Computer" }
            ?: "Your Device"
        val report = BenchmarkEngine.evaluateLaptop(laptop).copy(computerName = preservedDeviceName)
        _inputs.value = CustomBenchmarkInputs(
            computerName = preservedDeviceName,
            singleCoreInput = report.singleCoreScore.toString(),
            multiCoreInput = report.multiCoreScore.toString(),
            gpuInput = report.gpuScore.toString(),
            ramGbInput = laptop.ramGb.toString(),
            storageGbInput = laptop.storageGb.toString(),
            ageYearsInput = (2026 - laptop.releaseYear).coerceAtLeast(0).toString(),
            selectedCatalogLaptopId = laptop.id,
            loadedReferenceLabel = laptop.fullDisplayName
        )
        _liveReport.value = report
        // Also pre-fill Submit form cleanly if the user wants to share/save/customize it
        _submitForm.update {
            it.copy(
                name = laptop.name,
                brand = laptop.brand,
                chipModel = laptop.chipModel,
                ramGb = laptop.ramGb.toString(),
                storageGb = laptop.storageGb.toString(),
                estimatedPriceInr = laptop.lowestPriceOverall.toString(),
                graphicsModel = laptop.graphicsModel
            )
        }
    }

    fun applyBenchmarkPreset(
        name: String,
        singleCore: Int,
        multiCore: Int,
        gpuScore: Int,
        ramGb: Int,
        storageGb: Int,
        ageYears: Int
    ) {
        val current = _inputs.value
        val preservedDeviceName = current.computerName
            .takeIf { it.isNotBlank() && it != current.loadedReferenceLabel && it != "My Current Computer" }
            ?: "Your Device"
        val next = CustomBenchmarkInputs(
            computerName = preservedDeviceName,
            singleCoreInput = singleCore.toString(),
            multiCoreInput = multiCore.toString(),
            gpuInput = gpuScore.toString(),
            ramGbInput = ramGb.toString(),
            storageGbInput = storageGb.toString(),
            ageYearsInput = ageYears.toString(),
            selectedCatalogLaptopId = null,
            loadedReferenceLabel = name
        )
        _inputs.value = next
        _liveReport.value = computeLiveReport(next)
    }

    fun updateBenchmarkInputs(transform: (CustomBenchmarkInputs) -> CustomBenchmarkInputs) {
        val next = transform(_inputs.value).copy(selectedCatalogLaptopId = null)
        _inputs.value = next
        _liveReport.value = computeLiveReport(next)
    }

    fun updateSubmitForm(transform: (SubmitComputerForm) -> SubmitComputerForm) {
        _submitForm.update(transform)
    }

    fun resetSubmitResult() {
        _submitState.value = SubmitCheckUiState.Idle
    }

    fun clearUploadedPhoto() {
        _uploadedPhotoState.value = UploadedPhotoGuardState.Idle
    }

    fun verifyAndAttachComputerPhoto(bitmap: Bitmap, fileLabel: String = "Selected photo") {
        val form = _submitForm.value
        val targetName = form.name.trim()
        if (targetName.isEmpty()) {
            _uploadedPhotoState.value = UploadedPhotoGuardState.Rejected(
                "Enter the Computer Name first so Gemini can verify that your uploaded image matches it (blocks wrong uploads!)."
            )
            return
        }
        val targetBrand = form.brand.trim().ifBlank { "HP" }
        val targetPrice = form.estimatedPriceInr.toIntOrNull()?.coerceIn(2000, 350_000_000) ?: 54990

        viewModelScope.launch {
            _uploadedPhotoState.value = UploadedPhotoGuardState.Checking(fileLabel)
            when (val verdict = thumbnailRepo.verifyUserUploadedComputerPhoto(
                bitmap = bitmap,
                computerName = targetName,
                brand = targetBrand,
                priceInr = targetPrice
            )) {
                is ThumbnailVerificationOutcome.Approved -> {
                    _uploadedPhotoState.value = UploadedPhotoGuardState.Approved(
                        bitmap = bitmap,
                        reason = verdict.reason,
                        confidence = verdict.confidence
                    )
                }
                is ThumbnailVerificationOutcome.Rejected -> {
                    _uploadedPhotoState.value = UploadedPhotoGuardState.Rejected(
                        "Wrong image blocked: ${verdict.reason}. Please upload a genuine photo of $targetBrand $targetName."
                    )
                }
                is ThumbnailVerificationOutcome.ServiceError -> {
                    _uploadedPhotoState.value = UploadedPhotoGuardState.Error(
                        "Could not verify photo right now (${verdict.message}). Wrong-upload protection requires Gemini verification before attaching."
                    )
                }
            }
        }
    }

    fun markResultSavedAndAdded(submissionId: String? = null, addedToCatalog: Boolean? = null) {
        val cur = (_submitState.value as? SubmitCheckUiState.Checked)?.result ?: return
        _submitState.value = SubmitCheckUiState.Checked(
            cur.copy(
                savedSubmissionId = submissionId ?: cur.savedSubmissionId,
                addedToAppCatalog = addedToCatalog ?: cur.addedToAppCatalog
            )
        )
    }

    fun submitAndVerifyComputer() {
        val form = _submitForm.value
        val nameClean = form.name.trim()
        val brandClean = form.brand.trim().ifBlank { "HP" }
        val chipClean = form.chipModel.trim().ifBlank { "Intel Core i5-13420H" }
        val ramClean = form.ramGb.toIntOrNull()?.coerceIn(1, 256) ?: 16
        val storageClean = form.storageGb.toIntOrNull()?.coerceIn(32, 16384) ?: 512
        val priceClean = form.estimatedPriceInr.toIntOrNull()?.coerceIn(2000, 350_000_000) ?: 54990
        val gpuClean = form.graphicsModel.trim().ifBlank { "Integrated Graphics" }

        if (nameClean.isEmpty()) {
            _submitState.value = SubmitCheckUiState.Error("Please enter the computer's name first.")
            return
        }

        val prompt = """
            Verify this computer submitted by an Indian LaptopScout buyer:
            - Computer Name: $nameClean
            - Brand: $brandClean
            - Processor / Chip: $chipClean
            - RAM: $ramClean GB
            - Storage: $storageClean GB
            - Graphics: $gpuClean
            - Price Found: ₹$priceClean
            - Extra Note from Buyer: ${form.notes.ifBlank { "None" }}

            Estimate realistic Geekbench-style singleCoreScore, multiCoreScore, gpuScore, fair Indian store prices (Amazon.in, Flipkart, Croma, Official Brand Store), and give a clear 2-3 sentence beginner-friendly review checking if this computer is good or needs an upgrade soon.
        """.trimIndent()

        viewModelScope.launch {
            _submitState.value = SubmitCheckUiState.Checking("Checking specs & generating benchmark scores with Gemini...")
            try {
                val rawJson = runWithFallback(primaryModel, fallbackModel) { model ->
                    val sb = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            sb.append(delta)
                            _submitState.value = SubmitCheckUiState.Checking("Verifying components & building trusted store links...")
                        }
                    }
                    sb.toString()
                }

                if (rawJson.isBlank()) {
                    _submitState.value = SubmitCheckUiState.Error("Gemini returned an empty response. Please tap Retry.")
                    return@launch
                }

                val parsed = parseCheckedResult(
                    rawJson = rawJson,
                    fallbackBrand = brandClean,
                    fallbackName = nameClean,
                    fallbackChip = chipClean,
                    fallbackGpu = gpuClean,
                    ramGb = ramClean,
                    storageGb = storageClean,
                    fallbackPrice = priceClean
                )
                _submitState.value = SubmitCheckUiState.Checked(parsed)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Submit check timed out", e)
                _submitState.value = SubmitCheckUiState.Error("Gemini timed out while checking your computer. Please tap Retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Submit check failed", e)
                _submitState.value = SubmitCheckUiState.Error(
                    e.localizedMessage ?: "Failed to verify submitted computer."
                )
            }
        }
    }

    fun addCheckedComputerToCatalog(): Laptop? {
        val current = (_submitState.value as? SubmitCheckUiState.Checked)?.result ?: return null
        LaptopCatalogRepository.addCustomLaptop(current.builtLaptop)
        val approvedPhoto = _uploadedPhotoState.value as? UploadedPhotoGuardState.Approved
        if (approvedPhoto != null) {
            val built = current.builtLaptop
            viewModelScope.launch {
                thumbnailRepo.cacheVerifiedUploadedPhoto(
                    itemId = built.id,
                    sourceName = "Verified User Upload",
                    sourceListingUrl = current.storeLinks.firstOrNull()?.url ?: "https://www.amazon.in",
                    bitmap = approvedPhoto.bitmap,
                    verificationNote = approvedPhoto.reason,
                    confidenceScore = approvedPhoto.confidence
                )
            }
        }
        _submitState.value = SubmitCheckUiState.Checked(current.copy(addedToAppCatalog = true))
        return current.builtLaptop
    }

    private fun parseCheckedResult(
        rawJson: String,
        fallbackBrand: String,
        fallbackName: String,
        fallbackChip: String,
        fallbackGpu: String,
        ramGb: Int,
        storageGb: Int,
        fallbackPrice: Int
    ): CheckedComputerResult {
        val cleaned = rawJson.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val obj = JSONObject(cleaned)

        val finalBrand = obj.optString("normalizedBrand").trim().ifBlank { fallbackBrand }
        val finalName = obj.optString("normalizedName").trim().ifBlank { fallbackName }
        val finalChip = obj.optString("normalizedChip").trim().ifBlank { fallbackChip }
        val finalGpu = obj.optString("normalizedGraphics").trim().ifBlank { fallbackGpu }
        val single = obj.optInt("singleCoreScore", 1800).coerceIn(0, 15000)
        val multi = obj.optInt("multiCoreScore", single * 3).coerceIn(0, 80000)
        val gpu = obj.optInt("gpuScore", 2200).coerceIn(0, 60000)
        val estPrice = obj.optInt("estimatedPriceInr", fallbackPrice).coerceIn(1000, 350_000_000)
        val aiSummary = obj.optString("aiReviewSummary")
            .ifBlank { "Checked $finalBrand $finalName ($finalChip, $ramGb GB RAM). Compare store links below before buying." }

        val amazonPrice = obj.optInt("amazonPriceInr", estPrice).coerceIn(1000, 350_000_000)
        val flipkartPrice = obj.optInt("flipkartPriceInr", (estPrice * 1.02).toLong().coerceAtMost(350_000_000L).toInt()).coerceIn(1000, 350_000_000)
        val cromaPrice = obj.optInt("cromaPriceInr", (estPrice * 1.04).toLong().coerceAtMost(350_000_000L).toInt()).coerceIn(1000, 350_000_000)
        val officialPrice = obj.optInt("officialStorePriceInr", (estPrice * 1.05).toLong().coerceAtMost(350_000_000L).toInt()).coerceIn(1000, 350_000_000)

        val encodedQuery = Uri.encode("$finalBrand $finalName")
        val officialStoreName = when (finalBrand.lowercase()) {
            "hp" -> "HP World"
            "lenovo" -> "Lenovo.com"
            "dell" -> "Dell Exclusive"
            "apple" -> "Apple Store"
            "asus" -> "ASUS E-Shop"
            "acer" -> "Acer Store"
            "samsung" -> "Samsung India"
            "msi" -> "MSI India"
            else -> "$finalBrand Official Store"
        }
        val officialUrl = when (finalBrand.lowercase()) {
            "hp" -> "https://www.hp.com/in-en/shop/catalogsearch/result/?q=$encodedQuery"
            "lenovo" -> "https://www.lenovo.com/in/en/search?text=$encodedQuery"
            "dell" -> "https://www.dell.com/en-in/search/$encodedQuery"
            "apple" -> "https://www.apple.com/in/search/$encodedQuery"
            "asus" -> "https://www.asus.com/in/searchresult?searchKey=$encodedQuery"
            "acer" -> "https://store.acer.com/en-in/catalogsearch/result/?q=$encodedQuery"
            else -> "https://www.amazon.in/s?k=$encodedQuery"
        }

        val slug = "user-${finalBrand}-${finalName}"
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(48) + "-${(100..999).random()}"

        val mrpSafe = (estPrice * 1.15).toLong().coerceAtMost(390_000_000L).toInt()
        val rawListings = listOf(
            RawRetailerListing(
                laptopId = slug,
                storeName = "Amazon.in",
                priceInr = amazonPrice,
                mrpInr = mrpSafe,
                inStock = true,
                deliveryNote = "Fast Prime Delivery",
                warrantyNote = "1-Yr Official India Warranty",
                url = "https://www.amazon.in/s?k=$encodedQuery"
            ),
            RawRetailerListing(
                laptopId = slug,
                storeName = "Flipkart",
                priceInr = flipkartPrice,
                mrpInr = mrpSafe,
                inStock = true,
                deliveryNote = "Open-Box Inspection Delivery",
                warrantyNote = "1-Yr Official India Warranty",
                url = "https://www.flipkart.com/search?q=$encodedQuery"
            ),
            RawRetailerListing(
                laptopId = slug,
                storeName = "Croma",
                priceInr = cromaPrice,
                mrpInr = mrpSafe,
                inStock = true,
                deliveryNote = "Pickup / Express Delivery",
                warrantyNote = "GST Invoice + Brand Warranty",
                url = "https://www.croma.com/searchB?q=$encodedQuery"
            ),
            RawRetailerListing(
                laptopId = slug,
                storeName = officialStoreName,
                priceInr = officialPrice,
                mrpInr = mrpSafe,
                inStock = true,
                deliveryNote = "Official Direct Dispatch",
                warrantyNote = "Official Manufacturer Warranty",
                url = officialUrl
            )
        )
        val offers: List<StoreOffer> = RetailerAggregator.aggregateOffersByLaptop(rawListings)[slug].orEmpty()

        val report = BenchmarkEngine.evaluateCustomBenchmark(
            computerName = "$finalBrand $finalName",
            singleCore = single,
            multiCore = multi,
            gpuScore = gpu,
            ramGb = ramGb,
            storageGb = storageGb,
            computerAgeYears = 0
        )

        val chipLower = finalChip.lowercase()
        val chipBrand = when {
            "apple" in chipLower || "m1" in chipLower || "m2" in chipLower || "m3" in chipLower || "m4" in chipLower -> ChipBrand.APPLE
            "ryzen" in chipLower || "amd" in chipLower -> ChipBrand.AMD
            "snapdragon" in chipLower -> ChipBrand.QUALCOMM
            else -> ChipBrand.INTEL
        }
        val gpuLower = finalGpu.lowercase()
        val hasDedicatedGpu = "rtx" in gpuLower || "gtx" in gpuLower || "radeon rx" in gpuLower

        val builtLaptop = Laptop(
            id = slug,
            name = finalName,
            brand = finalBrand,
            tagline = aiSummary.take(120),
            category = if (hasDedicatedGpu) LaptopCategory.GAMING_CREATOR else LaptopCategory.ULTRABOOK,
            chipBrand = chipBrand,
            chipModel = finalChip,
            ramGb = ramGb,
            ramType = if (chipBrand == ChipBrand.APPLE) RamType.UNIFIED else if (ramGb >= 16) RamType.DDR5 else RamType.DDR4,
            ramUpgradeable = chipBrand != ChipBrand.APPLE,
            storageGb = storageGb,
            storageType = StorageType.NVME_GEN4,
            storageUpgradeable = chipBrand != ChipBrand.APPLE,
            screenInches = 15.6,
            screenSummary = "15.6\" FHD Display",
            graphicsType = if (hasDedicatedGpu) GraphicsType.DEDICATED else GraphicsType.INTEGRATED,
            graphicsModel = finalGpu,
            batteryHours = if (chipBrand == ChipBrand.APPLE) 15 else 8,
            weightKg = if (hasDedicatedGpu) 2.2 else 1.55,
            os = if (chipBrand == ChipBrand.APPLE) OsType.MACOS else OsType.WINDOWS_11,
            durabilityTier = DurabilityTier.ALUMINUM_UNIBODY,
            durabilityNotes = "Community verified submission · Benchmark score ${report.overallScore}",
            portsSummary = "USB-C, USB-A, HDMI, Audio Jack",
            userRating = 4.5,
            reviewCount = 48,
            mrp = mrpSafe,
            offers = offers,
            releaseYear = 2025,
            companyName = LaptopCompanyDirectory.companyForBrand(finalBrand)
        )

        val storeLinks = offers.map {
            GeneratedStoreLink(
                storeName = it.storeName,
                url = it.url,
                estimatedPriceInr = it.price,
                safetyNote = if (it.isRecommendedTrusted) "${it.storeRating}★ Recommended Trusted" else "${it.storeRating}★ Check seller"
            )
        }

        return CheckedComputerResult(
            catalogLaptopId = slug,
            laptopName = builtLaptop.fullDisplayName,
            brand = finalBrand,
            chipModel = finalChip,
            ramGb = ramGb,
            storageGb = storageGb,
            graphicsModel = finalGpu,
            estimatedPriceInr = builtLaptop.lowestPriceOverall,
            aiReviewSummary = aiSummary,
            report = report,
            storeLinks = storeLinks,
            builtLaptop = builtLaptop
        )
    }

    private fun computeLiveReport(input: CustomBenchmarkInputs): LaptopBenchmarkReport {
        return BenchmarkEngine.evaluateCustomBenchmark(
            computerName = input.computerName.ifBlank { "Your Device" },
            singleCore = input.singleCoreInput.toIntOrNull()?.coerceAtLeast(0) ?: 0,
            multiCore = input.multiCoreInput.toIntOrNull()?.coerceAtLeast(0) ?: 0,
            gpuScore = input.gpuInput.toIntOrNull()?.coerceAtLeast(0) ?: 0,
            ramGb = input.ramGbInput.toIntOrNull()?.coerceIn(1, 256) ?: 8,
            storageGb = input.storageGbInput.toIntOrNull()?.coerceIn(1, 16384) ?: 256,
            computerAgeYears = input.ageYearsInput.toIntOrNull()?.coerceIn(0, 50) ?: 0
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        val full = "${e.message.orEmpty()} ${e.cause?.message.orEmpty()}".lowercase()
        if ("app check" in full || "appcheck" in full || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(full)) {
            return false
        }
        if (e is RequestTimeoutException || e is QuotaExceededException || e is UnknownException) {
            return true
        }
        if (e is ServerException) {
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(full) ||
                TRANSIENT_PHRASES.any { it in full }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    companion object {
        fun rebuildLaptopFromSubmitted(sub: SubmittedLaptop): Laptop {
            val encoded = Uri.encode(sub.laptopName)
            val mrpSafe = (sub.estimatedPriceInr * 1.12).toLong().coerceAtMost(390_000_000L).toInt()
            val offers = listOf(
                RawRetailerListing(
                    laptopId = sub.catalogLaptopId,
                    storeName = "Amazon.in",
                    priceInr = sub.estimatedPriceInr.coerceIn(1000L, 350_000_000L).toInt(),
                    mrpInr = mrpSafe,
                    inStock = true,
                    deliveryNote = "Fast Prime Delivery",
                    warrantyNote = "1-Yr Official India Warranty",
                    url = sub.primaryStoreUrl.ifBlank { "https://www.amazon.in/s?k=$encoded" }
                ),
                RawRetailerListing(
                    laptopId = sub.catalogLaptopId,
                    storeName = "Flipkart",
                    priceInr = (sub.estimatedPriceInr * 1.02).toLong().coerceIn(1000L, 350_000_000L).toInt(),
                    mrpInr = mrpSafe,
                    inStock = true,
                    deliveryNote = "Open-Box Inspection Delivery",
                    warrantyNote = "1-Yr Official India Warranty",
                    url = "https://www.flipkart.com/search?q=$encoded"
                )
            ).let { RetailerAggregator.aggregateOffersByLaptop(it)[sub.catalogLaptopId].orEmpty() }

            val chipLower = sub.chipModel.lowercase()
            val chipBrand = when {
                "m1" in chipLower || "m2" in chipLower || "m3" in chipLower || "m4" in chipLower || "apple" in chipLower -> ChipBrand.APPLE
                "ryzen" in chipLower || "amd" in chipLower -> ChipBrand.AMD
                "snapdragon" in chipLower -> ChipBrand.QUALCOMM
                else -> ChipBrand.INTEL
            }
            return Laptop(
                id = sub.catalogLaptopId,
                name = sub.laptopName,
                brand = sub.brand,
                tagline = sub.aiReviewSummary.take(120),
                category = LaptopCategory.ULTRABOOK,
                chipBrand = chipBrand,
                chipModel = sub.chipModel,
                ramGb = sub.ramGb.toInt().coerceIn(2, 256),
                ramType = if (chipBrand == ChipBrand.APPLE) RamType.UNIFIED else RamType.DDR5,
                ramUpgradeable = chipBrand != ChipBrand.APPLE,
                storageGb = sub.storageGb.toInt().coerceIn(64, 16384),
                storageType = StorageType.NVME_GEN4,
                storageUpgradeable = chipBrand != ChipBrand.APPLE,
                screenInches = 15.6,
                screenSummary = "15.6\" FHD Display",
                graphicsType = GraphicsType.INTEGRATED,
                graphicsModel = "Standard Graphics",
                batteryHours = 8,
                weightKg = 1.6,
                os = if (chipBrand == ChipBrand.APPLE) OsType.MACOS else OsType.WINDOWS_11,
                durabilityTier = DurabilityTier.ALUMINUM_UNIBODY,
                durabilityNotes = sub.upgradeVerdictText,
                portsSummary = "USB-C, USB-A, HDMI",
                userRating = 4.5,
                reviewCount = 32,
                mrp = mrpSafe,
                offers = offers,
                releaseYear = 2025,
                companyName = LaptopCompanyDirectory.companyForBrand(sub.brand)
            )
        }
    }
}
