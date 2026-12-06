package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountRepository
import com.example.model.AccessoryOrder
import com.example.model.AppUpgradeRequest
import com.example.model.LaptopPreOrder
import com.example.model.OwnerContactSettings
import com.example.model.OwnerMessage
import com.example.model.OwnerMessageSourcePage
import com.example.model.OwnerMessageStatus
import com.example.model.SavedPriceDate
import com.example.model.SubmittedLaptop
import com.example.model.UserAccountProfile
import com.example.model.isVerifiedOwnerEmail
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface FirestoreUiState<out T> {
    data object Loading : FirestoreUiState<Nothing>
    data class Success<T>(val data: T) : FirestoreUiState<T>
    data class Error(val message: String) : FirestoreUiState<Nothing>
}

class AccountViewModel(
    private val repository: AccountRepository,
    private val currentUserId: String,
    currentUser: FirebaseUser
) : ViewModel() {

    val isVerifiedOwner: Boolean = isVerifiedOwnerEmail(currentUser.email, currentUser.isEmailVerified)

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    val profileState: StateFlow<FirestoreUiState<UserAccountProfile?>> =
        repository.observeProfile(currentUserId)
            .map<UserAccountProfile?, FirestoreUiState<UserAccountProfile?>> { FirestoreUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing profile", rootError)
                emit(FirestoreUiState.Error(rootError.localizedMessage ?: "Failed to load account profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = FirestoreUiState.Loading
            )

    val savedDatesState: StateFlow<FirestoreUiState<List<SavedPriceDate>>> =
        repository.observeSavedDates(currentUserId)
            .map<List<SavedPriceDate>, FirestoreUiState<List<SavedPriceDate>>> { FirestoreUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing saved dates", rootError)
                emit(FirestoreUiState.Error(rootError.localizedMessage ?: "Failed to load saved dates"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = FirestoreUiState.Loading
            )

    val preOrdersState: StateFlow<FirestoreUiState<List<LaptopPreOrder>>> =
        repository.observePreOrders(currentUserId)
            .map<List<LaptopPreOrder>, FirestoreUiState<List<LaptopPreOrder>>> { FirestoreUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing pre-orders", rootError)
                emit(FirestoreUiState.Error(rootError.localizedMessage ?: "Failed to load pre-orders"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = FirestoreUiState.Loading
            )

    val accessoryOrdersState: StateFlow<FirestoreUiState<List<AccessoryOrder>>> =
        repository.observeAccessoryOrders(currentUserId)
            .map<List<AccessoryOrder>, FirestoreUiState<List<AccessoryOrder>>> { FirestoreUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing accessory orders", rootError)
                emit(FirestoreUiState.Error(rootError.localizedMessage ?: "Failed to load accessory orders"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = FirestoreUiState.Loading
            )

    val submittedLaptopsState: StateFlow<FirestoreUiState<List<SubmittedLaptop>>> =
        repository.observeSubmittedLaptops(currentUserId)
            .map<List<SubmittedLaptop>, FirestoreUiState<List<SubmittedLaptop>>> { FirestoreUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing submitted laptops", rootError)
                emit(FirestoreUiState.Error(rootError.localizedMessage ?: "Failed to load submitted laptops"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = FirestoreUiState.Loading
            )

    val appUpgradesState: StateFlow<FirestoreUiState<List<AppUpgradeRequest>>> =
        repository.observeAppUpgrades(currentUserId)
            .map<List<AppUpgradeRequest>, FirestoreUiState<List<AppUpgradeRequest>>> { FirestoreUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing app upgrades", rootError)
                emit(FirestoreUiState.Error(rootError.localizedMessage ?: "Failed to load app upgrade plans"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = FirestoreUiState.Loading
            )

    val ownerMessagesState: StateFlow<FirestoreUiState<List<OwnerMessage>>> =
        repository.observeOwnerMessages(currentUserId)
            .map<List<OwnerMessage>, FirestoreUiState<List<OwnerMessage>>> { FirestoreUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing owner messages", rootError)
                emit(FirestoreUiState.Error(rootError.localizedMessage ?: "Failed to load owner messages"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = FirestoreUiState.Loading
            )

    val ownerContactState: StateFlow<FirestoreUiState<OwnerContactSettings?>> =
        repository.observeOwnerContact(currentUserId)
            .map<OwnerContactSettings?, FirestoreUiState<OwnerContactSettings?>> { FirestoreUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing owner contact settings", rootError)
                emit(FirestoreUiState.Error(rootError.localizedMessage ?: "Failed to load owner contact"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = FirestoreUiState.Loading
            )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUser)
        }
    }

    fun saveDate(
        dateMillis: Long,
        dateLabel: String,
        laptopId: String? = null,
        laptopName: String? = null,
        targetPriceInr: Int? = null,
        note: String = "",
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                val result = repository.savePriceDate(
                    dateMillis = dateMillis,
                    dateLabel = dateLabel,
                    laptopId = laptopId,
                    laptopName = laptopName,
                    targetPriceInr = targetPriceInr,
                    note = note
                )
                onResult(result)
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun deleteSavedDate(dateId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                onResult(repository.deleteSavedDate(dateId))
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun createPreOrder(
        laptopId: String,
        laptopName: String,
        companyName: String,
        storeName: String,
        priceInr: Int,
        targetDateMillis: Long,
        targetDateLabel: String,
        notes: String = "",
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                val result = repository.createPreOrder(
                    laptopId = laptopId,
                    laptopName = laptopName,
                    companyName = companyName,
                    storeName = storeName,
                    priceInr = priceInr,
                    targetDateMillis = targetDateMillis,
                    targetDateLabel = targetDateLabel,
                    notes = notes
                )
                onResult(result)
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun cancelPreOrder(preOrderId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                onResult(repository.cancelPreOrder(preOrderId))
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun deletePreOrder(preOrderId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                onResult(repository.deletePreOrder(preOrderId))
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun placeAccessoryOrder(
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
        buyerNote: String = "",
        onResult: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                val result = repository.placeAccessoryOrder(
                    primaryAccessoryId = primaryAccessoryId,
                    primaryAccessoryName = primaryAccessoryName,
                    primaryStoreName = primaryStoreName,
                    itemsSummary = itemsSummary,
                    storeSummary = storeSummary,
                    itemCount = itemCount,
                    totalPriceInr = totalPriceInr,
                    paymentMethod = paymentMethod,
                    shippingCity = shippingCity,
                    gstInvoiceRequested = gstInvoiceRequested,
                    buyerNote = buyerNote
                )
                onResult(result)
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun cancelAccessoryOrder(orderId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                onResult(repository.cancelAccessoryOrder(orderId))
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun deleteAccessoryOrder(orderId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                onResult(repository.deleteAccessoryOrder(orderId))
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun saveSubmittedLaptop(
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
        addedToCatalog: Boolean,
        onResult: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                onResult(
                    repository.saveSubmittedLaptop(
                        catalogLaptopId = catalogLaptopId,
                        laptopName = laptopName,
                        brand = brand,
                        chipModel = chipModel,
                        ramGb = ramGb,
                        storageGb = storageGb,
                        estimatedPriceInr = estimatedPriceInr,
                        singleCoreScore = singleCoreScore,
                        multiCoreScore = multiCoreScore,
                        gpuScore = gpuScore,
                        aiReviewSummary = aiReviewSummary,
                        upgradeVerdictText = upgradeVerdictText,
                        storeLinksSummary = storeLinksSummary,
                        primaryStoreUrl = primaryStoreUrl,
                        addedToCatalog = addedToCatalog
                    )
                )
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun markSubmittedLaptopAdded(submissionId: String, added: Boolean, onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                onResult(repository.markSubmittedLaptopAdded(submissionId, added))
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun deleteSubmittedLaptop(submissionId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                onResult(repository.deleteSubmittedLaptop(submissionId))
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun saveAppUpgrade(
        userIdea: String,
        realComputerConfirmed: Boolean,
        realComputerName: String,
        manufacturer: String,
        verificationNote: String,
        nextDayPlan: String,
        onResult: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                onResult(
                    repository.saveAppUpgrade(
                        userIdea = userIdea,
                        realComputerConfirmed = realComputerConfirmed,
                        realComputerName = realComputerName,
                        manufacturer = manufacturer,
                        verificationNote = verificationNote,
                        nextDayPlan = nextDayPlan
                    )
                )
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun markAppUpgradeApplied(upgradeId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                onResult(repository.markAppUpgradeApplied(upgradeId))
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun deleteAppUpgrade(upgradeId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                onResult(repository.deleteAppUpgrade(upgradeId))
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun sendOwnerMessage(
        subject: String,
        message: String,
        sourcePage: OwnerMessageSourcePage,
        itemId: String? = null,
        itemName: String? = null,
        onResult: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                onResult(
                    repository.sendOwnerMessage(
                        subject = subject,
                        message = message,
                        sourcePage = sourcePage,
                        itemId = itemId,
                        itemName = itemName
                    )
                )
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun replyOrResolveOwnerMessage(
        messageId: String,
        ownerReply: String,
        status: OwnerMessageStatus,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                onResult(repository.replyOrResolveOwnerMessage(messageId, ownerReply, status))
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun deleteOwnerMessage(messageId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                onResult(repository.deleteOwnerMessage(messageId))
            } finally {
                _isMutating.value = false
            }
        }
    }

    fun saveOwnerPhoneNumber(
        personalPhone: String,
        smsForwardEnabled: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            try {
                onResult(repository.saveOwnerPhoneNumber(personalPhone, smsForwardEnabled))
            } finally {
                _isMutating.value = false
            }
        }
    }

    private companion object {
        const val TAG = "AccountVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
