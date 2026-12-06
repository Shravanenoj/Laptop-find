package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LaptopCatalogRepository
import com.example.model.ChipBrand
import com.example.model.DisplayPanelFilter
import com.example.model.GraphicsType
import com.example.model.Laptop
import com.example.model.LaptopFormFactorFilter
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

private const val TAG = "AiAdvisorViewModel"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

enum class AdvisorBudgetChoice(val label: String, val minInr: Int, val maxInr: Int) {
    UNDER_40K("Under ₹40k", 11990, 42000),
    RANGE_40K_70K("₹40k – ₹70k", 38000, 72000),
    RANGE_70K_110K("₹70k – ₹1.1L", 68000, 115000),
    RANGE_110K_180K("₹1.1L – ₹1.8L", 105000, 185000),
    ABOVE_180K("₹1.8L+ Pro", 170000, 499990)
}

enum class AdvisorUseChoice(val label: String, val guidance: String) {
    SCHOOL_COLLEGE("School & College", "Everyday notes, classes, Chrome, Office, video calls & battery reliability"),
    CODING_OFFICE("Coding & Office", "16GB+ RAM, great keyboard, crisp matte/IPS display, strong CPU & upgradeability"),
    GAMING_3D("Gaming & 3D", "Dedicated NVIDIA RTX GPU, high refresh display & good cooling"),
    VIDEO_CREATOR("Editing & Creator", "Color-accurate OLED/100% sRGB/DCI-P3 screen, fast SSD & strong GPU/CPU")
}

enum class AdvisorPortabilityChoice(val label: String, val guidance: String) {
    ULTRA_PORTABLE("Light & All-Day Battery", "Under ~1.5 kg and 10+ hours unplugged battery"),
    BALANCED("Balanced Everyday", "Good balance of screen size, battery and price"),
    MAX_POWER("Max Power (Plugged-in OK)", "Prioritize raw performance & thermals even if heavier")
}

enum class AdvisorExtraChoice(val label: String, val guidance: String) {
    NO_PREFERENCE("No Extra Requirement", "Pick best honest value overall"),
    UPGRADEABLE_LONGEVITY("Upgradeable RAM & SSD", "Long-term repairability to avoid overpaying later"),
    OLED_VIVID("OLED / Bright Screen", "OLED or Mini-LED panel with rich contrast"),
    TOUCH_CONVERTIBLE("2-in-1 Touchscreen", "Convertible hinge / stylus / touch support")
}

data class AiAdvisorPreferences(
    val budget: AdvisorBudgetChoice = AdvisorBudgetChoice.RANGE_40K_70K,
    val useCase: AdvisorUseChoice = AdvisorUseChoice.CODING_OFFICE,
    val portability: AdvisorPortabilityChoice = AdvisorPortabilityChoice.BALANCED,
    val extra: AdvisorExtraChoice = AdvisorExtraChoice.NO_PREFERENCE,
    val customNote: String = ""
)

data class AiLaptopMatch(
    val laptop: Laptop,
    val simpleExplanation: String,
    val trustedStoreTip: String
)

data class AdvisorFollowUpMessage(
    val isUser: Boolean,
    val text: String
)

sealed interface AiAdvisorUiState {
    data object Idle : AiAdvisorUiState
    data object Loading : AiAdvisorUiState
    data class Streaming(val statusText: String) : AiAdvisorUiState
    data class Success(
        val summary: String,
        val matches: List<AiLaptopMatch>,
        val candidatePoolCount: Int,
        val followUps: List<AdvisorFollowUpMessage> = emptyList(),
        val isSendingFollowUp: Boolean = false
    ) : AiAdvisorUiState
    data class Error(val message: String) : AiAdvisorUiState
}

class AiAdvisorViewModel(application: Application) : AndroidViewModel(application) {

    private val _preferences = MutableStateFlow(AiAdvisorPreferences())
    val preferences: StateFlow<AiAdvisorPreferences> = _preferences.asStateFlow()

    private val _uiState = MutableStateFlow<AiAdvisorUiState>(AiAdvisorUiState.Idle)
    val uiState: StateFlow<AiAdvisorUiState> = _uiState.asStateFlow()

