package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG_UPGRADE_PLANNER = "AppUpgradePlannerVM"
private const val PLANNER_PRIMARY_TIMEOUT_MS = 25_000L
private const val PLANNER_FALLBACK_TIMEOUT_MS = 35_000L

private val PLANNER_TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val PLANNER_NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val PLANNER_TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class AppUpgradePlanResult(
    val userIdea: String,
    val realComputerConfirmed: Boolean,
    val realComputerName: String,
    val manufacturer: String,
    val verificationNote: String,
    val nextDayPlan: String,
    val savedUpgradeId: String? = null
)

sealed interface AppUpgradePlannerUiState {
    data object Idle : AppUpgradePlannerUiState
    data class Generating(val statusText: String) : AppUpgradePlannerUiState
    data class Ready(val result: AppUpgradePlanResult) : AppUpgradePlannerUiState
    data class Error(val message: String) : AppUpgradePlannerUiState
}

class AppUpgradePlannerViewModel(application: Application) : AndroidViewModel(application) {

    private val _plannerState = MutableStateFlow<AppUpgradePlannerUiState>(AppUpgradePlannerUiState.Idle)
    val plannerState: StateFlow<AppUpgradePlannerUiState> = _plannerState.asStateFlow()

    private val upgradePlanSchema = Schema.obj(
        properties = mapOf(
            "isRealComputer" to Schema.boolean(
                description = "True ONLY if the user's upgrade request mentions a real, factually existing computer model (laptop, desktop, or vintage machine like Dell OptiPlex or Dell 316LT). False if made-up, fictional, or unclear."
            ),
            "realComputerName" to Schema.string(
                description = "Exact verified real computer model name (or 'Unverified Model' if isRealComputer is false)."
            ),
            "manufacturer" to Schema.string(
                description = "Real computer manufacturer e.g. Dell, HP, Lenovo, Apple, ASUS, Acer, Sony, Samsung, Microsoft."
            ),
            "verificationNote" to Schema.string(
                description = "Plain-English verification confirming whether this is a real computer, its processor class vs Celeron (1 = Celeron baseline, 0 = below Celeron -> lose & upgrade), and honest reality check."
            ),
            "nextDayPlan" to Schema.string(
                description = "Concise, ready-to-paste Next-Day Upgrade Plan the user can tell LaptopScout tomorrow (max 600 chars) to implement this real-computer upgrade cleanly."
            )
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                responseMimeType = "application/json"
                responseSchema = upgradePlanSchema
                maxOutputTokens = 2048
            },
            systemInstruction = content {
                text(
                    "You are LaptopScout's App Upgrade Planner powered by Gemini. The user wants to upgrade the LaptopScout app and will check back tomorrow ('tell me the next day'). STRICT RULE: Every upgrade plan MUST be about a REAL, factually existing computer (e.g. Dell OptiPlex 7020, Dell 316LT 1989, ThinkPad X1 Carbon, MacBook Air M4, HP Pavilion 15, Intel Celeron N4500 laptop). If the computer mentioned is fake/fictional or no real computer was named, set isRealComputer = false and explain gently what real computer to type instead. Remember our benchmark floor rule: Celeron = 1 (weakest chip sold today); anything lower scores 0 (lose + upgrade)."
                )
            }
        )

