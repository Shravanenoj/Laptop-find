package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.Laptop
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import kotlin.math.roundToInt

private const val TAG = "ThumbGeminiVerify"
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
private val NON_TRANSIENT_AUTH_PHRASES = listOf(
    "app check",
    "appcheck",
    "attestation",
    "api key",
    "apikey",
    "permission",
    "unauthorized",
    "unauthenticated"
)

sealed interface ThumbnailVerificationOutcome {
    data class Approved(val reason: String, val confidence: Int) : ThumbnailVerificationOutcome
    data class Rejected(val reason: String) : ThumbnailVerificationOutcome
    data class ServiceError(val message: String, val isAuthOrConfigFailure: Boolean = false) : ThumbnailVerificationOutcome
}

internal class ThumbnailGeminiVerifier {

    private val verifySemaphore = Semaphore(1)

    private val verificationSchema = Schema.obj(
        properties = mapOf(
            "isLaptop" to Schema.boolean(
                description = "True ONLY if the main object in the photo is a laptop computer, notebook, 2-in-1 convertible laptop, Chromebook, or MacBook."
            ),
            "detectedBrand" to Schema.string(
                description = "The actual laptop brand/model line visible in the photo (e.g. 'Apple MacBook Neo', 'Apple MacBook Air', 'HP', 'Lenovo', 'Dell', 'Acer', 'ASUS', 'Ultimus', or 'Unknown')."
            ),
            "isMacBookOrWrongBrandMismatch" to Schema.boolean(
                description = "True if the photo shows an Apple MacBook (MacBook Neo, MacBook Air, MacBook Pro, Apple logo, macOS desktop/Dock/Safari/notch) or a clearly different brand/flagship when the target laptop is NOT that brand."
            ),
            "matchesProductIdentity" to Schema.boolean(
                description = "True ONLY if the visible laptop plausibly matches the target brand, style, and price tier — and NOT an Apple MacBook/MacBook Neo on a Windows/Chromebook listing, NOT another brand's chassis/logo, and NOT an accessory."
            ),
            "isCleanProductPhoto" to Schema.boolean(
                description = "True if this is an authentic product photo of the laptop, NOT a promotional sale banner, store logo, QR code, discount poster, or blank/broken graphic."
            ),
            "confidenceScore" to Schema.integer(
                description = "Confidence from 0 to 100 that this image accurately represents the exact target laptop (give 0 if it is a MacBook/wrong brand)."
            ),
            "reason" to Schema.string(
                description = "Short 1-sentence visual description of what is shown in the image."
            )
        )
    )

    private val accessoryVerificationSchema = Schema.obj(
        properties = mapOf(
            "isMatchingAccessory" to Schema.boolean(
                description = "True ONLY if the main object is the target laptop accessory type (mouse, keyboard, sticker/decal, mousepad, stand, light bar, warranty badge, USB hub, charger, bag/sleeve, headset/webcam, SSD/RAM, monitor, or novelty gear)."
            ),
            "detectedItemType" to Schema.string(
                description = "Short label of what the photo actually shows (e.g. 'wireless mouse', 'mechanical keyboard', 'laptop sticker', 'laptop computer', 'banner')."
            ),
            "matchesProductIdentity" to Schema.boolean(
                description = "True ONLY if the accessory plausibly matches the target accessory name, category, and brand — NOT a full laptop or unrelated gadget."
            ),
            "isCleanProductPhoto" to Schema.boolean(
                description = "True if this is an authentic product photo, NOT a promo poster, blurry placeholder, icon, QR code, or broken image."
            ),
            "confidenceScore" to Schema.integer(
                description = "Confidence 0..100 that this image accurately shows the target accessory."
            ),
            "reason" to Schema.string(
                description = "Short 1-sentence description of what is visible in the photo."
            )
        )
    )

