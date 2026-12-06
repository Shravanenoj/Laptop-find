package com.example.data

import android.content.Context
import com.example.R
import com.example.model.APP_OWNER_EMAIL
import com.example.model.AccessoryOrder
import com.example.model.AccessoryOrderStatus
import com.example.model.AppUpgradeRequest
import com.example.model.AppUpgradeStatus
import com.example.model.LaptopPreOrder
import com.example.model.OwnerContactSettings
import com.example.model.OwnerMessage
import com.example.model.OwnerMessageSourcePage
import com.example.model.OwnerMessageStatus
import com.example.model.PreOrderStatus
import com.example.model.SavedPriceDate
import com.example.model.SubmittedLaptop
import com.example.model.UserAccountProfile
import com.example.model.isVerifiedOwnerEmail
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AccountRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with your Google or Gmail account first.")
    }

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val docPath = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Authenticated user mismatch." }
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()

            val safeDisplayName = user.displayName?.trim()?.takeIf { it.isNotBlank() }?.take(100)
                ?: user.email?.substringBefore('@')?.trim()?.takeIf { it.isNotBlank() }?.take(100)
                ?: "LaptopScout Buyer"
            val safeEmail = user.email?.trim()?.takeIf { it.isNotBlank() }?.take(254)

            if (!snapshot.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    if (safeEmail != null) put("email", safeEmail)
                    put("displayName", safeDisplayName)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            } else {
                val updatePayload = buildMap<String, Any> {
                    if (safeEmail != null) put("email", safeEmail)
                    put("displayName", safeDisplayName)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeProfile(userId: String): Flow<UserAccountProfile?> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || uid != userId) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserAccountProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeSavedDates(userId: String): Flow<List<SavedPriceDate>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/saved_dates"
        emitAll(
            db.collection("users").document(uid).collection("saved_dates")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedPriceDate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePreOrders(userId: String): Flow<List<LaptopPreOrder>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/pre_orders"
        emitAll(
            db.collection("users").document(uid).collection("pre_orders")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LaptopPreOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun savePriceDate(
        dateMillis: Long,
        dateLabel: String,
        laptopId: String? = null,
        laptopName: String? = null,
        targetPriceInr: Int? = null,
        note: String = ""
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saved_dates"
        return try {
            val uid = requireUserId()
            require(dateMillis > 0L) { "Please pick a valid date." }
            val trimmedLabel = dateLabel.trim().take(80)
            require(trimmedLabel.isNotEmpty()) { "Date label cannot be empty." }

            val cleanLaptopId = laptopId?.trim()?.takeIf { it.isNotEmpty() && VALID_ID_REGEX.matches(it) }?.take(120)
            val cleanLaptopName = laptopName?.trim()?.takeIf { it.isNotEmpty() }?.take(160)
            val cleanPrice = targetPriceInr?.toLong()?.takeIf { it in 0L..350_000_000L }
            val cleanNote = note.trim().take(200)

            val docRef = db.collection("users").document(uid).collection("saved_dates").document()
            docPath = docRef.path

            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "dateMillis" to dateMillis,
                "dateLabel" to trimmedLabel,
                "laptopId" to cleanLaptopId,
                "laptopName" to cleanLaptopName,
                "targetPriceInr" to cleanPrice,
                "note" to cleanNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedDate(dateId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saved_dates/$dateId"
        return try {
            val uid = requireUserId()
            require(VALID_ID_REGEX.matches(dateId)) { "Invalid saved date ID." }
            val docRef = db.collection("users").document(uid).collection("saved_dates").document(dateId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createPreOrder(
        laptopId: String,
        laptopName: String,
        companyName: String,
        storeName: String,
        priceInr: Int,
        targetDateMillis: Long,
        targetDateLabel: String,
        notes: String = ""
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/pre_orders"
        return try {
            val uid = requireUserId()
            require(VALID_ID_REGEX.matches(laptopId) && laptopId.length <= 120) {
                "Invalid laptop identifier."
            }
            val cleanLaptopName = laptopName.trim().take(160)
            val cleanCompany = companyName.trim().take(120)
            val cleanStore = storeName.trim().take(80)
            val cleanDateLabel = targetDateLabel.trim().take(80)
            val cleanNotes = notes.trim().take(300)

            require(cleanLaptopName.isNotEmpty()) { "Laptop name is required." }
            require(cleanCompany.isNotEmpty()) { "Company name is required." }
            require(cleanStore.isNotEmpty()) { "Please select a store." }
            require(priceInr in 1000..350_000_000) { "Invalid laptop price." }
            require(targetDateMillis > 0L && cleanDateLabel.isNotEmpty()) { "Please pick a target date." }

            val docRef = db.collection("users").document(uid).collection("pre_orders").document()
            docPath = docRef.path

            val payload = mapOf<String, Any>(
                "userId" to uid,
                "laptopId" to laptopId,
                "laptopName" to cleanLaptopName,
                "companyName" to cleanCompany,
                "storeName" to cleanStore,
                "priceInr" to priceInr.toLong(),
                "targetDateMillis" to targetDateMillis,
                "targetDateLabel" to cleanDateLabel,
                "status" to PreOrderStatus.RESERVED.name,
                "notes" to cleanNotes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelPreOrder(preOrderId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/pre_orders/$preOrderId"
        return try {
            val uid = requireUserId()
            require(VALID_ID_REGEX.matches(preOrderId)) { "Invalid pre-order ID." }
            val docRef = db.collection("users").document(uid).collection("pre_orders").document(preOrderId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to PreOrderStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePreOrder(preOrderId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/pre_orders/$preOrderId"
        return try {
            val uid = requireUserId()
            require(VALID_ID_REGEX.matches(preOrderId)) { "Invalid pre-order ID." }
            val docRef = db.collection("users").document(uid).collection("pre_orders").document(preOrderId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeAccessoryOrders(userId: String): Flow<List<AccessoryOrder>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/accessory_orders"
        emitAll(
            db.collection("users").document(uid).collection("accessory_orders")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AccessoryOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun placeAccessoryOrder(
        primaryAccessoryId: String,
        primaryAccessoryName: String,
        primaryStoreName: String,
        itemsSummary: String,
        storeSummary: String,
        itemCount: Int,
        totalPriceInr: Int,
        paymentMethod: String,
        shippingCity: String,
        gstInvoiceRequested: Boolean,
        buyerNote: String = ""
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/accessory_orders"
        return try {
            val uid = requireUserId()
            val cleanPrimaryId = primaryAccessoryId.trim()
            require(VALID_ID_REGEX.matches(cleanPrimaryId) && cleanPrimaryId.length <= 120) {
                "Invalid accessory identifier."
            }
            val cleanPrimaryName = primaryAccessoryName.trim().take(160)
            val cleanPrimaryStore = primaryStoreName.trim().take(80)
            val cleanItemsSummary = itemsSummary.trim().take(300)
            val cleanStoreSummary = storeSummary.trim().take(200)
            val cleanPayment = paymentMethod.trim().uppercase()
            val cleanCity = shippingCity.trim().take(160)
            val cleanNote = buyerNote.trim().take(300)

            require(cleanPrimaryName.isNotEmpty()) { "Accessory name is required." }
            require(cleanPrimaryStore.isNotEmpty()) { "Trusted store name is required." }
            require(cleanItemsSummary.isNotEmpty()) { "Order items summary is required." }
            require(cleanStoreSummary.isNotEmpty()) { "Store summary is required." }
            require(itemCount in 1..50) { "Order must contain 1 to 50 items." }
            require(totalPriceInr in 100..350_000_000) { "Invalid order total." }
            require(cleanPayment in ALLOWED_PAYMENT_METHODS) { "Unsupported payment method." }
            require(cleanCity.isNotEmpty()) { "Please enter your delivery city or PIN code." }

            val orderCode = "LS-${(100000..999999).random()}"
            val docRef = db.collection("users").document(uid).collection("accessory_orders").document()
            docPath = docRef.path

            val payload = mapOf<String, Any>(
                "userId" to uid,
                "orderCode" to orderCode,
                "itemsSummary" to cleanItemsSummary,
                "primaryAccessoryId" to cleanPrimaryId,
                "primaryAccessoryName" to cleanPrimaryName,
                "primaryStoreName" to cleanPrimaryStore,
                "storeSummary" to cleanStoreSummary,
                "itemCount" to itemCount.toLong(),
                "totalPriceInr" to totalPriceInr.toLong(),
                "paymentMethod" to cleanPayment,
                "shippingCity" to cleanCity,
                "gstInvoiceRequested" to gstInvoiceRequested,
                "buyerNote" to cleanNote,
                "status" to AccessoryOrderStatus.PLACED.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(orderCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelAccessoryOrder(orderId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/accessory_orders/$orderId"
        return try {
            val uid = requireUserId()
            require(VALID_ID_REGEX.matches(orderId)) { "Invalid order ID." }
            val docRef = db.collection("users").document(uid).collection("accessory_orders").document(orderId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to AccessoryOrderStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAccessoryOrder(orderId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/accessory_orders/$orderId"
        return try {
            val uid = requireUserId()
            require(VALID_ID_REGEX.matches(orderId)) { "Invalid order ID." }
            val docRef = db.collection("users").document(uid).collection("accessory_orders").document(orderId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeSubmittedLaptops(userId: String): Flow<List<SubmittedLaptop>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/submitted_laptops"
        emitAll(
            db.collection("users").document(uid).collection("submitted_laptops")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SubmittedLaptop::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveSubmittedLaptop(
        catalogLaptopId: String,
        laptopName: String,
        brand: String,
        chipModel: String,
        ramGb: Int,
        storageGb: Int,
        estimatedPriceInr: Int,
        singleCoreScore: Int,
        multiCoreScore: Int,
        gpuScore: Int,
        aiReviewSummary: String,
        upgradeVerdictText: String,
        storeLinksSummary: String,
        primaryStoreUrl: String,
        addedToCatalog: Boolean
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/submitted_laptops"
        return try {
            val uid = requireUserId()
            val cleanCatalogId = catalogLaptopId.trim().take(120)
            require(VALID_ID_REGEX.matches(cleanCatalogId) && cleanCatalogId.isNotEmpty()) {
                "Invalid catalog laptop ID."
            }
            val cleanName = laptopName.trim().take(160)
            val cleanBrand = brand.trim().take(60)
            val cleanChip = chipModel.trim().take(120)
            val cleanReview = aiReviewSummary.trim().take(500)
            val cleanVerdict = upgradeVerdictText.trim().take(250)
            val cleanLinks = storeLinksSummary.trim().take(600)
            val cleanUrl = primaryStoreUrl.trim().take(300)

            require(cleanName.isNotEmpty()) { "Laptop name is required." }
            require(cleanBrand.isNotEmpty()) { "Brand is required." }
            require(cleanChip.isNotEmpty()) { "Processor is required." }
            require(ramGb in 1..256) { "RAM must be 1–256 GB." }
            require(storageGb in 32..16384) { "Storage must be 32–16384 GB." }
            require(estimatedPriceInr in 1000..350_000_000) { "Estimated price must be ₹1,000–₹35 Crore." }
            require(singleCoreScore in 0..15000) { "Single-core score out of range." }
            require(multiCoreScore in 0..80000) { "Multi-core score out of range." }
            require(gpuScore in 0..60000) { "GPU score out of range." }
            require(cleanReview.isNotEmpty()) { "AI review summary required." }
            require(cleanVerdict.isNotEmpty()) { "Upgrade verdict required." }
            require(cleanLinks.isNotEmpty()) { "Store links summary required." }
            require(cleanUrl.length >= 8) { "Primary store URL required." }

            val docRef = db.collection("users").document(uid).collection("submitted_laptops").document()
            docPath = docRef.path

            val payload = mapOf<String, Any>(
                "userId" to uid,
                "catalogLaptopId" to cleanCatalogId,
                "laptopName" to cleanName,
                "brand" to cleanBrand,
                "chipModel" to cleanChip,
                "ramGb" to ramGb.toLong(),
                "storageGb" to storageGb.toLong(),
                "estimatedPriceInr" to estimatedPriceInr.toLong(),
                "singleCoreScore" to singleCoreScore.toLong(),
                "multiCoreScore" to multiCoreScore.toLong(),
                "gpuScore" to gpuScore.toLong(),
                "aiReviewSummary" to cleanReview,
                "upgradeVerdictText" to cleanVerdict,
                "storeLinksSummary" to cleanLinks,
                "primaryStoreUrl" to cleanUrl,
                "addedToCatalog" to addedToCatalog,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markSubmittedLaptopAdded(submissionId: String, added: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/submitted_laptops/$submissionId"
        return try {
            val uid = requireUserId()
            require(VALID_ID_REGEX.matches(submissionId)) { "Invalid submission ID." }
            val docRef = db.collection("users").document(uid).collection("submitted_laptops").document(submissionId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "addedToCatalog" to added,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSubmittedLaptop(submissionId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/submitted_laptops/$submissionId"
        return try {
            val uid = requireUserId()
            require(VALID_ID_REGEX.matches(submissionId)) { "Invalid submission ID." }
            val docRef = db.collection("users").document(uid).collection("submitted_laptops").document(submissionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeAppUpgrades(userId: String): Flow<List<AppUpgradeRequest>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/app_upgrades"
        emitAll(
            db.collection("users").document(uid).collection("app_upgrades")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AppUpgradeRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveAppUpgrade(
        userIdea: String,
        realComputerConfirmed: Boolean,
        realComputerName: String,
        manufacturer: String,
        verificationNote: String,
        nextDayPlan: String
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/app_upgrades"
        return try {
            val uid = requireUserId()
            val cleanIdea = userIdea.trim().take(500)
            val cleanName = realComputerName.trim().take(160)
            val cleanBrand = manufacturer.trim().take(80)
            val cleanNote = verificationNote.trim().take(500)
            val cleanPlan = nextDayPlan.trim().take(800)

            require(cleanIdea.isNotEmpty()) { "Please describe what you want to upgrade." }
            require(cleanName.isNotEmpty()) { "Computer name is required." }
            require(cleanBrand.isNotEmpty()) { "Manufacturer is required." }
            require(cleanNote.isNotEmpty()) { "Verification note is required." }
            require(cleanPlan.isNotEmpty()) { "Next-day plan is required." }

            val status = if (realComputerConfirmed) {
                AppUpgradeStatus.READY_NEXT_DAY.name
            } else {
                AppUpgradeStatus.NEEDS_REAL_COMPUTER.name
            }

            val docRef = db.collection("users").document(uid).collection("app_upgrades").document()
            docPath = docRef.path

            val payload = mapOf<String, Any>(
                "userId" to uid,
                "userIdea" to cleanIdea,
                "realComputerConfirmed" to realComputerConfirmed,
                "realComputerName" to cleanName,
                "manufacturer" to cleanBrand,
                "verificationNote" to cleanNote,
                "nextDayPlan" to cleanPlan,
                "status" to status,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markAppUpgradeApplied(upgradeId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/app_upgrades/$upgradeId"
        return try {
            val uid = requireUserId()
            require(VALID_ID_REGEX.matches(upgradeId)) { "Invalid upgrade ID." }
            val docRef = db.collection("users").document(uid).collection("app_upgrades").document(upgradeId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to AppUpgradeStatus.APPLIED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAppUpgrade(upgradeId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/app_upgrades/$upgradeId"
        return try {
            val uid = requireUserId()
            require(VALID_ID_REGEX.matches(upgradeId)) { "Invalid upgrade ID." }
            val docRef = db.collection("users").document(uid).collection("app_upgrades").document(upgradeId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun isCurrentUserAppOwner(): Boolean {
        val user = auth.currentUser
        return isVerifiedOwnerEmail(user?.email, user?.isEmailVerified == true)
    }

    fun observeOwnerMessages(userId: String): Flow<List<OwnerMessage>> = flow {
        val user = auth.currentUser
        val uid = user?.uid
        if (uid.isNullOrBlank() || uid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "owner_messages"
        val query = if (isCurrentUserAppOwner()) {
            db.collection("owner_messages")
        } else {
            db.collection("owner_messages").whereEqualTo("senderUserId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OwnerMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendOwnerMessage(
        subject: String,
        message: String,
        sourcePage: OwnerMessageSourcePage,
        itemId: String? = null,
        itemName: String? = null
    ): Result<String> {
        var docPath = "owner_messages"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Please sign in with Google/Gmail first.")
            val uid = user.uid
            val cleanSubject = subject.trim().take(160)
            val cleanMessage = message.trim().take(1000)
            require(cleanSubject.isNotEmpty()) { "Please enter a short subject." }
            require(cleanMessage.isNotEmpty()) { "Please enter a message for the owner." }

            val cleanEmail = user.email?.trim()?.take(254).orEmpty()
            val cleanSenderName = (user.displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: cleanEmail.substringBefore('@').takeIf { it.isNotBlank() }
                ?: "LaptopScout Buyer").take(120)
            val cleanItemId = itemId?.trim()?.takeIf { it.isNotBlank() && VALID_ID_REGEX.matches(it) }?.take(120)
            val cleanItemName = itemName?.trim()?.takeIf { it.isNotBlank() }?.take(160)

            val docRef = db.collection("owner_messages").document()
            docPath = docRef.path

            val payload = buildMap<String, Any> {
                put("senderUserId", uid)
                put("senderEmail", cleanEmail)
                put("senderName", cleanSenderName)
                put("subject", cleanSubject)
                put("message", cleanMessage)
                if (cleanItemId != null) put("itemId", cleanItemId)
                if (cleanItemName != null) put("itemName", cleanItemName)
                put("sourcePage", sourcePage.name)
                put("status", OwnerMessageStatus.OPEN.name)
                put("ownerReply", "")
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun replyOrResolveOwnerMessage(
        messageId: String,
        ownerReply: String,
        status: OwnerMessageStatus
    ): Result<Unit> {
        var docPath = "owner_messages/$messageId"
        return try {
            require(isCurrentUserAppOwner()) { "Only verified app owner can reply or resolve." }
            require(VALID_ID_REGEX.matches(messageId)) { "Invalid message ID." }
            val docRef = db.collection("owner_messages").document(messageId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "ownerReply" to ownerReply.trim().take(1000),
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteOwnerMessage(messageId: String): Result<Unit> {
        var docPath = "owner_messages/$messageId"
        return try {
            requireUserId()
            require(VALID_ID_REGEX.matches(messageId)) { "Invalid message ID." }
            val docRef = db.collection("owner_messages").document(messageId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeOwnerContact(userId: String): Flow<OwnerContactSettings?> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || uid != userId || !isCurrentUserAppOwner()) {
            emit(null)
            return@flow
        }
        val path = "app_settings/owner_contact"
        emitAll(
            db.collection("app_settings").document("owner_contact")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        OwnerContactSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && isCurrentUserAppOwner()) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveOwnerPhoneNumber(
        personalPhone: String,
        smsForwardEnabled: Boolean
    ): Result<Unit> {
        val docPath = "app_settings/owner_contact"
        return try {
            require(isCurrentUserAppOwner()) { "Only verified app owner can update personal phone settings." }
            val cleanPhone = personalPhone.trim().take(24)
            db.collection("app_settings").document("owner_contact")
                .set(
                    mapOf(
                        "ownerEmail" to APP_OWNER_EMAIL,
                        "personalPhone" to cleanPhone,
                        "smsForwardEnabled" to smsForwardEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private companion object {
        val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
        val ALLOWED_PAYMENT_METHODS = setOf("UPI", "CARD", "COD", "NETBANKING")
    }
}
