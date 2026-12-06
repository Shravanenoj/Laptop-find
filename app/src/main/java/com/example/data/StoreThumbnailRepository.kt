package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.model.Accessory
import com.example.model.AccessoryCategory
import com.example.model.Laptop
import com.example.model.StoreOffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class CachedStoreThumbnail(
    val laptopId: String,
    val storeName: String,
    val sourceListingUrl: String,
    val imageUrl: String,
    val file: File,
    val geminiVerified: Boolean = true,
    val verificationNote: String = "",
    val confidenceScore: Int = 100
)

enum class ThumbnailRetryAction {
    DOUBLE_CHECK_EXISTING,
    FORCE_REPLACE_PHOTO,
    ESCALATE_TO_OWNER
}

data class ThumbnailEscalationRequest(
    val itemId: String,
    val itemName: String,
    val brand: String,
    val isAccessory: Boolean,
    val storeUrl: String,
    val attempts: Int
)

/**
 * Fetches each laptop or accessory's actual product thumbnail over the network and audits it through a
 * 3-step security check before caching on disk:
 * 1. Check the inside store listing (follow matching inside-store product links, skip wrong categories & banners).
 * 2. Put the candidate photo through Gemini multimodal vision (`ThumbnailGeminiVerifier`).
 * 3. Confirm it genuinely matches the target product — reject & continue searching otherwise.
 */
class StoreThumbnailRepository(context: Context) {

    private val appContext = context.applicationContext
    private val thumbnailsDir = File(appContext.filesDir, "store_thumbnails").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fetchSemaphore = Semaphore(2)
    private val attemptedKeys = ConcurrentHashMap.newKeySet<String>()
    private val rejectedUrlsByLaptop = ConcurrentHashMap<String, MutableSet<String>>()
    private val retryTapCounts = ConcurrentHashMap<String, Int>()
    private val geminiVerifier by lazy { ThumbnailGeminiVerifier() }

    private class AbortVerificationException(message: String) : Exception(message)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val _thumbnailsFlow = MutableStateFlow(loadPersistedThumbnails())
    val thumbnailsFlow: StateFlow<Map<String, CachedStoreThumbnail>> = _thumbnailsFlow.asStateFlow()

    private val _fetchingIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    val fetchingIdsFlow: StateFlow<Set<String>> = _fetchingIdsFlow.asStateFlow()

    private val _failedIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    val failedIdsFlow: StateFlow<Set<String>> = _failedIdsFlow.asStateFlow()

    private val _verificationErrorsFlow = MutableStateFlow<Map<String, String>>(emptyMap())
    val verificationErrorsFlow: StateFlow<Map<String, String>> = _verificationErrorsFlow.asStateFlow()

    private val _statusNotesFlow = MutableStateFlow<Map<String, String>>(emptyMap())
    val statusNotesFlow: StateFlow<Map<String, String>> = _statusNotesFlow.asStateFlow()

    private val _escalationRequestFlow = MutableStateFlow<ThumbnailEscalationRequest?>(null)
    val escalationRequestFlow: StateFlow<ThumbnailEscalationRequest?> = _escalationRequestFlow.asStateFlow()

    fun dismissThumbnailEscalation(itemId: String? = null) {
        val targetId = itemId ?: _escalationRequestFlow.value?.itemId
        if (!targetId.isNullOrBlank()) {
            retryTapCounts.remove(targetId)
        }
        _escalationRequestFlow.value = null
    }

    fun ensureThumbnailFromBestStore(laptop: Laptop, forceRetry: Boolean = false) {
        if (forceRetry) {
            retryLaptopThumbnail(laptop)
            return
        }
        val orderedOffers = orderedOffersForLookup(laptop)
        val existing = _thumbnailsFlow.value[laptop.id]
        if (existing != null &&
            existing.geminiVerified &&
            existing.file.exists() &&
            existing.file.length() >= MIN_IMAGE_BYTES
        ) {
            return
        }

        val bestOffer = orderedOffers.firstOrNull()
        val attemptKey = "${laptop.id}|${bestOffer?.storeName.orEmpty()}|${orderedOffers.size}"
        if (!attemptedKeys.add(attemptKey)) {
            return
        }
        launchLaptopFetchAndVerify(laptop = laptop, orderedOffers = orderedOffers, statusNoteOnSuccess = null)
    }

    fun retryLaptopThumbnail(laptop: Laptop) {
        val itemId = laptop.id
        val existing = _thumbnailsFlow.value[itemId]
        val hasCached = existing != null &&
            existing.geminiVerified &&
            existing.file.exists() &&
            existing.file.length() >= MIN_IMAGE_BYTES
        val nextTap = retryTapCounts.compute(itemId) { _, cur -> (cur ?: 0) + 1 } ?: 1

        when (determineThumbnailRetryAction(tapCount = nextTap, hasCachedImage = hasCached)) {
            ThumbnailRetryAction.ESCALATE_TO_OWNER -> {
                val bestUrl = existing?.sourceListingUrl
                    ?.takeIf { it.isNotBlank() }
                    ?: orderedOffersForLookup(laptop).firstOrNull()?.url.orEmpty()
                _escalationRequestFlow.value = ThumbnailEscalationRequest(
                    itemId = itemId,
                    itemName = laptop.fullDisplayName,
                    brand = laptop.brand,
                    isAccessory = false,
                    storeUrl = bestUrl,
                    attempts = nextTap
                )
                _statusNotesFlow.update {
                    it + (itemId to "Tried 3 times — please report this listing to the owner so we can fix it.")
                }
            }
            ThumbnailRetryAction.DOUBLE_CHECK_EXISTING -> {
                if (existing != null) {
                    doubleCheckExistingLaptopThumbnail(laptop, existing)
                } else {
                    forceReplaceLaptopThumbnail(laptop, null)
                }
            }
            ThumbnailRetryAction.FORCE_REPLACE_PHOTO -> {
                forceReplaceLaptopThumbnail(laptop, existing)
            }
        }
    }