    private val primaryModel by lazy { createModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
    private val fallbackModel by lazy { createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }

    fun evaluateUpgradeIdea(rawIdea: String) {
        val cleanIdea = rawIdea.trim().take(500)
        if (cleanIdea.length < 4) {
            _plannerState.value = AppUpgradePlannerUiState.Error(
                "Please type what you want to upgrade in the app (including a real computer name)."
            )
            return
        }

        val prompt = """
            User's App Upgrade Request:
            "$cleanIdea"

            1. Check if this mentions or targets a REAL, factually existing computer (laptop, desktop, or classic PC like Dell OptiPlex or Dell 316LT). Reject made-up computers.
            2. Write a clear verificationNote (include how its chip compares to Celeron = 1 vs below Celeron = 0 if relevant).
            3. Write a concise nextDayPlan that the user can paste or tell the assistant tomorrow to upgrade the app cleanly.
        """.trimIndent()

        viewModelScope.launch {
            _plannerState.value = AppUpgradePlannerUiState.Generating(
                "Sending upgrade idea to Gemini & checking real computer..."
            )
            try {
                val rawJson = runWithFallback(primaryModel, fallbackModel) { model ->
                    val sb = StringBuilder()
                    try {
                        model.generateContentStream(prompt).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) {
                                sb.append(delta)
                                _plannerState.value = AppUpgradePlannerUiState.Generating(
                                    "Preparing your Next-Day App Upgrade Plan..."
                                )
                            }
                        }
                        val streamed = sb.toString()
                        if (streamed.isNotBlank()) streamed else model.generateContent(prompt).text.orEmpty()
                    } catch (e: UnknownException) {
                        val fullMsg = "${e.message.orEmpty()} ${e.cause?.message.orEmpty()}".lowercase()
                        if ("app check" in fullMsg || "appcheck" in fullMsg || PLANNER_NON_TRANSIENT_HTTP_REGEX.containsMatchIn(fullMsg)) {
                            throw e
                        }
                        currentCoroutineContext().ensureActive()
                        Log.w(TAG_UPGRADE_PLANNER, "Stream hit UnknownException; retrying unary generateContent", e)
                        model.generateContent(prompt).text.orEmpty()
                    }
                }

                if (rawJson.isBlank()) {
                    _plannerState.value = AppUpgradePlannerUiState.Error(
                        "Gemini returned an empty response. Please try again."
                    )
                    return@launch
                }

                val parsed = parsePlannerJson(cleanIdea, rawJson)
                _plannerState.value = AppUpgradePlannerUiState.Ready(parsed)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG_UPGRADE_PLANNER, "Gemini upgrade plan timed out", e)
                _plannerState.value = AppUpgradePlannerUiState.Error(
                    "Gemini timed out preparing your upgrade plan. Please tap Retry."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG_UPGRADE_PLANNER, "Gemini upgrade plan failed", e)
                _plannerState.value = AppUpgradePlannerUiState.Error(
                    e.localizedMessage ?: "Failed to check upgrade idea with Gemini."
                )
            }
        }
    }

    fun markSavedToAccount(upgradeId: String) {
        val cur = (_plannerState.value as? AppUpgradePlannerUiState.Ready)?.result ?: return
        _plannerState.value = AppUpgradePlannerUiState.Ready(cur.copy(savedUpgradeId = upgradeId))
    }

    fun reset() {
        _plannerState.value = AppUpgradePlannerUiState.Idle
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        val full = "${e.message.orEmpty()} ${e.cause?.message.orEmpty()}".lowercase()
        if ("app check" in full || "appcheck" in full || PLANNER_NON_TRANSIENT_HTTP_REGEX.containsMatchIn(full)) {
            return false
        }
        if (e is RequestTimeoutException || e is QuotaExceededException || e is UnknownException) {
            return true
        }
        if (e is ServerException) {
            return PLANNER_TRANSIENT_HTTP_REGEX.containsMatchIn(full) ||
                PLANNER_TRANSIENT_PHRASES.any { it in full }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PLANNER_PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG_UPGRADE_PLANNER, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG_UPGRADE_PLANNER, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(PLANNER_FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    companion object {
        private fun extractBooleanField(json: String, field: String): Boolean? {
            val regex = Regex(""""$field"\s*:\s*(true|false)""", RegexOption.IGNORE_CASE)
            return regex.find(json)?.groupValues?.getOrNull(1)?.lowercase()?.toBooleanStrictOrNull()
        }

        private fun extractStringField(json: String, field: String): String? {
            val regex = Regex(""""$field"\s*:\s*"((?:\\.|[^"\\])*)"""")
            val raw = regex.find(json)?.groupValues?.getOrNull(1) ?: return null
            return raw
                .replace("\\\"", "\"")
                .replace("\\n", " ")
                .replace("\\\\", "\\")
                .trim()
        }

        fun parsePlannerJson(userIdea: String, rawJson: String): AppUpgradePlanResult {
            val cleaned = rawJson.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val isReal = extractBooleanField(cleaned, "isRealComputer") ?: false
            val computerName = extractStringField(cleaned, "realComputerName").orEmpty()
                .ifBlank { if (isReal) "Verified Computer" else "Unverified Model" }
                .take(160)
            val manufacturer = extractStringField(cleaned, "manufacturer").orEmpty()
                .ifBlank { if (isReal) "PC Manufacturer" else "Unknown" }
                .take(80)
            val verificationNote = extractStringField(cleaned, "verificationNote").orEmpty()
                .ifBlank {
                    if (isReal) {
                        "Verified $manufacturer $computerName as a real computer."
                    } else {
                        "Could not confirm a real computer in your request. Please name a real laptop or desktop model."
                    }
                }
                .take(500)
            val nextDayPlan = extractStringField(cleaned, "nextDayPlan").orEmpty()
                .ifBlank {
                    if (isReal) {
                        "Tomorrow's Upgrade: Add & verify $manufacturer $computerName with trusted Indian store pricing and benchmark scoring."
                    } else {
                        "Please update your request tomorrow with a real computer model name (e.g. Dell OptiPlex 7020 or HP Pavilion 15)."
                    }
                }
                .take(800)

            return AppUpgradePlanResult(
                userIdea = userIdea.take(500),
                realComputerConfirmed = isReal,
                realComputerName = computerName,
                manufacturer = manufacturer,
                verificationNote = verificationNote,
                nextDayPlan = nextDayPlan
            )
        }
    }
}