    private val recommendationSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(
                description = "Friendly 1-2 sentence plain-English advice answering why these 3 Indian laptops fit."
            ),
            "recommendations" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "laptopId" to Schema.string(
                            description = "Exact id of the laptop from the provided candidate list."
                        ),
                        "simpleExplanation" to Schema.string(
                            description = "2 short plain-English sentences explaining why this laptop fits without confusing model-code jargon."
                        ),
                        "trustedStoreTip" to Schema.string(
                            description = "Which 4.5-star+ Recommended Trusted Store has the best deal and warranty assurance."
                        )
                    )
                ),
                description = "Exactly 3 best matching laptops ordered #1 best pick first."
            )
        )
    )

    private val systemPromptText = """
        You are LaptopScout India's friendly, honest laptop buyer advisor.
        Everyday Indian buyers find CPU/GPU model numbers confusing. Explain clearly in plain language.
        Rules:
        - NEVER invent laptop IDs, specs, or prices. ONLY choose laptopId values verbatim from the CANDIDATES list provided.
        - Prefer laptops in stock at 4.5+ star Recommended Trusted Stores (Official Brand Stores, Croma, Reliance Digital, Vijay Sales, Amazon.in, Flipkart, MDComputers, PrimeABGB).
        - Warn against inflated MRPs and unverified third-party sellers when relevant.
        - Pick the TOP 3 distinct laptops that match the buyer's ₹ budget, primary use, battery/weight preference, and extra wishes.
    """.trimIndent()

    private fun createStructuredModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                responseMimeType = "application/json"
                responseSchema = recommendationSchema
                maxOutputTokens = 4096
            },
            systemInstruction = content { text(systemPromptText) }
        )

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                maxOutputTokens = 1024
            },
            systemInstruction = content {
                text(
                    "You are LaptopScout India's honest laptop assistant. Keep replies concise (3-5 crisp sentences), jargon-free, focused on INR value, battery life, repairability, and buying safely from 4.5-star+ Recommended Trusted Stores."
                )
            }
        )

    // gemini-4-hydrogen defaults to HIGH thinking and rejects MINIMAL (HTTP 400); LOW minimizes latency safely.
    private val primaryStructuredModel by lazy {
        createStructuredModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackStructuredModel by lazy {
        createStructuredModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primaryChatModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    fun selectBudget(choice: AdvisorBudgetChoice) {
        _preferences.update { it.copy(budget = choice) }
    }

    fun selectUseCase(choice: AdvisorUseChoice) {
        _preferences.update { it.copy(useCase = choice) }
    }

    fun selectPortability(choice: AdvisorPortabilityChoice) {
        _preferences.update { it.copy(portability = choice) }
    }

    fun selectExtra(choice: AdvisorExtraChoice) {
        _preferences.update { it.copy(extra = choice) }
    }

    fun updateCustomNote(note: String) {
        _preferences.update { it.copy(customNote = note) }
    }

    fun resetAdvisor() {
        _uiState.value = AiAdvisorUiState.Idle
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        val fullDetail = "${e.message.orEmpty()} ${e.cause?.message.orEmpty()}".lowercase()
        if ("app check" in fullDetail || "appcheck" in fullDetail || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(fullDetail)) {
            return false
        }
        if (e is RequestTimeoutException || e is QuotaExceededException || e is UnknownException) {
            return true
        }
        if (e is ServerException) {
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(fullDetail) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in fullDetail }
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
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun selectCandidatePool(prefs: AiAdvisorPreferences): List<Laptop> {
        LaptopCatalogRepository.init(getApplication())
        val all = LaptopCatalogRepository.allLaptops
        val inStockBudget = all.filter { laptop ->
            laptop.hasAnyInStock &&
                laptop.lowestPriceOverall in prefs.budget.minInr..prefs.budget.maxInr
        }
        val pool = if (inStockBudget.size >= 6) {
            inStockBudget
        } else {
            all.filter { it.hasAnyInStock && it.lowestPriceOverall <= (prefs.budget.maxInr * 1.15).toInt() }
                .ifEmpty { all.filter { it.hasAnyInStock } }
        }

        val scored = pool.sortedByDescending { laptop ->
            var score = 0.0
            score += laptop.userRating * 10.0
            if (laptop.hasRecommendedTrustedInStock) score += 25.0
            when (prefs.useCase) {
                AdvisorUseChoice.SCHOOL_COLLEGE -> {
                    if (laptop.batteryHours >= 8) score += 18.0
                    if (laptop.weightKg <= 1.65) score += 12.0
                }
                AdvisorUseChoice.CODING_OFFICE -> {
                    if (laptop.ramGb >= 16) score += 24.0
                    if (laptop.ramUpgradeable) score += 14.0
                    if (laptop.backlitKeyboard) score += 6.0
                }
                AdvisorUseChoice.GAMING_3D -> {
                    if (laptop.graphicsType == GraphicsType.DEDICATED) score += 45.0
                    if (laptop.refreshRateHz >= 120) score += 15.0
                }
                AdvisorUseChoice.VIDEO_CREATOR -> {
                    if (laptop.displayPanel == DisplayPanelFilter.OLED_MINI_LED) score += 22.0
                    if (laptop.graphicsType == GraphicsType.DEDICATED || laptop.chipBrand == ChipBrand.APPLE) score += 25.0
                    if (laptop.ramGb >= 16) score += 15.0
                }
            }
            when (prefs.portability) {
                AdvisorPortabilityChoice.ULTRA_PORTABLE -> {
                    if (laptop.weightKg <= 1.4) score += 25.0
                    if (laptop.batteryHours >= 10) score += 20.0
                }
                AdvisorPortabilityChoice.BALANCED -> {
                    if (laptop.weightKg <= 1.85) score += 10.0
                }
                AdvisorPortabilityChoice.MAX_POWER -> {
                    if (laptop.graphicsType == GraphicsType.DEDICATED || laptop.ramGb >= 24) score += 15.0
                }
            }
            when (prefs.extra) {
                AdvisorExtraChoice.UPGRADEABLE_LONGEVITY -> {
                    if (laptop.ramUpgradeable) score += 18.0
                    if (laptop.storageUpgradeable) score += 10.0
                }
                AdvisorExtraChoice.OLED_VIVID -> {
                    if (laptop.displayPanel == DisplayPanelFilter.OLED_MINI_LED) score += 30.0
                }
                AdvisorExtraChoice.TOUCH_CONVERTIBLE -> {
                    if (laptop.touchscreen) score += 25.0
                    if (laptop.formFactor == LaptopFormFactorFilter.TWO_IN_ONE) score += 18.0
                }
                AdvisorExtraChoice.NO_PREFERENCE -> Unit
            }
            score
        }

        return scored.take(18)
    }

    fun findTop3Laptops() {
        val prefs = _preferences.value
        val candidates = selectCandidatePool(prefs)
        val candidatesById = candidates.associateBy { it.id }

        val candidateLines = candidates.joinToString("\n") { laptop ->
            val best = laptop.bestInStockOffer
            val trustedText = if (best?.isRecommendedTrusted == true) {
                "${best.storeName} (${best.storeRating}★ Recommended Trusted)"
            } else {
                best?.storeName ?: "Check stores"
            }
            "- id=${laptop.id} | name=${laptop.fullDisplayName} | price=₹${laptop.lowestPriceOverall} | store=$trustedText | cpu=${laptop.chipModel} | ram=${laptop.ramGb}GB ${laptop.ramType.label} (upgradeable=${laptop.ramUpgradeable}) | ssd=${laptop.formattedStorage} | display=${laptop.screenSummary} | gpu=${laptop.graphicsModel} | battery=${laptop.batteryHours}h | weight=${laptop.weightKg}kg | rating=${laptop.userRating}★ (${laptop.reviewCount} reviews) | year=${laptop.releaseYear}"
        }

        val prompt = """
            Buyer Answers:
            1) Budget in India: ${prefs.budget.label} (₹${prefs.budget.minInr} to ₹${prefs.budget.maxInr})
            2) Main Use: ${prefs.useCase.label} (${prefs.useCase.guidance})
            3) Battery & Weight: ${prefs.portability.label} (${prefs.portability.guidance})
            4) Extra Preference: ${prefs.extra.label} (${prefs.extra.guidance})
            5) Extra Buyer Note: ${prefs.customNote.ifBlank { "None" }}

            CANDIDATES FROM laptops.json (${candidates.size} verified matches out of ${LaptopCatalogRepository.allLaptops.size} total Indian SKUs):
            $candidateLines

            Return JSON choosing the TOP 3 laptops from CANDIDATES with clear plain-English explanations and the best 4.5★+ Recommended Trusted Store tip for each.
        """.trimIndent()

        viewModelScope.launch {
            _uiState.value = AiAdvisorUiState.Loading
            try {
                val rawJson = runWithFallback(primaryStructuredModel, fallbackStructuredModel) { model ->
                    val sb = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            sb.append(delta)
                            _uiState.value = AiAdvisorUiState.Streaming(
                                "Scanning ${LaptopCatalogRepository.allLaptops.size} laptops & picking your top 3..."
                            )
                        }
                    }
                    sb.toString()
                }

                if (rawJson.isBlank()) {
                    _uiState.value = AiAdvisorUiState.Error("Gemini returned an empty response. Please try again.")
                    return@launch
                }

                val parsed = parseStructuredRecommendations(rawJson, candidatesById)
                if (parsed.second.isEmpty()) {
                    _uiState.value = AiAdvisorUiState.Error("Could not match structured laptop picks. Please try again.")
                } else {
                    _uiState.value = AiAdvisorUiState.Success(
                        summary = parsed.first,
                        matches = parsed.second,
                        candidatePoolCount = LaptopCatalogRepository.allLaptops.size
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI recommendation timed out after fallback", e)
                _uiState.value = AiAdvisorUiState.Error(
                    "AI Advisor timed out reaching Gemini. Please check your connection and tap Retry."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI recommendation failed", e)
                _uiState.value = AiAdvisorUiState.Error(
                    e.localizedMessage ?: "Failed to fetch AI recommendations."
                )
            }
        }
    }

    fun askFollowUpQuestion(question: String) {
        val trimmed = question.trim()
        val currentState = _uiState.value as? AiAdvisorUiState.Success ?: return
        if (trimmed.isEmpty() || currentState.isSendingFollowUp) return

        val updatedHistory = currentState.followUps + AdvisorFollowUpMessage(isUser = true, text = trimmed)
        _uiState.value = currentState.copy(followUps = updatedHistory, isSendingFollowUp = true)

        val matchesSummary = currentState.matches.mapIndexed { idx, m ->
            "${idx + 1}. ${m.laptop.fullDisplayName} (₹${m.laptop.lowestPriceOverall}, ${m.laptop.chipModel}, ${m.laptop.ramGb}GB RAM, ${m.laptop.graphicsModel}, ${m.laptop.batteryHours}h battery, best at ${m.laptop.bestInStockOffer?.storeName ?: "check stores"})"
        }.joinToString("\n")

        val prompt = """
            The user is asking a follow-up question about these 3 recommended Indian laptops:
            $matchesSummary

            Previous follow-up Q&A:
            ${updatedHistory.dropLast(1).joinToString("\n") { (if (it.isUser) "Buyer: " else "Advisor: ") + it.text }}

            Buyer's new question: $trimmed
        """.trimIndent()

        viewModelScope.launch {
            try {
                val reply = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                    val sb = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            sb.append(delta)
                        }
                    }
                    sb.toString().trim()
                }

                val latest = _uiState.value as? AiAdvisorUiState.Success ?: return@launch
                if (reply.isNotBlank()) {
                    _uiState.value = latest.copy(
                        followUps = latest.followUps + AdvisorFollowUpMessage(isUser = false, text = reply),
                        isSendingFollowUp = false
                    )
                } else {
                    _uiState.value = latest.copy(
                        followUps = latest.followUps + AdvisorFollowUpMessage(
                            isUser = false,
                            text = "Gemini returned an empty reply. Please ask again."
                        ),
                        isSendingFollowUp = false
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI follow-up timed out", e)
                val latest = _uiState.value as? AiAdvisorUiState.Success ?: return@launch
                _uiState.value = latest.copy(
                    followUps = latest.followUps + AdvisorFollowUpMessage(
                        isUser = false,
                        text = "Follow-up timed out: please try again."
                    ),
                    isSendingFollowUp = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI follow-up failed", e)
                val latest = _uiState.value as? AiAdvisorUiState.Success ?: return@launch
                _uiState.value = latest.copy(
                    followUps = latest.followUps + AdvisorFollowUpMessage(
                        isUser = false,
                        text = "Error: ${e.localizedMessage ?: "Could not reach Gemini."}"
                    ),
                    isSendingFollowUp = false
                )
            }
        }
    }

    private fun parseStructuredRecommendations(
        rawJson: String,
        candidatesById: Map<String, Laptop>
    ): Pair<String, List<AiLaptopMatch>> {
        val cleaned = rawJson
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val root = JSONObject(cleaned)
        val summary = root.optString("summary", "Here are the 3 clearest laptop matches for your budget and needs.")
        val arr = root.optJSONArray("recommendations")
        val result = mutableListOf<AiLaptopMatch>()
        val usedIds = mutableSetOf<String>()

        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("laptopId").trim()
                val laptop = candidatesById[id] ?: LaptopCatalogRepository.getLaptopById(id) ?: continue
                if (laptop.id in usedIds) continue
                usedIds.add(laptop.id)

                val bestOffer = laptop.bestInStockOffer
                val defaultTip = if (bestOffer != null) {
                    "Best at ${bestOffer.storeName} (${bestOffer.storeRating}★ ${if (bestOffer.isRecommendedTrusted) "Recommended Trusted Store" else ""}) — genuine GST invoice & official warranty."
                } else {
                    "Check Trusted 4.5★+ stores for restock before ordering."
                }

                result += AiLaptopMatch(
                    laptop = laptop,
                    simpleExplanation = obj.optString("simpleExplanation").ifBlank { laptop.tagline },
                    trustedStoreTip = obj.optString("trustedStoreTip").ifBlank { defaultTip }
                )
            }
        }
        return summary to result.take(3)
    }
}