    private fun doubleCheckExistingLaptopThumbnail(laptop: Laptop, existing: CachedStoreThumbnail) {
        val itemId = laptop.id
        _fetchingIdsFlow.update { it + itemId }
        _verificationErrorsFlow.update { it - itemId }
        _statusNotesFlow.update {
            it + (itemId to "Double-checking photo against ${existing.storeName} listing...")
        }

        scope.launch {
            try {
                var listingConfirmedMismatch = false
                val listingUrl = existing.sourceListingUrl
                if (listingUrl.startsWith("http") &&
                    "google.com/search" !in listingUrl.lowercase() &&
                    "bing.com/images" !in listingUrl.lowercase()
                ) {
                    val fetched = withContext(Dispatchers.IO) { fetchHtml(listingUrl) }
                    if (fetched != null) {
                        val (html, resolvedUrl) = fetched
                        if (!isBlockedChallengePage(html)) {
                            val titleText = extractPageHeadingText(html, resolvedUrl)
                            val matchesDetail = if (!isStoreSearchPage(resolvedUrl)) {
                                isInsideProductDetailMatch(html, resolvedUrl, laptop)
                            } else {
                                true
                            }
                            if (!matchesDetail || hasConflictingBrandMention(titleText, laptop)) {
                                listingConfirmedMismatch = true
                            }
                        }
                    }
                }

                val bitmap = withContext(Dispatchers.IO) {
                    BitmapFactory.decodeFile(existing.file.absolutePath)
                }

                if (bitmap == null) {
                    forceReplaceLaptopThumbnailOnWorker(laptop, existing)
                    return@launch
                }

                val verdict = try {
                    geminiVerifier.verifyCandidateBitmap(bitmap, laptop, existing.storeName)
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }

                if (!listingConfirmedMismatch && verdict is ThumbnailVerificationOutcome.Approved) {
                    // Photo confirmed accurate from the listing -> KEEP IT UNCHANGED!
                    _statusNotesFlow.update {
                        it + (
                            itemId to "Double-checked with ${existing.storeName} listing (${verdict.confidence}% match): " +
                                "this photo matches ${laptop.fullDisplayName}, so it was kept unchanged. Tap once more if you still want to replace it."
                            )
                    }
                } else if (!listingConfirmedMismatch && verdict is ThumbnailVerificationOutcome.ServiceError) {
                    _statusNotesFlow.update {
                        it + (
                            itemId to "Listing check passed (${verdict.message}); kept current photo. Tap once more to force a replacement."
                            )
                    }
                } else {
                    // Listing or vision check caught a wrong photo -> replace right away!
                    forceReplaceLaptopThumbnailOnWorker(laptop, existing)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Double-check failed for ${laptop.id}", e)
                _statusNotesFlow.update {
                    it + (itemId to "Could not complete double-check; tap again to replace photo.")
                }
            } finally {
                _fetchingIdsFlow.update { it - itemId }
            }
        }
    }

    private fun forceReplaceLaptopThumbnail(laptop: Laptop, existing: CachedStoreThumbnail?) {
        val orderedOffers = orderedOffersForLookup(laptop)
        existing?.imageUrl?.takeIf { it.isNotBlank() }?.let { prevUrl ->
            rejectedUrlsFor(laptop.id).add(prevUrl)
        }
        deleteCachedFilesFor(laptop.id)
        _thumbnailsFlow.update { it - laptop.id }
        _failedIdsFlow.update { it - laptop.id }
        _verificationErrorsFlow.update { it - laptop.id }
        _statusNotesFlow.update {
            it + (laptop.id to "Replacing photo with a fresh verified listing image...")
        }
        launchLaptopFetchAndVerify(
            laptop = laptop,
            orderedOffers = orderedOffers,
            statusNoteOnSuccess = "Replaced with a fresh verified listing photo."
        )
    }

    private suspend fun forceReplaceLaptopThumbnailOnWorker(laptop: Laptop, existing: CachedStoreThumbnail?) {
        val orderedOffers = orderedOffersForLookup(laptop)
        existing?.imageUrl?.takeIf { it.isNotBlank() }?.let { prevUrl ->
            rejectedUrlsFor(laptop.id).add(prevUrl)
        }
        deleteCachedFilesFor(laptop.id)
        _thumbnailsFlow.update { it - laptop.id }
        _failedIdsFlow.update { it - laptop.id }
        _verificationErrorsFlow.update { it - laptop.id }
        _statusNotesFlow.update {
            it + (laptop.id to "Mismatch found during double-check — fetching a verified replacement...")
        }
        var failureSummary: String? = null
        val cached = fetchSemaphore.withPermit {
            fetchAndVerifyThumbnail(laptop, orderedOffers) { failureReason ->
                failureSummary = failureReason
            }
        }
        if (cached != null) {
            _thumbnailsFlow.update { it + (laptop.id to cached) }
            _failedIdsFlow.update { it - laptop.id }
            _verificationErrorsFlow.update { it - laptop.id }
            _statusNotesFlow.update {
                it + (laptop.id to "Replaced with a verified ${cached.storeName} product photo.")
            }
        } else {
            _failedIdsFlow.update { it + laptop.id }
            failureSummary?.takeIf { it.isNotBlank() }?.let { note ->
                _verificationErrorsFlow.update { it + (laptop.id to note) }
            }
        }
    }

    private fun launchLaptopFetchAndVerify(
        laptop: Laptop,
        orderedOffers: List<StoreOffer>,
        statusNoteOnSuccess: String?
    ) {
        scope.launch {
            _fetchingIdsFlow.update { it + laptop.id }
            try {
                var failureSummary: String? = null
                val cached = fetchSemaphore.withPermit {
                    fetchAndVerifyThumbnail(laptop, orderedOffers) { failureReason ->
                        failureSummary = failureReason
                    }
                }
                if (cached != null) {
                    _thumbnailsFlow.update { current -> current + (laptop.id to cached) }
                    _failedIdsFlow.update { it - laptop.id }
                    _verificationErrorsFlow.update { it - laptop.id }
                    if (!statusNoteOnSuccess.isNullOrBlank()) {
                        _statusNotesFlow.update { it + (laptop.id to statusNoteOnSuccess) }
                    }
                } else {
                    _failedIdsFlow.update { it + laptop.id }
                    val note = failureSummary
                    if (!note.isNullOrBlank()) {
                        _verificationErrorsFlow.update { it + (laptop.id to note) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Thumbnail security check failed for ${laptop.id}", e)
                _failedIdsFlow.update { it + laptop.id }
                _verificationErrorsFlow.update {
                    it + (laptop.id to (e.localizedMessage ?: "Verification error"))
                }
            } finally {
                _fetchingIdsFlow.update { it - laptop.id }
            }
        }
    }

    fun ensureAccessoryThumbnail(accessory: Accessory, forceRetry: Boolean = false) {
        if (forceRetry) {
            retryAccessoryThumbnail(accessory)
            return
        }
        val cacheKey = accessoryThumbnailKey(accessory.id)
        val existing = _thumbnailsFlow.value[cacheKey]
        if (existing != null &&
            existing.geminiVerified &&
            existing.file.exists() &&
            existing.file.length() >= MIN_IMAGE_BYTES
        ) {
            return
        }
        val orderedOffers = orderedOffersForAccessory(accessory)
        val bestOffer = orderedOffers.firstOrNull()
        val attemptKey = "$cacheKey|${bestOffer?.storeName.orEmpty()}|${orderedOffers.size}"
        if (!attemptedKeys.add(attemptKey)) {
            return
        }
        launchAccessoryFetchAndVerify(accessory, cacheKey, orderedOffers, statusNoteOnSuccess = null)
    }

    fun retryAccessoryThumbnail(accessory: Accessory) {
        val cacheKey = accessoryThumbnailKey(accessory.id)
        val existing = _thumbnailsFlow.value[cacheKey]
        val hasCached = existing != null &&
            existing.geminiVerified &&
            existing.file.exists() &&
            existing.file.length() >= MIN_IMAGE_BYTES
        val nextTap = retryTapCounts.compute(cacheKey) { _, cur -> (cur ?: 0) + 1 } ?: 1

        when (determineThumbnailRetryAction(tapCount = nextTap, hasCachedImage = hasCached)) {
            ThumbnailRetryAction.ESCALATE_TO_OWNER -> {
                val bestUrl = existing?.sourceListingUrl
                    ?.takeIf { it.isNotBlank() }
                    ?: orderedOffersForAccessory(accessory).firstOrNull()?.url.orEmpty()
                _escalationRequestFlow.value = ThumbnailEscalationRequest(
                    itemId = cacheKey,
                    itemName = accessory.name,
                    brand = accessory.brand,
                    isAccessory = true,
                    storeUrl = bestUrl,
                    attempts = nextTap
                )
                _statusNotesFlow.update {
                    it + (cacheKey to "Tried 3 times — please report this accessory photo to the owner so we can fix it.")
                }
            }
            ThumbnailRetryAction.DOUBLE_CHECK_EXISTING -> {
                if (existing != null) {
                    doubleCheckExistingAccessoryThumbnail(accessory, cacheKey, existing)
                } else {
                    forceReplaceAccessoryThumbnail(accessory, cacheKey, null)
                }
            }
            ThumbnailRetryAction.FORCE_REPLACE_PHOTO -> {
                forceReplaceAccessoryThumbnail(accessory, cacheKey, existing)
            }
        }
    }

    private fun doubleCheckExistingAccessoryThumbnail(
        accessory: Accessory,
        cacheKey: String,
        existing: CachedStoreThumbnail
    ) {
        _fetchingIdsFlow.update { it + cacheKey }
        _verificationErrorsFlow.update { it - cacheKey }
        _statusNotesFlow.update {
            it + (cacheKey to "Double-checking photo against ${existing.storeName} listing...")
        }
        scope.launch {
            try {
                var listingConfirmedMismatch = false
                val listingUrl = existing.sourceListingUrl
                if (listingUrl.startsWith("http") &&
                    "google.com/search" !in listingUrl.lowercase() &&
                    "bing.com/images" !in listingUrl.lowercase()
                ) {
                    val fetched = withContext(Dispatchers.IO) { fetchHtml(listingUrl) }
                    if (fetched != null) {
                        val (html, resolvedUrl) = fetched
                        if (!isBlockedChallengePage(html) && !isStoreSearchPage(resolvedUrl)) {
                            if (!isAccessoryDetailMatch(html, resolvedUrl, accessory)) {
                                listingConfirmedMismatch = true
                            }
                        }
                    }
                }

                val bitmap = withContext(Dispatchers.IO) {
                    BitmapFactory.decodeFile(existing.file.absolutePath)
                }
                if (bitmap == null) {
                    forceReplaceAccessoryThumbnailOnWorker(accessory, cacheKey, existing)
                    return@launch
                }

                val verdict = try {
                    geminiVerifier.verifyAccessoryCandidateBitmap(bitmap, accessory, existing.storeName)
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }

                if (!listingConfirmedMismatch && verdict is ThumbnailVerificationOutcome.Approved) {
                    _statusNotesFlow.update {
                        it + (
                            cacheKey to "Double-checked with ${existing.storeName} listing (${verdict.confidence}% match): " +
                                "this photo matches ${accessory.name}, so it was kept unchanged. Tap once more to replace it."
                            )
                    }
                } else if (!listingConfirmedMismatch && verdict is ThumbnailVerificationOutcome.ServiceError) {
                    _statusNotesFlow.update {
                        it + (
                            cacheKey to "Listing check passed (${verdict.message}); kept current photo. Tap once more to force a replacement."
                            )
                    }
                } else {
                    forceReplaceAccessoryThumbnailOnWorker(accessory, cacheKey, existing)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Accessory double-check failed for $cacheKey", e)
                _statusNotesFlow.update {
                    it + (cacheKey to "Could not complete double-check; tap again to replace photo.")
                }
            } finally {
                _fetchingIdsFlow.update { it - cacheKey }
            }
        }
    }

    private fun forceReplaceAccessoryThumbnail(
        accessory: Accessory,
        cacheKey: String,
        existing: CachedStoreThumbnail?
    ) {
        val orderedOffers = orderedOffersForAccessory(accessory)
        existing?.imageUrl?.takeIf { it.isNotBlank() }?.let { prevUrl ->
            rejectedUrlsFor(cacheKey).add(prevUrl)
        }
        deleteCachedFilesFor(cacheKey)
        _thumbnailsFlow.update { it - cacheKey }
        _failedIdsFlow.update { it - cacheKey }
        _verificationErrorsFlow.update { it - cacheKey }
        _statusNotesFlow.update {
            it + (cacheKey to "Replacing accessory photo with a fresh verified listing image...")
        }
        launchAccessoryFetchAndVerify(
            accessory = accessory,
            cacheKey = cacheKey,
            orderedOffers = orderedOffers,
            statusNoteOnSuccess = "Replaced with a fresh verified accessory photo."
        )
    }

    private suspend fun forceReplaceAccessoryThumbnailOnWorker(
        accessory: Accessory,
        cacheKey: String,
        existing: CachedStoreThumbnail?
    ) {
        val orderedOffers = orderedOffersForAccessory(accessory)
        existing?.imageUrl?.takeIf { it.isNotBlank() }?.let { prevUrl ->
            rejectedUrlsFor(cacheKey).add(prevUrl)
        }
        deleteCachedFilesFor(cacheKey)
        _thumbnailsFlow.update { it - cacheKey }
        _failedIdsFlow.update { it - cacheKey }
        _verificationErrorsFlow.update { it - cacheKey }
        var failureSummary: String? = null
        val cached = fetchSemaphore.withPermit {
            fetchAndVerifyAccessoryThumbnail(accessory, cacheKey, orderedOffers) { note ->
                failureSummary = note
            }
        }
        if (cached != null) {
            _thumbnailsFlow.update { it + (cacheKey to cached) }
            _failedIdsFlow.update { it - cacheKey }
            _verificationErrorsFlow.update { it - cacheKey }
            _statusNotesFlow.update {
                it + (cacheKey to "Replaced with a verified ${cached.storeName} accessory photo.")
            }
        } else {
            _failedIdsFlow.update { it + cacheKey }
            failureSummary?.takeIf { it.isNotBlank() }?.let { note ->
                _verificationErrorsFlow.update { it + (cacheKey to note) }
            }
        }
    }

    private fun launchAccessoryFetchAndVerify(
        accessory: Accessory,
        cacheKey: String,
        orderedOffers: List<StoreOffer>,
        statusNoteOnSuccess: String?
    ) {
        scope.launch {
            _fetchingIdsFlow.update { it + cacheKey }
            try {
                var failureSummary: String? = null
                val cached = fetchSemaphore.withPermit {
                    fetchAndVerifyAccessoryThumbnail(accessory, cacheKey, orderedOffers) { note ->
                        failureSummary = note
                    }
                }
                if (cached != null) {
                    _thumbnailsFlow.update { it + (cacheKey to cached) }
                    _failedIdsFlow.update { it - cacheKey }
                    _verificationErrorsFlow.update { it - cacheKey }
                    if (!statusNoteOnSuccess.isNullOrBlank()) {
                        _statusNotesFlow.update { it + (cacheKey to statusNoteOnSuccess) }
                    }
                } else {
                    _failedIdsFlow.update { it + cacheKey }
                    failureSummary?.takeIf { it.isNotBlank() }?.let { note ->
                        _verificationErrorsFlow.update { it + (cacheKey to note) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Accessory thumbnail security check failed for $cacheKey", e)
                _failedIdsFlow.update { it + cacheKey }
                _verificationErrorsFlow.update {
                    it + (cacheKey to (e.localizedMessage ?: "Verification error"))
                }
            } finally {
                _fetchingIdsFlow.update { it - cacheKey }
            }
        }
    }

    suspend fun verifyUserUploadedComputerPhoto(
        bitmap: Bitmap,
        computerName: String,
        brand: String,
        priceInr: Int
    ): ThumbnailVerificationOutcome = withContext(Dispatchers.IO) {
        geminiVerifier.verifyUserUploadedComputerPhoto(
            bitmap = bitmap,
            computerName = computerName,
            brand = brand,
            priceInr = priceInr
        )
    }

    suspend fun cacheVerifiedUploadedPhoto(
        itemId: String,
        sourceName: String,
        sourceListingUrl: String,
        bitmap: Bitmap,
        verificationNote: String,
        confidenceScore: Int
    ): CachedStoreThumbnail? = withContext(Dispatchers.IO) {
        val out = ByteArrayOutputStream()
        val compressed = bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        if (!compressed) return@withContext null
        val jpegBytes = out.toByteArray()
        if (jpegBytes.size < MIN_IMAGE_BYTES) return@withContext null

        val tempFile = File(thumbnailsDir, "$itemId.tmp")
        val finalFile = File(thumbnailsDir, "$itemId.jpg")
        val legacyFile = File(thumbnailsDir, "$itemId.img")
        tempFile.writeBytes(jpegBytes)
        if (legacyFile.exists()) legacyFile.delete()
        if (finalFile.exists()) finalFile.delete()
        if (!tempFile.renameTo(finalFile)) {
            tempFile.copyTo(finalFile, overwrite = true)
            tempFile.delete()
        }

        val sanitizedNote = verificationNote.replace('\n', ' ').replace('\r', ' ').trim()
        val metaFile = File(thumbnailsDir, "$itemId.meta")
        metaFile.writeText(
            listOf(
                CACHE_META_VERSION,
                sourceName,
                sourceListingUrl,
                "uploaded://$itemId",
                finalFile.name,
                confidenceScore.toString(),
                sanitizedNote
            ).joinToString("\n")
        )

        val saved = CachedStoreThumbnail(
            laptopId = itemId,
            storeName = sourceName,
            sourceListingUrl = sourceListingUrl,
            imageUrl = "uploaded://$itemId",
            file = finalFile,
            geminiVerified = true,
            verificationNote = sanitizedNote,
            confidenceScore = confidenceScore
        )
        _thumbnailsFlow.update { it + (itemId to saved) }
        _failedIdsFlow.update { it - itemId }
        _verificationErrorsFlow.update { it - itemId }
        retryTapCounts.remove(itemId)
        saved
    }

    private fun rejectedUrlsFor(laptopId: String): MutableSet<String> =
        rejectedUrlsByLaptop.getOrPut(laptopId) { ConcurrentHashMap.newKeySet() }

    private fun deleteCachedFilesFor(laptopId: String) {
        listOf("$laptopId.jpg", "$laptopId.img", "$laptopId.tmp", "$laptopId.meta").forEach { name ->
            File(thumbnailsDir, name).takeIf { it.exists() }?.delete()
        }
    }

    private suspend fun fetchAndVerifyThumbnail(
        laptop: Laptop,
        orderedOffers: List<StoreOffer>,
        onFailureNote: (String) -> Unit
    ): CachedStoreThumbnail? = withContext(Dispatchers.IO) {
        var lastAuditNote: String? = null

        // 1 & 2. Check inside best-value store first, then every other open store listing for this laptop.
        try {
            for (offer in orderedOffers) {
                val fromStore = tryFetchAndVerifyFromPage(
                    laptop = laptop,
                    sourceName = offer.storeName,
                    pageUrl = offer.url,
                    followInsideStoreLinks = true,
                    onAuditNote = { note -> lastAuditNote = note }
                )
                if (fromStore != null) return@withContext fromStore
            }

            // 3. Fallback to Google / Bing product image queries filtered strictly against accessories and verified by Gemini.
            val query = buildProductSearchQuery(laptop)
            val refinedQuery = buildStrictLaptopSearchQuery(laptop)
            val encodedPrimary = URLEncoder.encode(query, "UTF-8")
            val encodedRefined = URLEncoder.encode(refinedQuery, "UTF-8")
            val openSearchSources = listOf(
                "Google Images" to "https://www.google.com/search?tbm=isch&udm=2&hl=en&gl=in&q=$encodedPrimary",
                "Bing Images" to "https://www.bing.com/images/search?q=$encodedRefined&form=HDRSC2",
                "Google Search" to "https://www.google.com/search?hl=en&gl=in&q=$encodedRefined"
            )

            for ((sourceName, searchUrl) in openSearchSources) {
                val fromSearch = tryFetchAndVerifyFromPage(
                    laptop = laptop,
                    sourceName = sourceName,
                    pageUrl = searchUrl,
                    followInsideStoreLinks = false,
                    onAuditNote = { note -> lastAuditNote = note }
                )
                if (fromSearch != null) return@withContext fromSearch
            }
        } catch (abort: AbortVerificationException) {
            onFailureNote(abort.message ?: "Gemini security check configuration error")
            return@withContext null
        }

        val auditNote = lastAuditNote
        if (!auditNote.isNullOrBlank()) {
            onFailureNote(auditNote)
        }
        null
    }

    private suspend fun tryFetchAndVerifyFromPage(
        laptop: Laptop,
        sourceName: String,
        pageUrl: String,
        followInsideStoreLinks: Boolean,
        onAuditNote: (String) -> Unit
    ): CachedStoreThumbnail? {
        val (html, finalPageUrl) = fetchHtml(pageUrl) ?: return null
        if (isBlockedChallengePage(html)) return null

        val searchPage = isStoreSearchPage(finalPageUrl)

        // When a store offer opens on a search results page, step inside matching laptop product pages FIRST.
        if (followInsideStoreLinks && searchPage) {
            val matchingProductUrls = extractMatchingProductDetailUrls(html, finalPageUrl, laptop)
            for (detailUrl in matchingProductUrls.take(3)) {
                val (detailHtml, resolvedDetailUrl) = fetchHtml(detailUrl) ?: continue
                if (isBlockedChallengePage(detailHtml)) continue
                if (!isInsideProductDetailMatch(detailHtml, resolvedDetailUrl, laptop)) {
                    Log.d(TAG, "Skipped non-matching inside-store page for ${laptop.id}: $resolvedDetailUrl")
                    continue
                }
                val detailCandidates = extractProductThumbnailUrlsForLaptop(
                    html = detailHtml,
                    baseUrl = resolvedDetailUrl,
                    laptop = laptop,
                    isSearchPage = false
                )
                for (imageUrl in detailCandidates.take(5)) {
                    val saved = downloadAndVerifyImage(
                        laptop = laptop,
                        sourceName = sourceName,
                        sourceListingUrl = resolvedDetailUrl,
                        candidateImageUrl = imageUrl,
                        onAuditNote = onAuditNote
                    )
                    if (saved != null) return saved
                }
            }
            // On a retailer search page, never scrape unverified generic cards if inside-store matching failed or wasn't exact.
            val searchMatchedCandidates = extractProductThumbnailUrlsForLaptop(
                html = html,
                baseUrl = finalPageUrl,
                laptop = laptop,
                isSearchPage = true,
                requirePositiveMatchOnSearchPage = true
            )
            for (imageUrl in searchMatchedCandidates.take(4)) {
                val saved = downloadAndVerifyImage(
                    laptop = laptop,
                    sourceName = sourceName,
                    sourceListingUrl = finalPageUrl,
                    candidateImageUrl = imageUrl,
                    onAuditNote = onAuditNote
                )
                if (saved != null) return saved
            }
            return null
        }

        // If already directly on an inside-store product page, enforce identity check before extracting photos.
        if (followInsideStoreLinks && !searchPage && !isInsideProductDetailMatch(html, finalPageUrl, laptop)) {
            Log.d(TAG, "Direct listing page did not match laptop ${laptop.id}: $finalPageUrl")
            return null
        }

        val directCandidates = extractProductThumbnailUrlsForLaptop(
            html = html,
            baseUrl = finalPageUrl,
            laptop = laptop,
            isSearchPage = searchPage,
            requirePositiveMatchOnSearchPage = false
        )
        for (imageUrl in directCandidates.take(6)) {
            val saved = downloadAndVerifyImage(
                laptop = laptop,
                sourceName = sourceName,
                sourceListingUrl = finalPageUrl,
                candidateImageUrl = imageUrl,
                onAuditNote = onAuditNote
            )
            if (saved != null) return saved
        }

        return null
    }

    private suspend fun fetchAndVerifyAccessoryThumbnail(
        accessory: Accessory,
        cacheKey: String,
        orderedOffers: List<StoreOffer>,
        onFailureNote: (String) -> Unit
    ): CachedStoreThumbnail? = withContext(Dispatchers.IO) {
        var lastAuditNote: String? = null

        try {
            for (offer in orderedOffers.take(4)) {
                val fromStore = tryFetchAndVerifyAccessoryFromPage(
                    accessory = accessory,
                    cacheKey = cacheKey,
                    sourceName = offer.storeName,
                    pageUrl = offer.url,
                    followInsideStoreLinks = true,
                    onAuditNote = { lastAuditNote = it }
                )
                if (fromStore != null) return@withContext fromStore
            }

            val query = buildAccessorySearchQuery(accessory)
            val strictQuery = buildStrictAccessorySearchQuery(accessory)
            val encodedPrimary = URLEncoder.encode(query, "UTF-8")
            val encodedStrict = URLEncoder.encode(strictQuery, "UTF-8")
            val openSearchSources = listOf(
                "Google Images" to "https://www.google.com/search?tbm=isch&udm=2&hl=en&gl=in&q=$encodedPrimary",
                "Bing Images" to "https://www.bing.com/images/search?q=$encodedStrict&form=HDRSC2",
                "Google Search" to "https://www.google.com/search?hl=en&gl=in&q=$encodedStrict"
            )

            for ((sourceName, searchUrl) in openSearchSources) {
                val fromSearch = tryFetchAndVerifyAccessoryFromPage(
                    accessory = accessory,
                    cacheKey = cacheKey,
                    sourceName = sourceName,
                    pageUrl = searchUrl,
                    followInsideStoreLinks = false,
                    onAuditNote = { lastAuditNote = it }
                )
                if (fromSearch != null) return@withContext fromSearch
            }
        } catch (abort: AbortVerificationException) {
            onFailureNote(abort.message ?: "Gemini accessory check configuration error")
            return@withContext null
        }

        val auditNote = lastAuditNote
        if (!auditNote.isNullOrBlank()) {
            onFailureNote(auditNote)
        }
        null
    }

    private suspend fun tryFetchAndVerifyAccessoryFromPage(
        accessory: Accessory,
        cacheKey: String,
        sourceName: String,
        pageUrl: String,
        followInsideStoreLinks: Boolean,
        onAuditNote: (String) -> Unit
    ): CachedStoreThumbnail? {
        val (html, finalPageUrl) = fetchHtml(pageUrl) ?: return null
        if (isBlockedChallengePage(html)) return null

        val searchPage = isStoreSearchPage(finalPageUrl)
        if (followInsideStoreLinks && searchPage) {
            val matchingProductUrls = extractMatchingAccessoryDetailUrls(html, finalPageUrl, accessory)
            for (detailUrl in matchingProductUrls.take(3)) {
                val (detailHtml, resolvedDetailUrl) = fetchHtml(detailUrl) ?: continue
                if (isBlockedChallengePage(detailHtml)) continue
                if (!isAccessoryDetailMatch(detailHtml, resolvedDetailUrl, accessory)) continue

                val detailCandidates = extractProductThumbnailUrlsForAccessory(
                    html = detailHtml,
                    baseUrl = resolvedDetailUrl,
                    accessory = accessory,
                    isSearchPage = false
                )
                for (imageUrl in detailCandidates.take(5)) {
                    val saved = downloadAndVerifyAccessoryImage(
                        accessory = accessory,
                        cacheKey = cacheKey,
                        sourceName = sourceName,
                        sourceListingUrl = resolvedDetailUrl,
                        candidateImageUrl = imageUrl,
                        onAuditNote = onAuditNote
                    )
                    if (saved != null) return saved
                }
            }
            val searchMatched = extractProductThumbnailUrlsForAccessory(
                html = html,
                baseUrl = finalPageUrl,
                accessory = accessory,
                isSearchPage = true,
                requirePositiveMatchOnSearchPage = true
            )
            for (imageUrl in searchMatched.take(4)) {
                val saved = downloadAndVerifyAccessoryImage(
                    accessory = accessory,
                    cacheKey = cacheKey,
                    sourceName = sourceName,
                    sourceListingUrl = finalPageUrl,
                    candidateImageUrl = imageUrl,
                    onAuditNote = onAuditNote
                )
                if (saved != null) return saved
            }
            return null
        }

        if (followInsideStoreLinks && !searchPage && !isAccessoryDetailMatch(html, finalPageUrl, accessory)) {
            return null
        }

        val directCandidates = extractProductThumbnailUrlsForAccessory(
            html = html,
            baseUrl = finalPageUrl,
            accessory = accessory,
            isSearchPage = searchPage,
            requirePositiveMatchOnSearchPage = false
        )
        for (imageUrl in directCandidates.take(6)) {
            val saved = downloadAndVerifyAccessoryImage(
                accessory = accessory,
                cacheKey = cacheKey,
                sourceName = sourceName,
                sourceListingUrl = finalPageUrl,
                candidateImageUrl = imageUrl,
                onAuditNote = onAuditNote
            )
            if (saved != null) return saved
        }
        return null
    }

    private suspend fun downloadAndVerifyAccessoryImage(
        accessory: Accessory,
        cacheKey: String,
        sourceName: String,
        sourceListingUrl: String,
        candidateImageUrl: String,
        onAuditNote: (String) -> Unit
    ): CachedStoreThumbnail? {
        val rejected = rejectedUrlsFor(cacheKey)
        if (candidateImageUrl in rejected) return null

        val decodedBitmap: Bitmap = try {
            val imageRequest = Request.Builder()
                .url(candidateImageUrl)
                .header("Referer", sourceListingUrl)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
                )
                .header("Accept", "image/jpeg,image/png,image/webp;q=0.9,*/*;q=0.5")
                .build()

            val rawBytes = httpClient.newCall(imageRequest).execute().use { imgResponse ->
                if (!imgResponse.isSuccessful) return null
                val contentType = imgResponse.header("Content-Type").orEmpty().lowercase()
                if (!contentType.startsWith("image/") ||
                    contentType.contains("avif") ||
                    contentType.contains("heif") ||
                    contentType.contains("heic") ||
                    contentType.contains("svg") ||
                    contentType.contains("icon")
                ) {
                    return null
                }
                val data = imgResponse.body?.bytes() ?: return null
                if (data.size < MIN_IMAGE_BYTES) return null
                if (detectSupportedImageExtension(data) == null) return null
                data
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOptions) ?: return null
        } catch (_: Exception) {
            return null
        }

        return try {
            if (decodedBitmap.width < MIN_DIMENSION_PX || decodedBitmap.height < MIN_DIMENSION_PX) {
                rejected.add(candidateImageUrl)
                return null
            }

            when (val verdict = geminiVerifier.verifyAccessoryCandidateBitmap(decodedBitmap, accessory, sourceName)) {
                is ThumbnailVerificationOutcome.Approved -> {
                    val out = ByteArrayOutputStream()
                    val compressed = decodedBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                    if (!compressed) return null
                    val jpegBytes = out.toByteArray()
                    if (jpegBytes.size < MIN_IMAGE_BYTES) return null

                    val tempFile = File(thumbnailsDir, "$cacheKey.tmp")
                    val finalFile = File(thumbnailsDir, "$cacheKey.jpg")
                    val legacyFile = File(thumbnailsDir, "$cacheKey.img")
                    tempFile.writeBytes(jpegBytes)
                    if (legacyFile.exists()) legacyFile.delete()
                    if (finalFile.exists()) finalFile.delete()
                    if (!tempFile.renameTo(finalFile)) {
                        tempFile.copyTo(finalFile, overwrite = true)
                        tempFile.delete()
                    }

                    val sanitizedNote = verdict.reason.replace('\n', ' ').replace('\r', ' ').trim()
                    val metaFile = File(thumbnailsDir, "$cacheKey.meta")
                    metaFile.writeText(
                        listOf(
                            CACHE_META_VERSION,
                            sourceName,
                            sourceListingUrl,
                            candidateImageUrl,
                            finalFile.name,
                            verdict.confidence.toString(),
                            sanitizedNote
                        ).joinToString("\n")
                    )

                    CachedStoreThumbnail(
                        laptopId = cacheKey,
                        storeName = sourceName,
                        sourceListingUrl = sourceListingUrl,
                        imageUrl = candidateImageUrl,
                        file = finalFile,
                        geminiVerified = true,
                        verificationNote = sanitizedNote,
                        confidenceScore = verdict.confidence
                    )
                }
                is ThumbnailVerificationOutcome.Rejected -> {
                    rejected.add(candidateImageUrl)
                    onAuditNote(verdict.reason)
                    null
                }
                is ThumbnailVerificationOutcome.ServiceError -> {
                    onAuditNote(verdict.message)
                    if (verdict.isAuthOrConfigFailure) {
                        throw AbortVerificationException(verdict.message)
                    }
                    null
                }
            }
        } finally {
            if (!decodedBitmap.isRecycled) {
                decodedBitmap.recycle()
            }
        }
    }

    private fun fetchHtml(url: String): Pair<String, String>? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
                )
                .header(
                    "Accept",
                    "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
                )
                .header("Accept-Language", "en-IN,en-US;q=0.9,en;q=0.8")
                .header("Upgrade-Insecure-Requests", "1")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val bodyStr = response.body?.string().orEmpty()
                if (bodyStr.isBlank()) return null
                bodyStr to response.request.url.toString()
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun downloadAndVerifyImage(
        laptop: Laptop,
        sourceName: String,
        sourceListingUrl: String,
        candidateImageUrl: String,
        onAuditNote: (String) -> Unit
    ): CachedStoreThumbnail? {
        val rejectedForLaptop = rejectedUrlsFor(laptop.id)
        if (candidateImageUrl in rejectedForLaptop) {
            return null
        }

        val decodedBitmap: Bitmap = try {
            val imageRequest = Request.Builder()
                .url(candidateImageUrl)
                .header("Referer", sourceListingUrl)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
                )
                .header("Accept", "image/jpeg,image/png,image/webp;q=0.9,*/*;q=0.5")
                .build()

            val rawBytes = httpClient.newCall(imageRequest).execute().use { imgResponse ->
                if (!imgResponse.isSuccessful) return null
                val contentType = imgResponse.header("Content-Type").orEmpty().lowercase()
                if (!contentType.startsWith("image/") ||
                    contentType.contains("avif") ||
                    contentType.contains("heif") ||
                    contentType.contains("heic") ||
                    contentType.contains("svg") ||
                    contentType.contains("icon")
                ) {
                    return null
                }
                val data = imgResponse.body?.bytes() ?: return null
                if (data.size < MIN_IMAGE_BYTES) return null
                if (detectSupportedImageExtension(data) == null) return null
                data
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOptions) ?: return null
        } catch (_: Exception) {
            return null
        }

        return try {
            if (decodedBitmap.width < MIN_DIMENSION_PX || decodedBitmap.height < MIN_DIMENSION_PX) {
                rejectedForLaptop.add(candidateImageUrl)
                return null
            }

            // Security Check #2 & #3: Audit candidate image through Gemini multimodal vision to verify it's a real laptop.
            when (val verdict = geminiVerifier.verifyCandidateBitmap(decodedBitmap, laptop, sourceName)) {
                is ThumbnailVerificationOutcome.Approved -> {
                    val out = ByteArrayOutputStream()
                    val compressed = decodedBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                    if (!compressed) return null
                    val jpegBytes = out.toByteArray()
                    if (jpegBytes.size < MIN_IMAGE_BYTES) return null

                    val tempFile = File(thumbnailsDir, "${laptop.id}.tmp")
                    val finalFile = File(thumbnailsDir, "${laptop.id}.jpg")
                    val legacyFile = File(thumbnailsDir, "${laptop.id}.img")
                    tempFile.writeBytes(jpegBytes)
                    if (legacyFile.exists()) legacyFile.delete()
                    if (finalFile.exists()) finalFile.delete()
                    if (!tempFile.renameTo(finalFile)) {
                        tempFile.copyTo(finalFile, overwrite = true)
                        tempFile.delete()
                    }

                    val sanitizedNote = verdict.reason.replace('\n', ' ').replace('\r', ' ').trim()
                    val metaFile = File(thumbnailsDir, "${laptop.id}.meta")
                    metaFile.writeText(
                        listOf(
                            CACHE_META_VERSION,
                            sourceName,
                            sourceListingUrl,
                            candidateImageUrl,
                            finalFile.name,
                            verdict.confidence.toString(),
                            sanitizedNote
                        ).joinToString("\n")
                    )

                    Log.i(
                        TAG,
                        "Approved laptop thumbnail for ${laptop.id} from $sourceName (conf=${verdict.confidence}): $sanitizedNote"
                    )

                    CachedStoreThumbnail(
                        laptopId = laptop.id,
                        storeName = sourceName,
                        sourceListingUrl = sourceListingUrl,
                        imageUrl = candidateImageUrl,
                        file = finalFile,
                        geminiVerified = true,
                        verificationNote = sanitizedNote,
                        confidenceScore = verdict.confidence
                    )
                }

                is ThumbnailVerificationOutcome.Rejected -> {
                    Log.w(
                        TAG,
                        "Gemini rejected candidate from $sourceName for ${laptop.id} ($candidateImageUrl): ${verdict.reason}"
                    )
                    rejectedForLaptop.add(candidateImageUrl)
                    onAuditNote(verdict.reason)
                    null
                }

                is ThumbnailVerificationOutcome.ServiceError -> {
                    Log.w(
                        TAG,
                        "Gemini service check incomplete for ${laptop.id} ($sourceName): ${verdict.message}"
                    )
                    onAuditNote(verdict.message)
                    if (verdict.isAuthOrConfigFailure) {
                        throw AbortVerificationException(verdict.message)
                    }
                    null
                }
            }
        } finally {
            if (!decodedBitmap.isRecycled) {
                decodedBitmap.recycle()
            }
        }
    }

    private fun loadPersistedThumbnails(): Map<String, CachedStoreThumbnail> {
        val result = mutableMapOf<String, CachedStoreThumbnail>()
        val metaFiles = thumbnailsDir.listFiles { file -> file.extension == "meta" } ?: return emptyMap()
        metaFiles.forEach { metaFile ->
            val laptopId = metaFile.nameWithoutExtension
            val lines = metaFile.readLines()
            val isVerifiedV2 = lines.size >= 7 && lines[0] == CACHE_META_VERSION
            val candidateFile = if (isVerifiedV2) File(thumbnailsDir, lines[4]) else File(thumbnailsDir, "$laptopId.jpg")

            if (isVerifiedV2 && isSupportedCachedImageFile(candidateFile)) {
                result[laptopId] = CachedStoreThumbnail(
                    laptopId = laptopId,
                    storeName = lines[1],
                    sourceListingUrl = lines[2],
                    imageUrl = lines[3],
                    file = candidateFile,
                    geminiVerified = true,
                    confidenceScore = lines[5].toIntOrNull() ?: 80,
                    verificationNote = lines[6]
                )
            } else {
                // Purge legacy pre-Gemini unverified or unsupported cached thumbnails so every visible photo goes through Gemini.
                if (candidateFile.exists()) candidateFile.delete()
                File(thumbnailsDir, "$laptopId.jpg").takeIf { it.exists() }?.delete()
                File(thumbnailsDir, "$laptopId.img").takeIf { it.exists() }?.delete()
                metaFile.delete()
            }
        }
        return result
    }

    private fun isSupportedCachedImageFile(file: File): Boolean {
        if (!file.exists() || file.length() < MIN_IMAGE_BYTES) return false
        return try {
            val header = ByteArray(16)
            val read = file.inputStream().use { it.read(header) }
            read >= 12 && detectSupportedImageExtension(header) != null
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        @Volatile
        private var sharedInstance: StoreThumbnailRepository? = null

        fun getInstance(context: Context): StoreThumbnailRepository =
            sharedInstance ?: synchronized(this) {
                sharedInstance ?: StoreThumbnailRepository(context.applicationContext).also {
                    sharedInstance = it
                }
            }

        private const val TAG = "StoreThumbnailRepo"
        private const val CACHE_META_VERSION = "v3"
        private const val MIN_IMAGE_BYTES = 2500
        private const val MIN_DIMENSION_PX = 80

        private val ACCESSORY_KEYWORDS = listOf(
            "bag",
            "backpack",
            "sleeve",
            "pouch",
            "case",
            "cover",
            "skin",
            "charger",
            "adapter",
            "power-cord",
            "power cord",
            "mouse",
            "keyboard",
            "cooling pad",
            "cooling-pad",
            "stand",
            "docking",
            "usb hub",
            "usb-hub",
            "screen guard",
            "screen-guard",
            "tempered glass",
            "stylus",
            "earphone",
            "headphone",
            "webcam",
            "cleaner",
            "kit"
        )

        private val GENERIC_MODEL_STOPWORDS = setOf(
            "laptop",
            "notebook",
            "edition",
            "with",
            "windows",
            "home",
            "office",
            "series",
            "inch",
            "inches",
            "intel",
            "amd",
            "ryzen",
            "core",
            "gen",
            "ram",
            "ssd",
            "ddr4",
            "ddr5"
        )

        internal fun detectSupportedImageExtension(bytes: ByteArray): String? {
            if (bytes.size < 12) return null
            // JPEG: FF D8 FF
            if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()) {
                return "jpg"
            }
            // PNG: 89 50 4E 47 0D 0A 1A 0A
            if (bytes[0] == 0x89.toByte() &&
                bytes[1] == 0x50.toByte() &&
                bytes[2] == 0x4E.toByte() &&
                bytes[3] == 0x47.toByte() &&
                bytes[4] == 0x0D.toByte() &&
                bytes[5] == 0x0A.toByte() &&
                bytes[6] == 0x1A.toByte() &&
                bytes[7] == 0x0A.toByte()
            ) {
                return "png"
            }
            // WebP: RIFF....WEBP
            if (bytes[0] == 'R'.code.toByte() &&
                bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() &&
                bytes[3] == 'F'.code.toByte() &&
                bytes[8] == 'W'.code.toByte() &&
                bytes[9] == 'E'.code.toByte() &&
                bytes[10] == 'B'.code.toByte() &&
                bytes[11] == 'P'.code.toByte()
            ) {
                return "webp"
            }
            return null
        }

        fun bestValueOfferFor(laptop: Laptop): StoreOffer? {
            return laptop.bestInStockOffer ?: laptop.sortedOffers.firstOrNull()
        }

        fun orderedOffersForLookup(laptop: Laptop): List<StoreOffer> {
            val best = bestValueOfferFor(laptop)
            val rest = laptop.sortedOffers.filter { it != best }
            return if (best != null) listOf(best) + rest else rest
        }

        fun accessoryThumbnailKey(accessoryId: String): String =
            if (accessoryId.startsWith("acc_")) accessoryId else "acc_$accessoryId"

        internal fun determineThumbnailRetryAction(
            tapCount: Int,
            hasCachedImage: Boolean
        ): ThumbnailRetryAction = when {
            tapCount >= 3 -> ThumbnailRetryAction.ESCALATE_TO_OWNER
            tapCount == 2 -> ThumbnailRetryAction.FORCE_REPLACE_PHOTO
            hasCachedImage -> ThumbnailRetryAction.DOUBLE_CHECK_EXISTING
            else -> ThumbnailRetryAction.FORCE_REPLACE_PHOTO
        }

        fun orderedOffersForAccessory(accessory: Accessory): List<StoreOffer> {
            val best = accessory.autoSelectedOffer
            val rest = accessory.sortedOffers.filter { it != best && !it.isScamRisk }
            return if (best != null) listOf(best) + rest else accessory.sortedOffers
        }

        internal fun buildAccessorySearchQuery(accessory: Accessory): String {
            val cleanName = accessory.name.trim()
            val catWord = accessory.category.shortLabel.trim()
            return "$cleanName $catWord product"
        }

        internal fun buildStrictAccessorySearchQuery(accessory: Accessory): String {
            val base = buildAccessorySearchQuery(accessory)
            return if (accessory.category == AccessoryCategory.EXTENDED_WARRANTY) {
                "$base official warranty care plan"
            } else {
                "$base studio photo -macbook -gaming-laptop"
            }
        }

        internal fun extractPageHeadingText(detailHtml: String, detailUrl: String): String {
            val titleMatch = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(detailHtml)?.groupValues?.getOrNull(1).orEmpty()
            val h1Match = Regex("""<h1[^>]*>(.*?)</h1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(detailHtml)?.groupValues?.getOrNull(1).orEmpty()
            return "$titleMatch $h1Match $detailUrl"
                .replace(Regex("<[^>]+>"), " ")
                .lowercase()
                .trim()
        }

        internal fun buildProductSearchQuery(laptop: Laptop): String {
            val name = laptop.fullDisplayName.trim()
            return if ("laptop" in name.lowercase() || "macbook" in name.lowercase() || "chromebook" in name.lowercase()) {
                "$name official product"
            } else {
                "$name laptop product"
            }
        }

        internal fun buildStrictLaptopSearchQuery(laptop: Laptop): String {
            val base = buildProductSearchQuery(laptop)
            val isApple = laptop.brand.equals("Apple", ignoreCase = true) ||
                laptop.brand.equals("Caviar", ignoreCase = true)
            val negativeTerms = if (isApple) {
                "-bag -sleeve -charger -adapter -mouse"
            } else {
                "-macbook -apple -neo -ipad -iphone -bag -sleeve -charger -adapter -mouse"
            }
            return "$base studio photo $negativeTerms"
        }

        internal fun isStoreSearchPage(url: String): Boolean {
            val lower = url.lowercase()
            return "/s?" in lower ||
                "/s/" in lower ||
                "/search" in lower ||
                "searchb?" in lower ||
                "?q=" in lower ||
                "&q=" in lower ||
                "searchterm=" in lower ||
                "k=" in lower
        }

        internal fun isBlockedChallengePage(html: String): Boolean {
            if (html.isBlank()) return true
            val lower = html.lowercase()
            return "enter the characters you see below" in lower ||
                "sorry, we just need to make sure you're not a robot" in lower ||
                "automated access to amazon data" in lower ||
                "verify you are human" in lower ||
                "cf-browser-verification" in lower ||
                "recaptcha" in lower && "<img" !in lower
        }

        private fun modelIdentityTokens(laptop: Laptop): List<String> {
            val combined = "${laptop.brand} ${laptop.name}".lowercase()
            return Regex("[a-z0-9]{2,}")
                .findAll(combined)
                .map { it.value }
                .filter { it !in GENERIC_MODEL_STOPWORDS }
                .distinct()
                .toList()
        }

        internal fun isAccessoryListingText(text: String): Boolean {
            val lower = text.lowercase()
            if (ACCESSORY_KEYWORDS.none { keyword -> keyword in lower }) {
                return false
            }
            // If it explicitly mentions laptop + bag/charger/stand etc., it's usually an accessory ("Laptop Bag for HP...").
            return true
        }

        internal fun extractMatchingProductDetailUrls(
            html: String,
            baseUrl: String,
            laptop: Laptop
        ): List<String> {
            val parsedBase = baseUrl.toHttpUrlOrNull() ?: return emptyList()
            val tokens = modelIdentityTokens(laptop)
            val brandLower = laptop.brand.lowercase()

            val anchorRegex = Regex(
                """<a\b([^>]*)href=["']([^"']*(?:/dp/[A-Z0-9]{10}|/p/itm|/product/[^"']+|/p/[^"']+)[^"']*)["']([^>]*)>(.*?)</a>""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            )
            val bareHrefRegex = Regex(
                """href=["']([^"']*(?:/dp/[A-Z0-9]{10}|/p/itm|/product/[^"']+|/p/[^"']+)[^"']*)["']""",
                RegexOption.IGNORE_CASE
            )
            val attrTextRegex = Regex("""(?:alt|title|aria-label)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)

            data class ScoredLink(val url: String, val score: Int)
            val scoredByUrl = LinkedHashMap<String, ScoredLink>()

            fun evaluateLink(rawHref: String, contextText: String) {
                val cleanHref = rawHref.trim().replace("&amp;", "&")
                val resolved = parsedBase.resolve(cleanHref)?.toString() ?: return
                if (!resolved.startsWith("http://") && !resolved.startsWith("https://")) return

                val attrTexts = attrTextRegex.findAll(contextText).joinToString(" ") { it.groupValues[1] }
                val combinedText = "$resolved $attrTexts $contextText"
                    .replace(Regex("<[^>]+>"), " ")
                    .lowercase()

                if (isAccessoryListingText(combinedText)) return

                val brandMatched = brandLower in combinedText ||
                    (brandLower == "apple" && "macbook" in combinedText)
                val tokenHits = tokens.count { token -> token in combinedText }
                if (!brandMatched && tokenHits == 0) return

                var score = tokenHits * 10 + if (brandMatched) 12 else 0
                if ("laptop" in combinedText || "notebook" in combinedText || "macbook" in combinedText || "chromebook" in combinedText) {
                    score += 8
                }
                if ("/dp/" in resolved.lowercase() || "/p/itm" in resolved.lowercase() || "/product/" in resolved.lowercase()) {
                    score += 4
                }

                val existing = scoredByUrl[resolved]
                if (existing == null || score > existing.score) {
                    scoredByUrl[resolved] = ScoredLink(resolved, score)
                }
            }

            for (match in anchorRegex.findAll(html)) {
                evaluateLink(
                    rawHref = match.groupValues.getOrNull(2).orEmpty(),
                    contextText = "${match.groupValues.getOrNull(1).orEmpty()} ${match.groupValues.getOrNull(3).orEmpty()} ${match.groupValues.getOrNull(4).orEmpty()}"
                )
            }

            if (scoredByUrl.isEmpty()) {
                for (match in bareHrefRegex.findAll(html)) {
                    evaluateLink(
                        rawHref = match.groupValues.getOrNull(1).orEmpty(),
                        contextText = ""
                    )
                }
            }

            return scoredByUrl.values
                .sortedByDescending { it.score }
                .map { it.url }
        }

        internal fun extractFirstProductDetailUrl(html: String, baseUrl: String): String? {
            val parsedBase = baseUrl.toHttpUrlOrNull() ?: return null
            val detailPatterns = listOf(
                Regex("""href=["']([^"']*(?:/dp/[A-Z0-9]{10}|/p/itm|/product/[^"']+|/p/[^"']+)[^"']*)["']""", RegexOption.IGNORE_CASE)
            )
            for (pattern in detailPatterns) {
                for (match in pattern.findAll(html)) {
                    val raw = match.groupValues.getOrNull(1)?.trim()?.replace("&amp;", "&") ?: continue
                    val resolved = parsedBase.resolve(raw)?.toString() ?: continue
                    if ((resolved.startsWith("http://") || resolved.startsWith("https://")) && !isAccessoryListingText(resolved)) {
                        return resolved
                    }
                }
            }
            return null
        }

        internal fun isInsideProductDetailMatch(
            detailHtml: String,
            detailUrl: String,
            laptop: Laptop
        ): Boolean {
            val titleMatch = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(detailHtml)?.groupValues?.getOrNull(1).orEmpty()
            val h1Match = Regex("""<h1[^>]*>(.*?)</h1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(detailHtml)?.groupValues?.getOrNull(1).orEmpty()
            val headingText = "$titleMatch $h1Match $detailUrl"
                .replace(Regex("<[^>]+>"), " ")
                .lowercase()
                .trim()

            if (headingText.isBlank()) return true
            if (isAccessoryListingText("$titleMatch $h1Match")) return false

            val brandLower = laptop.brand.lowercase()
            val tokens = modelIdentityTokens(laptop)
            val brandMatches = brandLower in headingText ||
                (brandLower == "apple" && "macbook" in headingText)
            val modelMatches = tokens.count { it in headingText }
            return brandMatches || modelMatches >= 2
        }

        internal fun extractProductThumbnailUrl(
            html: String,
            baseUrl: String,
            isSearchPage: Boolean = isStoreSearchPage(baseUrl)
        ): String? {
            return extractProductThumbnailUrls(html, baseUrl, isSearchPage).firstOrNull()
        }

        internal fun hasConflictingBrandMention(text: String, laptop: Laptop): Boolean {
            val lower = text.lowercase()
            val brandLower = laptop.brand.trim().lowercase()
            val isAppleTarget = brandLower == "apple" || brandLower == "caviar"
            if (!isAppleTarget) {
                val appleMarkers = listOf("macbook", "macbook neo", "macbook air", "macbook pro", "imac", "apple laptop")
                if (appleMarkers.any { it in lower } || Regex("""\bapple\b""").containsMatchIn(lower)) {
                    return true
                }
            }

            val familyToBrands = listOf(
                "thinkpad" to setOf("lenovo"),
                "ideapad" to setOf("lenovo"),
                "yogabook" to setOf("lenovo"),
                "legion" to setOf("lenovo"),
                "pavilion" to setOf("hp"),
                "elitebook" to setOf("hp"),
                "probook" to setOf("hp"),
                "victus" to setOf("hp"),
                "spectre" to setOf("hp"),
                "inspiron" to setOf("dell"),
                "latitude" to setOf("dell"),
                "vostro" to setOf("dell"),
                "xps" to setOf("dell"),
                "alienware" to setOf("dell"),
                "optiplex" to setOf("dell"),
                "vivobook" to setOf("asus"),
                "zenbook" to setOf("asus"),
                "rog" to setOf("asus"),
                "expertbook" to setOf("asus"),
                "aspire" to setOf("acer"),
                "predator" to setOf("acer"),
                "travelmate" to setOf("acer"),
                "galaxy book" to setOf("samsung"),
                "surface laptop" to setOf("microsoft"),
                "surface pro" to setOf("microsoft"),
                "vaio" to setOf("sony", "vaio")
            )
            for ((lineToken, allowedBrands) in familyToBrands) {
                if (lineToken in lower && brandLower !in allowedBrands && lineToken !in laptop.name.lowercase()) {
                    return true
                }
            }
            return false
        }

        internal fun extractProductThumbnailUrlsForLaptop(
            html: String,
            baseUrl: String,
            laptop: Laptop,
            isSearchPage: Boolean = isStoreSearchPage(baseUrl),
            requirePositiveMatchOnSearchPage: Boolean = false
        ): List<String> {
            if (html.isBlank()) return emptyList()
            val parsedBase = baseUrl.toHttpUrlOrNull()
            val brandLower = laptop.brand.lowercase()
            val tokens = modelIdentityTokens(laptop)

            val results = LinkedHashSet<String>()

            // Inspect <img> tags with surrounding alt/title context first so mismatched brands (like MacBook Neo) are rejected cleanly.
            val imgTagRegex = Regex("""<img\b([^>]+)>""", RegexOption.IGNORE_CASE)
            val srcAttrRegex = Regex("""(?:data-old-hires|data-src|src)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            val altAttrRegex = Regex("""(?:alt|title|aria-label)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)

            for (match in imgTagRegex.findAll(html)) {
                val attrs = match.groupValues.getOrNull(1).orEmpty()
                val rawSrc = srcAttrRegex.find(attrs)?.groupValues?.getOrNull(1)
                    ?.trim()?.replace("&amp;", "&") ?: continue
                val altText = altAttrRegex.findAll(attrs).joinToString(" ") { it.groupValues[1] }.trim()
                val candidateInput = if (rawSrc.startsWith("//")) "https:$rawSrc" else rawSrc
                val resolved = if (parsedBase != null) {
                    parsedBase.resolve(candidateInput)?.toString()
                } else {
                    candidateInput
                } ?: continue

                if (!isValidProductImageCandidate(resolved)) continue
                val rawBefore = html.substring((match.range.first - 160).coerceAtLeast(0), match.range.first)
                val prevBoundary = maxOf(
                    rawBefore.lastIndexOf("</div>", ignoreCase = true),
                    rawBefore.lastIndexOf("</li>", ignoreCase = true),
                    rawBefore.lastIndexOf("</article>", ignoreCase = true),
                    rawBefore.lastIndexOf("</a>", ignoreCase = true)
                )
                val localBefore = if (prevBoundary >= 0) rawBefore.substring(prevBoundary) else rawBefore
                val rawAfter = html.substring(
                    (match.range.last + 1).coerceAtMost(html.length),
                    (match.range.last + 200).coerceAtMost(html.length)
                )
                val nextBoundary = listOf(
                    rawAfter.indexOf("</li>", ignoreCase = true),
                    rawAfter.indexOf("</article>", ignoreCase = true)
                ).filter { it >= 0 }.minOrNull() ?: rawAfter.length
                val localAfter = rawAfter.substring(0, nextBoundary)
                val surroundingRaw = "$localBefore $localAfter"
                val surroundingText = surroundingRaw.replace(Regex("<[^>]+>"), " ")
                val contextText = "$altText $resolved $surroundingRaw $surroundingText"
                if (hasConflictingBrandMention(contextText, laptop)) continue
                if (isAccessoryListingText(altText)) continue

                if (isSearchPage && requirePositiveMatchOnSearchPage) {
                    val lowerAlt = "$altText $surroundingRaw $surroundingText".lowercase()
                    val positiveHit = brandLower in lowerAlt || tokens.any { it in lowerAlt }
                    if (!positiveHit) continue
                }

                results.add(resolved)
                if (results.size >= 10) return results.toList()
            }

            if (!(isSearchPage && requirePositiveMatchOnSearchPage)) {
                val lowerHtml = html
                for (url in extractProductThumbnailUrls(html, baseUrl, isSearchPage)) {
                    val idx = lowerHtml.indexOf(url.substringBefore('?'))
                    val nearbyContext = if (idx >= 0) {
                        val s = (idx - 160).coerceAtLeast(0)
                        val e = (idx + 220).coerceAtMost(lowerHtml.length)
                        lowerHtml.substring(s, e)
                    } else {
                        ""
                    }
                    if (!hasConflictingBrandMention("$url $nearbyContext", laptop)) {
                        results.add(url)
                        if (results.size >= 10) break
                    }
                }
            }
            return results.toList()
        }

        internal fun extractProductThumbnailUrls(
            html: String,
            baseUrl: String,
            isSearchPage: Boolean = isStoreSearchPage(baseUrl)
        ): List<String> {
            if (html.isBlank()) return emptyList()

            val detailOnlyPatterns = listOf(
                // On product detail pages (never search pages!), OpenGraph/Twitter meta tags point to the main product hero photo.
                Regex("""<meta[^>]+property=["']og:image(?::secure_url)?["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
                Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:image(?::secure_url)?["']""", RegexOption.IGNORE_CASE),
                Regex("""<meta[^>]+name=["']twitter:image["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            )

            val productImagePatterns = listOf(
                // JSON-LD & Retailer high-res product images
                Regex("""data-old-hires=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
                Regex(""""image"\s*:\s*"((?:https?:)?//[^"]+\.(?:jpg|jpeg|png|webp)[^"]*)"""", RegexOption.IGNORE_CASE),
                Regex(""""image"\s*:\s*\[\s*"((?:https?:)?//[^"]+)"""", RegexOption.IGNORE_CASE),
                Regex(""""(https://m\.media-amazon\.com/images/I/[^"]+\.(?:jpg|jpeg|png|webp))"""", RegexOption.IGNORE_CASE),
                Regex("""<img[^>]+class=["'][^"']*(?:s-image|DByuf4|_396cs4|product|lazy|swiper)[^"']*["'][^>]+(?:src|data-src)=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
                Regex("""<img[^>]+(?:src|data-src)=["']([^"']+(?:media-amazon\.com/images/I/|rukminim|ssl-images-amazon|croma\.com/medias|reliancedigital\.in/medias|vijaysales|asus\.com|hp\.com|dell\.com|lenovo\.com|acer\.com)[^"']+)["']""", RegexOption.IGNORE_CASE),
                // Bing Images high-res metadata & Google Images embedded/encrypted thumbnails
                Regex("""murl&quot;:&quot;(https?://[^&]+)&quot;""", RegexOption.IGNORE_CASE),
                Regex("""\["(https?://[^"\s]+\.(?:jpg|jpeg|png|webp)(?:\?[^"\s]*)?)",\s*\d{3,4},\s*\d{3,4}\]""", RegexOption.IGNORE_CASE),
                Regex("""imgurl=(https?://[^&"\s]+)""", RegexOption.IGNORE_CASE),
                Regex("""src=["'](https://encrypted-tbn\d*\.gstatic\.com/images\?q=tbn:[^"']+)["']""", RegexOption.IGNORE_CASE),
                Regex("""<img[^>]+(?:src|data-src)=["'](https?://[^"']+\.(?:jpg|jpeg|png|webp)[^"']*)["']""", RegexOption.IGNORE_CASE)
            )

            val activePatterns = if (isSearchPage) {
                productImagePatterns
            } else {
                detailOnlyPatterns + productImagePatterns
            }

            val parsedBase = baseUrl.toHttpUrlOrNull()
            val results = LinkedHashSet<String>()

            for (pattern in activePatterns) {
                for (match in pattern.findAll(html)) {
                    val rawUrl = match.groupValues.getOrNull(1)
                        ?.trim()
                        ?.replace("&amp;", "&")
                        ?.replace("\\u003d", "=")
                        ?.replace("\\u0026", "&")
                        ?.replace("\\/", "/")
                        ?: continue
                    val candidateInput = if (rawUrl.startsWith("//")) "https:$rawUrl" else rawUrl
                    val resolved = if (parsedBase != null) {
                        parsedBase.resolve(candidateInput)?.toString()
                    } else {
                        candidateInput
                    } ?: continue

                    if (isValidProductImageCandidate(resolved)) {
                        results.add(resolved)
                        if (results.size >= 10) return results.toList()
                    }
                }
            }
            return results.toList()
        }

        internal fun isValidProductImageCandidate(url: String): Boolean {
            val lower = url.lowercase()
            if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
            val blockedTokens = listOf(
                ".svg",
                ".avif",
                ".heif",
                ".heic",
                "format=avif",
                "fm=avif",
                "f=avif",
                "favicon",
                "logo",
                "sprite",
                "icon",
                "badge",
                "banner",
                "promo",
                "hero-sale",
                "sale-banner",
                "amazon-prime",
                "placeholder",
                "no-image",
                "pixel",
                "1x1",
                "captcha",
                "fls-eu.amazon",
                "amazon-adsystem",
                "gstatic.com/images/branding",
                "google.com/images/branding",
                "accounts.google",
                "doubleclick.net",
                "blank.gif"
            )
            return blockedTokens.none { it in lower }
        }

        private fun accessoryIdentityTokens(accessory: Accessory): List<String> {
            val combined = "${accessory.brand} ${accessory.name} ${accessory.category.shortLabel}".lowercase()
            return Regex("[a-z0-9]{2,}")
                .findAll(combined)
                .map { it.value }
                .filter { it !in GENERIC_MODEL_STOPWORDS }
                .distinct()
                .toList()
        }

        internal fun isAccessoryDetailMatch(
            detailHtml: String,
            detailUrl: String,
            accessory: Accessory
        ): Boolean {
            val headingText = extractPageHeadingText(detailHtml, detailUrl)
            if (headingText.isBlank()) return true
            val tokens = accessoryIdentityTokens(accessory)
            val brandLower = accessory.brand.lowercase()
            val brandMatches = brandLower.length >= 2 && brandLower in headingText
            val tokenHits = tokens.count { it in headingText }
            return brandMatches || tokenHits >= 2
        }

        internal fun extractMatchingAccessoryDetailUrls(
            html: String,
            baseUrl: String,
            accessory: Accessory
        ): List<String> {
            val parsedBase = baseUrl.toHttpUrlOrNull() ?: return emptyList()
            val tokens = accessoryIdentityTokens(accessory)
            val brandLower = accessory.brand.lowercase()

            val anchorRegex = Regex(
                """<a\b([^>]*)href=["']([^"']*(?:/dp/[A-Z0-9]{10}|/p/itm|/product/[^"']+|/p/[^"']+)[^"']*)["']([^>]*)>(.*?)</a>""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            )
            val attrTextRegex = Regex("""(?:alt|title|aria-label)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            val scored = LinkedHashMap<String, Pair<String, Int>>()

            for (match in anchorRegex.findAll(html)) {
                val cleanHref = match.groupValues.getOrNull(2)?.trim()?.replace("&amp;", "&") ?: continue
                val resolved = parsedBase.resolve(cleanHref)?.toString() ?: continue
                if (!resolved.startsWith("http://") && !resolved.startsWith("https://")) continue
                val ctx = "${match.groupValues.getOrNull(1).orEmpty()} ${match.groupValues.getOrNull(3).orEmpty()} ${match.groupValues.getOrNull(4).orEmpty()}"
                val attrTexts = attrTextRegex.findAll(ctx).joinToString(" ") { it.groupValues[1] }
                val combined = "$resolved $attrTexts $ctx".replace(Regex("<[^>]+>"), " ").lowercase()
                val hits = tokens.count { it in combined }
                val brandHit = brandLower.length >= 2 && brandLower in combined
                if (!brandHit && hits == 0) continue
                val score = hits * 10 + if (brandHit) 12 else 0
                val prev = scored[resolved]
                if (prev == null || score > prev.second) {
                    scored[resolved] = resolved to score
                }
            }
            return scored.values.sortedByDescending { it.second }.map { it.first }
        }

        internal fun extractProductThumbnailUrlsForAccessory(
            html: String,
            baseUrl: String,
            accessory: Accessory,
            isSearchPage: Boolean = isStoreSearchPage(baseUrl),
            requirePositiveMatchOnSearchPage: Boolean = false
        ): List<String> {
            if (html.isBlank()) return emptyList()
            val parsedBase = baseUrl.toHttpUrlOrNull()
            val brandLower = accessory.brand.lowercase()
            val tokens = accessoryIdentityTokens(accessory)
            val results = LinkedHashSet<String>()

            val imgTagRegex = Regex("""<img\b([^>]+)>""", RegexOption.IGNORE_CASE)
            val srcAttrRegex = Regex("""(?:data-old-hires|data-src|src)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            val altAttrRegex = Regex("""(?:alt|title|aria-label)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)

            for (match in imgTagRegex.findAll(html)) {
                val attrs = match.groupValues.getOrNull(1).orEmpty()
                val rawSrc = srcAttrRegex.find(attrs)?.groupValues?.getOrNull(1)
                    ?.trim()?.replace("&amp;", "&") ?: continue
                val altText = altAttrRegex.findAll(attrs).joinToString(" ") { it.groupValues[1] }.trim()
                val candidateInput = if (rawSrc.startsWith("//")) "https:$rawSrc" else rawSrc
                val resolved = if (parsedBase != null) {
                    parsedBase.resolve(candidateInput)?.toString()
                } else {
                    candidateInput
                } ?: continue
                if (!isValidProductImageCandidate(resolved)) continue

                if (isSearchPage && requirePositiveMatchOnSearchPage) {
                    val lowerAlt = "$altText $resolved".lowercase()
                    val positiveHit = (brandLower.length >= 2 && brandLower in lowerAlt) ||
                        tokens.any { it in lowerAlt }
                    if (!positiveHit) continue
                }

                results.add(resolved)
                if (results.size >= 10) return results.toList()
            }

            if (!(isSearchPage && requirePositiveMatchOnSearchPage)) {
                for (url in extractProductThumbnailUrls(html, baseUrl, isSearchPage)) {
                    results.add(url)
                    if (results.size >= 10) break
                }
            }
            return results.toList()
        }
    }
}