    private val systemPrompt = """
        You are an image security auditor for an Indian laptop comparison app.
        Your job is to protect buyers from misleading or scammy store thumbnails.
        Inspect the provided image strictly:
        - Approve ONLY if it clearly shows a real laptop computer matching the target brand, model tier, and realistic price class.
        - CRITICAL ANTI-SCAM CHECK: Search results for cheap ₹10,000–₹35,000 Windows/Chromebook laptops (e.g., Ultimus, AXL, Acer, HP, Lenovo) often mistakenly pull photos of the ₹70,000 Apple MacBook Neo, MacBook Air, or MacBook Pro (Apple logo, pastel/aluminum Apple chassis, macOS Dock/menu bar/Safari icons, Mac keyboard layout, or Apple notch). If the target brand is NOT Apple and the photo shows ANY Apple MacBook / MacBook Neo / macOS screen, set isMacBookOrWrongBrandMismatch=true, matchesProductIdentity=false, confidenceScore=0.
        - REJECT store promo banners, sale posters, company logos, icons, laptop bags/sleeves, chargers/adapters, mice, keyboards alone, desktop monitors, smartphones, tablets without attached keyboard, or clearly wrong product brands/flagships.
    """.trimIndent()

    private val accessorySystemPrompt = """
        You are a visual product verifier for an Indian laptop accessories catalog.
        Inspect the provided image strictly:
        - Approve ONLY if it clearly shows the target accessory category and product (mouse, keyboard, sticker/micro sticker, mousepad/desk mat, stand/cooler, light bar, warranty card/plan, USB-C dock/cable, charger/power bank, bag/sleeve, audio/webcam, SSD/RAM upgrade, monitor/care kit, or novelty desk item).
        - REJECT full laptops unless the category is laptop warranty/care or clearly meant as accessory context, and REJECT mismatched categories (e.g., showing a mouse for a keyboard, or showing a MacBook for a sticker).
        - REJECT store promo posters, blank icons, logos alone, selfies, or unrelated images.
    """.trimIndent()

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema = verificationSchema,
        sysPrompt: String = systemPrompt
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
            },
            systemInstruction = content { text(sysPrompt) }
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW, verificationSchema, systemPrompt)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, verificationSchema, systemPrompt)
    }

    private val primaryAccessoryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW, accessoryVerificationSchema, accessorySystemPrompt)
    }

    private val fallbackAccessoryModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, accessoryVerificationSchema, accessorySystemPrompt)
    }

    suspend fun verifyCandidateBitmap(
        bitmap: Bitmap,
        laptop: Laptop,
        sourceName: String
    ): ThumbnailVerificationOutcome {
        val scaledBitmap = scaleBitmapForVerification(bitmap)
        val shouldRecycleScaled = scaledBitmap !== bitmap

        val isAppleTarget = laptop.brand.equals("Apple", ignoreCase = true) ||
            laptop.brand.equals("Caviar", ignoreCase = true)
        val antiMacBookWarning = if (!isAppleTarget) {
            "4. CRITICAL: Target brand is ${laptop.brand} (₹${laptop.lowestPriceOverall}), NOT Apple. If the photo shows a MacBook Neo, MacBook Air, MacBook Pro, Apple logo, or macOS UI, you MUST reject it (isMacBookOrWrongBrandMismatch=true, matchesProductIdentity=false, confidenceScore=0)."
        } else {
            "4. Confirm it genuinely depicts an Apple MacBook matching ${laptop.fullDisplayName}."
        }

        val prompt = """
            Target Laptop: ${laptop.fullDisplayName}
            Manufacturer: ${laptop.brand} (${laptop.companyName})
            Target Price: ₹${laptop.lowestPriceOverall}
            Form Factor: ${laptop.formFactor.label} (${laptop.screenInches}" screen)
            Fetched From: $sourceName

            Check this image carefully:
            1. Is the primary subject actually a laptop?
            2. Is it a genuine laptop product photo (not a banner, accessory, phone, bag, or logo)?
            3. Does it realistically match ${laptop.fullDisplayName} at ₹${laptop.lowestPriceOverall}?
            $antiMacBookWarning
        """.trimIndent()

        val input = content {
            image(scaledBitmap)
            text(prompt)
        }

        return try {
            verifySemaphore.withPermit {
                val rawJson = runWithFallback(primaryModel, fallbackModel) { model ->
                    executeInference(model, input)
                }
                parseVerificationJson(rawJson, targetBrand = laptop.brand)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini thumbnail check timed out for ${laptop.id}", e)
            ThumbnailVerificationOutcome.ServiceError("Gemini image check timed out.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val detail = describeException(e)
            val isAuthFailure = isNonTransientAuthOrConfigError(e)
            Log.e(TAG, "Gemini thumbnail verification error for ${laptop.id}: $detail", e)
            ThumbnailVerificationOutcome.ServiceError(
                message = detail,
                isAuthOrConfigFailure = isAuthFailure
            )
        } finally {
            if (shouldRecycleScaled && !scaledBitmap.isRecycled) {
                scaledBitmap.recycle()
            }
        }
    }

    suspend fun verifyAccessoryCandidateBitmap(
        bitmap: Bitmap,
        accessory: com.example.model.Accessory,
        sourceName: String
    ): ThumbnailVerificationOutcome {
        val scaledBitmap = scaleBitmapForVerification(bitmap)
        val shouldRecycleScaled = scaledBitmap !== bitmap

        val prompt = """
            Target Accessory: ${accessory.name}
            Brand: ${accessory.brand} (${accessory.companyName})
            Category: ${accessory.category.label}
            Specs: ${accessory.connectionOrSpec}
            Price: ₹${accessory.autoPickPrice}
            Fetched From: $sourceName

            Check this image carefully:
            1. Does it actually show a ${accessory.category.shortLabel} / ${accessory.name} (NOT a wrong accessory type, NOT a laptop computer)?
            2. Does it match ${accessory.brand} / ${accessory.name}?
            3. Is it a clean product photo (NOT a banner, icon, selfie, or unrelated item)?
        """.trimIndent()

        val input = content {
            image(scaledBitmap)
            text(prompt)
        }

        return try {
            verifySemaphore.withPermit {
                val rawJson = runWithFallback(primaryAccessoryModel, fallbackAccessoryModel) { model ->
                    executeInference(model, input)
                }
                parseAccessoryVerificationJson(rawJson, accessory.category.shortLabel)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini accessory photo check timed out for ${accessory.id}", e)
            ThumbnailVerificationOutcome.ServiceError("Gemini image check timed out.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val detail = describeException(e)
            val isAuthFailure = isNonTransientAuthOrConfigError(e)
            Log.e(TAG, "Gemini accessory verification error for ${accessory.id}: $detail", e)
            ThumbnailVerificationOutcome.ServiceError(
                message = detail,
                isAuthOrConfigFailure = isAuthFailure
            )
        } finally {
            if (shouldRecycleScaled && !scaledBitmap.isRecycled) {
                scaledBitmap.recycle()
            }
        }
    }

    suspend fun verifyUserUploadedComputerPhoto(
        bitmap: Bitmap,
        computerName: String,
        brand: String,
        priceInr: Int
    ): ThumbnailVerificationOutcome {
        val scaledBitmap = scaleBitmapForVerification(bitmap)
        val shouldRecycleScaled = scaledBitmap !== bitmap
        val cleanBrand = brand.trim().ifBlank { "Unknown" }
        val cleanName = computerName.trim().ifBlank { "Laptop Computer" }
        val isAppleTarget = cleanBrand.equals("Apple", ignoreCase = true) ||
            cleanBrand.equals("Caviar", ignoreCase = true)

        val prompt = """
            User-Uploaded Photo Guard Check!
            The user wants to upload/attach this photo for a computer submission:
            - Computer Name: $cleanName
            - Brand: $cleanBrand
            - Target Price: ₹$priceInr

            Verify strictly so the user CANNOT accidentally upload the wrong image:
            1. Is this clearly a real laptop / desktop computer matching "$cleanBrand $cleanName"?
            2. Reject if it is a selfie, meme, screenshot of text/chat, accessory alone (mouse/sticker/charger/bag), blank box, or wrong brand (e.g. Apple MacBook / MacBook Neo when target brand is $cleanBrand).
            ${if (!isAppleTarget) "3. Target is NOT Apple — reject any MacBook / Apple logo photo." else "3. Confirm Apple Mac hardware."}
        """.trimIndent()

        val input = content {
            image(scaledBitmap)
            text(prompt)
        }

        return try {
            verifySemaphore.withPermit {
                val rawJson = runWithFallback(primaryModel, fallbackModel) { model ->
                    executeInference(model, input)
                }
                parseVerificationJson(rawJson, targetBrand = cleanBrand)
            }
        } catch (e: TimeoutCancellationException) {
            ThumbnailVerificationOutcome.ServiceError("Gemini timed out checking your uploaded image.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val detail = describeException(e)
            ThumbnailVerificationOutcome.ServiceError(
                message = detail,
                isAuthOrConfigFailure = isNonTransientAuthOrConfigError(e)
            )
        } finally {
            if (shouldRecycleScaled && !scaledBitmap.isRecycled) {
                scaledBitmap.recycle()
            }
        }
    }

    private suspend fun executeInference(model: GenerativeModel, input: Content): String {
        val sb = StringBuilder()
        return try {
            model.generateContentStream(input).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                }
            }
            val streamed = sb.toString()
            if (streamed.isNotBlank()) {
                streamed
            } else {
                model.generateContent(input).text.orEmpty()
            }
        } catch (e: UnknownException) {
            if (isNonTransientAuthOrConfigError(e)) throw e
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Stream hit UnknownException (${describeException(e)}); retrying unary generateContent")
            model.generateContent(input).text.orEmpty()
        }
    }

    private fun isNonTransientAuthOrConfigError(e: Exception): Boolean {
        val text = "${e.message.orEmpty()} ${e.cause?.message.orEmpty()}".lowercase()
        return NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(text) ||
            NON_TRANSIENT_AUTH_PHRASES.any { it in text }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (isNonTransientAuthOrConfigError(e)) {
            return false
        }
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is UnknownException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun describeException(e: Exception): String {
        val cause = e.cause
        return if (cause != null && !cause.message.isNullOrBlank()) {
            "${e.localizedMessage ?: e.javaClass.simpleName} (${cause.javaClass.simpleName}: ${cause.message})"
        } else if (cause != null) {
            "${e.localizedMessage ?: e.javaClass.simpleName} (${cause.javaClass.simpleName})"
        } else {
            e.localizedMessage ?: e.javaClass.simpleName
        }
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
            Log.w(TAG, "Primary vision check timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary vision check hit transient failure (${describeException(e)}); falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun scaleBitmapForVerification(source: Bitmap): Bitmap {
        val maxSide = 512
        val w = source.width
        val h = source.height
        val targetW: Int
        val targetH: Int
        if (w <= maxSide && h <= maxSide) {
            if (source.config == Bitmap.Config.ARGB_8888) {
                return source
            }
            targetW = w.coerceAtLeast(64)
            targetH = h.coerceAtLeast(64)
        } else {
            val ratio = maxSide.toFloat() / maxOf(w, h).toFloat()
            targetW = (w * ratio).roundToInt().coerceAtLeast(64)
            targetH = (h * ratio).roundToInt().coerceAtLeast(64)
        }
        val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
        return if (scaled.config == Bitmap.Config.ARGB_8888) {
            scaled
        } else {
            val normalized = scaled.copy(Bitmap.Config.ARGB_8888, false)
            if (scaled !== source && !scaled.isRecycled) {
                scaled.recycle()
            }
            normalized ?: source
        }
    }

    companion object {
        internal fun parseVerificationJson(
            rawJson: String,
            targetBrand: String = ""
        ): ThumbnailVerificationOutcome {
            if (rawJson.isBlank()) {
                return ThumbnailVerificationOutcome.ServiceError("Empty Gemini verification response.")
            }
            val cleaned = rawJson
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            if (!cleaned.startsWith("{") || !cleaned.endsWith("}")) {
                return ThumbnailVerificationOutcome.ServiceError("Invalid verification JSON structure.")
            }

            val isLaptop = extractBooleanField(cleaned, "isLaptop")
                ?: return ThumbnailVerificationOutcome.ServiceError("Missing isLaptop in verification JSON.")
            val matchesProduct = extractBooleanField(cleaned, "matchesProductIdentity") ?: false
            val isCleanPhoto = extractBooleanField(cleaned, "isCleanProductPhoto") ?: false
            val isWrongBrandMismatch = extractBooleanField(cleaned, "isMacBookOrWrongBrandMismatch") ?: false
            val detectedBrand = extractStringField(cleaned, "detectedBrand").orEmpty()
            val confidence = extractIntField(cleaned, "confidenceScore") ?: 0
            val reason = extractStringField(cleaned, "reason").orEmpty().ifBlank {
                if (isLaptop) "Verified laptop product image" else "Image is not a valid laptop product photo"
            }

            val targetLower = targetBrand.trim().lowercase()
            val detectedLower = "$detectedBrand $reason".lowercase()
            val nonAppleTargetHasMacBook = targetLower.isNotBlank() &&
                targetLower != "apple" &&
                targetLower != "caviar" &&
                ("macbook" in detectedLower || "apple logo" in detectedLower || "macos" in detectedLower || "macbook neo" in detectedLower)

            return if (isLaptop &&
                matchesProduct &&
                isCleanPhoto &&
                !isWrongBrandMismatch &&
                !nonAppleTargetHasMacBook &&
                confidence >= 78
            ) {
                ThumbnailVerificationOutcome.Approved(reason = reason, confidence = confidence)
            } else {
                ThumbnailVerificationOutcome.Rejected(
                    "Rejected (laptop=$isLaptop, match=$matchesProduct, clean=$isCleanPhoto, wrongBrand=${isWrongBrandMismatch || nonAppleTargetHasMacBook}, conf=$confidence): $reason"
                )
            }
        }

        internal fun parseAccessoryVerificationJson(
            rawJson: String,
            expectedCategory: String = ""
        ): ThumbnailVerificationOutcome {
            if (rawJson.isBlank()) {
                return ThumbnailVerificationOutcome.ServiceError("Empty Gemini accessory verification response.")
            }
            val cleaned = rawJson
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            if (!cleaned.startsWith("{") || !cleaned.endsWith("}")) {
                return ThumbnailVerificationOutcome.ServiceError("Invalid accessory verification JSON structure.")
            }

            val isMatchingAccessory = extractBooleanField(cleaned, "isMatchingAccessory")
                ?: return ThumbnailVerificationOutcome.ServiceError("Missing isMatchingAccessory in verification JSON.")
            val matchesProduct = extractBooleanField(cleaned, "matchesProductIdentity") ?: false
            val isCleanPhoto = extractBooleanField(cleaned, "isCleanProductPhoto") ?: false
            val detectedItemType = extractStringField(cleaned, "detectedItemType").orEmpty()
            val confidence = extractIntField(cleaned, "confidenceScore") ?: 0
            val reason = extractStringField(cleaned, "reason").orEmpty().ifBlank {
                if (isMatchingAccessory) "Verified accessory product photo" else "Image does not match the target accessory"
            }

            val expectedLower = expectedCategory.trim().lowercase()
            val detectedLower = "$detectedItemType $reason".lowercase()
            val allowsLaptopContext = "warranty" in expectedLower || "care" in expectedLower || "kit" in expectedLower
            val looksLikeStandaloneLaptop = !allowsLaptopContext &&
                ("macbook" in detectedLower || "laptop computer" in detectedLower || "notebook pc" in detectedLower)

            return if (isMatchingAccessory &&
                matchesProduct &&
                isCleanPhoto &&
                !looksLikeStandaloneLaptop &&
                confidence >= 72
            ) {
                ThumbnailVerificationOutcome.Approved(reason = reason, confidence = confidence)
            } else {
                ThumbnailVerificationOutcome.Rejected(
                    "Rejected accessory photo (matchCat=$isMatchingAccessory, matchId=$matchesProduct, clean=$isCleanPhoto, detected=$detectedItemType, conf=$confidence): $reason"
                )
            }
        }

        private fun extractBooleanField(json: String, field: String): Boolean? {
            val regex = Regex(""""$field"\s*:\s*(true|false)""", RegexOption.IGNORE_CASE)
            return regex.find(json)?.groupValues?.getOrNull(1)?.lowercase()?.toBooleanStrictOrNull()
        }

        private fun extractIntField(json: String, field: String): Int? {
            val regex = Regex(""""$field"\s*:\s*(-?\d+)""")
            return regex.find(json)?.groupValues?.getOrNull(1)?.toIntOrNull()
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
    }
}
