package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CachedStoreThumbnail
import com.example.data.LaptopCatalogRepository
import com.example.data.PriceDateHelper
import com.example.data.RetailerAggregator
import com.example.data.SavedLaptopsStore
import com.example.data.StoreThumbnailRepository
import com.example.data.ThumbnailEscalationRequest
import com.example.model.Accessory
import com.example.model.BatteryTier
import com.example.model.ChipBrand
import com.example.model.DisplayPanelFilter
import com.example.model.DurabilityTier
import com.example.model.FixabilityTier
import com.example.model.GraphicsType
import com.example.model.Laptop
import com.example.model.LaptopFilterState
import com.example.model.LaptopFormFactorFilter
import com.example.model.OsType
import com.example.model.RamSizeOption
import com.example.model.RamType
import com.example.model.RefreshRateFilter
import com.example.model.ReleaseGeneration
import com.example.model.ScreenSizeCategory
import com.example.model.SortOption
import com.example.model.StorageCapacityOption
import com.example.model.StorageType
import com.example.model.WeightTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LaptopFinderUiState(
    val filterState: LaptopFilterState = LaptopFilterState(),
    val sortOption: SortOption = SortOption.BEST_DEALS_FIRST,
    val selectedDateMillis: Long = PriceDateHelper.todayUtcMidnightMillis(),
    val todayDateMillis: Long = PriceDateHelper.todayUtcMidnightMillis(),
    val formattedSelectedDate: String = PriceDateHelper.formatDateLabel(PriceDateHelper.todayUtcMidnightMillis()),
    val isViewingToday: Boolean = true,
    val activeSaleWindowTag: String? = PriceDateHelper.saleWindowNameOrNull(PriceDateHelper.todayUtcMidnightMillis()),
    val allLaptopsForDate: List<Laptop> = LaptopCatalogRepository.allLaptops,
    val allLaptopsInBudget: List<Laptop> = LaptopCatalogRepository.allLaptops,
    val filteredLaptops: List<Laptop> = LaptopCatalogRepository.filterAndRankLaptops(
        LaptopFilterState(),
        SortOption.BEST_DEALS_FIRST
    ),
    val availableBrands: List<String> = LaptopCatalogRepository.availableBrands,
    val availableStores: List<String> = LaptopCatalogRepository.availableStores,
    val savedLaptops: List<Laptop> = emptyList(),
    val savedIds: Set<String> = emptySet(),
    val compareLaptops: List<Laptop> = emptyList(),
    val compareIds: List<String> = emptyList(),
    val storeThumbnails: Map<String, CachedStoreThumbnail> = emptyMap(),
    val fetchingThumbnailIds: Set<String> = emptySet(),
    val thumbnailVerificationErrors: Map<String, String> = emptyMap(),
    val thumbnailStatusNotes: Map<String, String> = emptyMap(),
    val thumbnailEscalationRequest: ThumbnailEscalationRequest? = null,
    val bestLaptopInBudget: Laptop? = RetailerAggregator.findBestOverallInBudget(LaptopCatalogRepository.allLaptops),
    val bestLaptopWinSummary: String = bestLaptopInBudget?.let { RetailerAggregator.bestOverallWinSummary(it) }.orEmpty(),
    val isBestOverallFromFallback: Boolean = false,
    val isCatUnlocked: Boolean = false,
    val isCatPopVisible: Boolean = false,
    val activeExtraFilterCount: Int = 0,
    val isDurabilityPrioritized: Boolean = true,
    val totalCatalogCount: Int = LaptopCatalogRepository.allLaptops.size
)

class LaptopFinderViewModel(application: Application) : AndroidViewModel(application) {

    private val savedStore = SavedLaptopsStore(application.applicationContext)
    private val thumbnailRepo = StoreThumbnailRepository.getInstance(application.applicationContext)

    private val todayUtcMillis = PriceDateHelper.todayUtcMidnightMillis()
    private val filterFlow = MutableStateFlow(LaptopFilterState())
    private val sortFlow = MutableStateFlow(SortOption.BEST_DEALS_FIRST)
    private val selectedDateFlow = MutableStateFlow(todayUtcMillis)
    private val compareIdsFlow = MutableStateFlow<List<String>>(emptyList())
    private val catUnlockedFlow = MutableStateFlow(false)
    private val catPopVisibleFlow = MutableStateFlow(false)

    private val catalogAwareControlsFlow = combine(
        filterFlow,
        sortFlow,
        selectedDateFlow,
        compareIdsFlow,
        LaptopCatalogRepository.catalogVersionFlow
    ) { filter, sort, selectedDate, compareIds, _ ->
        ControlSnapshot(filter, sort, selectedDate, compareIds)
    }

    private data class RankedCatalogSnapshot(
        val controls: ControlSnapshot,
        val dateCatalog: List<Laptop>,
        val inBudgetAll: List<Laptop>,
        val ranked: List<Laptop>,
        val savedIds: Set<String>,
        val savedList: List<Laptop>,
        val compareList: List<Laptop>,
        val bestOverall: Laptop?,
        val bestWinSummary: String,
        val isBestFallback: Boolean,
        val isToday: Boolean,
        val isCatUnlocked: Boolean,
        val isCatPopVisible: Boolean
    )

    // Compute catalog filtering & sorting on Default dispatcher, completely isolated from thumbnail emissions
    private val rankedCatalogFlow = combine(
        catalogAwareControlsFlow,
        savedStore.savedLaptopIdsFlow,
        catUnlockedFlow,
        catPopVisibleFlow
    ) { controls, savedIds, catUnlocked, catPopVisible ->
        val dateCatalog = LaptopCatalogRepository.getCatalogForDate(
            selectedUtcMillis = controls.selectedDateMillis,
            todayUtcMillis = todayUtcMillis
        )
        val ranked = LaptopCatalogRepository.filterAndRankLaptops(
            filter = controls.filter,
            sortOption = controls.sort,
            source = dateCatalog
        )
        val inBudgetAll = LaptopCatalogRepository.getAllLaptopsInBudget(
            minPrice = controls.filter.minPrice,
            maxPrice = controls.filter.maxPrice,
            sortOption = controls.sort,
            source = dateCatalog
        )
        val savedList = dateCatalog.filter { it.id in savedIds }
        val compareList = controls.compareIds.mapNotNull { id -> dateCatalog.find { it.id == id } }
        val isToday = PriceDateHelper.toEpochDay(controls.selectedDateMillis) ==
            PriceDateHelper.toEpochDay(todayUtcMillis)

        val isFallback = ranked.isEmpty() && inBudgetAll.isNotEmpty()
        val inBudgetPool = if (ranked.isNotEmpty()) ranked else inBudgetAll
        val bestOverall = RetailerAggregator.findBestOverallInBudget(inBudgetPool)

        RankedCatalogSnapshot(
            controls = controls,
            dateCatalog = dateCatalog,
            inBudgetAll = inBudgetAll,
            ranked = ranked,
            savedIds = savedIds,
            savedList = savedList,
            compareList = compareList,
            bestOverall = bestOverall,
            bestWinSummary = bestOverall?.let { RetailerAggregator.bestOverallWinSummary(it) }.orEmpty(),
            isBestFallback = isFallback,
            isToday = isToday,
            isCatUnlocked = catUnlocked,
            isCatPopVisible = catPopVisible
        )
    }.flowOn(Dispatchers.Default)

    private data class ThumbnailUiSnapshot(
        val storeThumbnails: Map<String, CachedStoreThumbnail>,
        val fetchingIds: Set<String>,
        val verificationErrors: Map<String, String>,
        val statusNotes: Map<String, String>,
        val escalationRequest: ThumbnailEscalationRequest?
    )

    private val thumbnailSnapshotFlow = combine(
        thumbnailRepo.thumbnailsFlow,
        thumbnailRepo.fetchingIdsFlow,
        thumbnailRepo.verificationErrorsFlow,
        thumbnailRepo.statusNotesFlow,
        thumbnailRepo.escalationRequestFlow
    ) { thumbnails, fetchingIds, verificationErrors, statusNotes, escalation ->
        ThumbnailUiSnapshot(
            storeThumbnails = thumbnails,
            fetchingIds = fetchingIds,
            verificationErrors = verificationErrors,
            statusNotes = statusNotes,
            escalationRequest = escalation
        )
    }

    val uiState: StateFlow<LaptopFinderUiState> = combine(
        rankedCatalogFlow,
        thumbnailSnapshotFlow
    ) { snapshot, thumbSnapshot ->
        val controls = snapshot.controls
        LaptopFinderUiState(
            filterState = controls.filter,
            sortOption = controls.sort,
            selectedDateMillis = controls.selectedDateMillis,
            todayDateMillis = todayUtcMillis,
            formattedSelectedDate = PriceDateHelper.formatDateLabel(controls.selectedDateMillis, todayUtcMillis),
            isViewingToday = snapshot.isToday,
            activeSaleWindowTag = PriceDateHelper.saleWindowNameOrNull(controls.selectedDateMillis),
            allLaptopsForDate = snapshot.dateCatalog,
            allLaptopsInBudget = snapshot.inBudgetAll,
            filteredLaptops = snapshot.ranked,
            availableBrands = LaptopCatalogRepository.availableBrands,
            availableStores = LaptopCatalogRepository.availableStores,
            savedLaptops = snapshot.savedList,
            savedIds = snapshot.savedIds,
            compareLaptops = snapshot.compareList,
            compareIds = controls.compareIds,
            storeThumbnails = thumbSnapshot.storeThumbnails,
            fetchingThumbnailIds = thumbSnapshot.fetchingIds,
            thumbnailVerificationErrors = thumbSnapshot.verificationErrors,
            thumbnailStatusNotes = thumbSnapshot.statusNotes,
            thumbnailEscalationRequest = thumbSnapshot.escalationRequest,
            bestLaptopInBudget = snapshot.bestOverall,
            bestLaptopWinSummary = snapshot.bestWinSummary,
            isBestOverallFromFallback = snapshot.isBestFallback,
            isCatUnlocked = snapshot.isCatUnlocked,
            isCatPopVisible = snapshot.isCatPopVisible,
            activeExtraFilterCount = LaptopCatalogRepository.countActiveExtraFilters(controls.filter),
            isDurabilityPrioritized = LaptopCatalogRepository.isBudgetAllowingDurability(controls.filter.maxPrice),
            totalCatalogCount = snapshot.dateCatalog.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LaptopFinderUiState(
            selectedDateMillis = todayUtcMillis,
            todayDateMillis = todayUtcMillis,
            formattedSelectedDate = PriceDateHelper.formatDateLabel(todayUtcMillis, todayUtcMillis),
            activeSaleWindowTag = PriceDateHelper.saleWindowNameOrNull(todayUtcMillis)
        )
    )

    private data class ControlSnapshot(
        val filter: LaptopFilterState,
        val sort: SortOption,
        val selectedDateMillis: Long,
        val compareIds: List<String>
    )

    fun submitCatCode(rawCode: String): Boolean {
        val matched = isCatSecretCode(rawCode)
        if (matched) {
            catUnlockedFlow.value = true
            catPopVisibleFlow.value = true
        }
        return matched
    }

    fun dismissCatPop() {
        catPopVisibleFlow.value = false
        filterFlow.update { current ->
            if (isCatSecretCode(current.searchQuery)) {
                current.copy(searchQuery = "")
            } else {
                current
            }
        }
    }

    fun selectPriceDate(utcMillis: Long) {
        selectedDateFlow.value = utcMillis
    }

    fun resetToToday() {
        selectedDateFlow.value = todayUtcMillis
    }

    fun ensureStoreThumbnail(laptop: Laptop) {
        thumbnailRepo.ensureThumbnailFromBestStore(laptop, forceRetry = false)
    }

    fun retryStoreThumbnail(laptop: Laptop) {
        thumbnailRepo.retryLaptopThumbnail(laptop)
    }

    fun ensureAccessoryThumbnail(accessory: Accessory) {
        thumbnailRepo.ensureAccessoryThumbnail(accessory, forceRetry = false)
    }

    fun retryAccessoryThumbnail(accessory: Accessory) {
        thumbnailRepo.retryAccessoryThumbnail(accessory)
    }

    fun dismissThumbnailEscalation() {
        thumbnailRepo.dismissThumbnailEscalation()
    }

    fun updateSearchQuery(query: String) {
        if (isCatSecretCode(query)) {
            catUnlockedFlow.value = true
            catPopVisibleFlow.value = true
        }
        filterFlow.update { it.copy(searchQuery = query) }
    }

    companion object {
        const val CAT_SECRET_CODE = "K1TTUU"
        fun isCatSecretCode(input: String): Boolean =
            input.trim().equals(CAT_SECRET_CODE, ignoreCase = true)
    }

    fun selectBrand(brand: String) {
        filterFlow.update { it.copy(selectedBrand = brand) }
    }

    fun selectFormFactor(formFactor: LaptopFormFactorFilter) {
        filterFlow.update { it.copy(formFactor = formFactor) }
    }

    fun selectReleaseGeneration(generation: ReleaseGeneration) {
        filterFlow.update { it.copy(releaseGeneration = generation) }
    }

    fun selectChipBrand(brand: ChipBrand) {
        filterFlow.update { it.copy(chipBrand = brand) }
    }

    fun updatePriceRange(minPrice: Int, maxPrice: Int) {
        val clampedMin = minPrice.coerceIn(
            LaptopCatalogRepository.CATALOG_MIN_PRICE,
            LaptopCatalogRepository.CATALOG_MAX_PRICE
        )
        val clampedMax = maxPrice.coerceIn(
            clampedMin,
            LaptopCatalogRepository.CATALOG_MAX_PRICE
        )
        filterFlow.update { it.copy(minPrice = clampedMin, maxPrice = clampedMax) }
    }

    fun selectRamSize(option: RamSizeOption) {
        filterFlow.update { it.copy(ramSize = option) }
    }

    fun selectRamType(type: RamType) {
        filterFlow.update { it.copy(ramType = type) }
    }

    fun selectStorageType(type: StorageType) {
        filterFlow.update { it.copy(storageType = type) }
    }

    fun selectStorageCapacity(option: StorageCapacityOption) {
        filterFlow.update { it.copy(storageCapacity = option) }
    }

    fun selectScreenSize(size: ScreenSizeCategory) {
        filterFlow.update { it.copy(screenSize = size) }
    }

    fun selectDisplayPanel(panel: DisplayPanelFilter) {
        filterFlow.update { it.copy(displayPanel = panel) }
    }

    fun selectRefreshRate(refreshRate: RefreshRateFilter) {
        filterFlow.update { it.copy(refreshRateTier = refreshRate) }
    }

    fun selectDurabilityTier(tier: DurabilityTier) {
        filterFlow.update { it.copy(durabilityTier = tier) }
    }

    fun selectFixabilityTier(tier: FixabilityTier) {
        filterFlow.update { it.copy(fixabilityTier = tier) }
    }

    fun selectWeightTier(weightTier: WeightTier) {
        filterFlow.update { it.copy(weightTier = weightTier) }
    }

    fun selectGraphicsType(graphics: GraphicsType) {
        filterFlow.update { it.copy(graphicsType = graphics) }
    }

    fun selectOsType(os: OsType) {
        filterFlow.update { it.copy(osType = os) }
    }

    fun selectBatteryTier(battery: BatteryTier) {
        filterFlow.update { it.copy(batteryTier = battery) }
    }

    fun selectStore(storeName: String) {
        filterFlow.update { it.copy(selectedStore = storeName) }
    }

    fun toggleInStockOnly(enabled: Boolean) {
        filterFlow.update { it.copy(inStockOnly = enabled) }
    }

    fun toggleUpgradeableRam(enabled: Boolean) {
        filterFlow.update { it.copy(onlyUpgradeableRam = enabled) }
    }

    fun toggleUpgradeableStorage(enabled: Boolean) {
        filterFlow.update { it.copy(onlyUpgradeableStorage = enabled) }
    }

    fun toggleTouchscreen(enabled: Boolean) {
        filterFlow.update { it.copy(onlyTouchscreen = enabled) }
    }

    fun toggleBacklitKeyboard(enabled: Boolean) {
        filterFlow.update { it.copy(onlyBacklitKeyboard = enabled) }
    }

    fun toggleThunderboltUsb4(enabled: Boolean) {
        filterFlow.update { it.copy(onlyThunderboltUsb4 = enabled) }
    }

    fun toggleFullPorts(enabled: Boolean) {
        filterFlow.update { it.copy(onlyFullPorts = enabled) }
    }

    fun toggleCopilotAiNpu(enabled: Boolean) {
        filterFlow.update { it.copy(onlyCopilotAiNpu = enabled) }
    }

    fun toggleSingleStoreListings(enabled: Boolean) {
        filterFlow.update { it.copy(onlySingleStoreListings = enabled) }
    }

    fun selectSortOption(option: SortOption) {
        sortFlow.value = option
    }

    fun resetAllFilters() {
        filterFlow.value = LaptopFilterState()
        sortFlow.value = SortOption.BEST_DEALS_FIRST
    }

    fun clearSpecsKeepBudget() {
        filterFlow.update { current ->
            LaptopFilterState(
                minPrice = current.minPrice,
                maxPrice = current.maxPrice
            )
        }
    }

    fun toggleSaved(laptopId: String) {
        viewModelScope.launch {
            savedStore.toggleSaved(laptopId)
        }
    }

    fun toggleCompare(laptopId: String): Boolean {
        val current = compareIdsFlow.value
        return if (laptopId in current) {
            compareIdsFlow.value = current - laptopId
            true
        } else if (current.size < 10) {
            compareIdsFlow.value = current + laptopId
            true
        } else {
            false
        }
    }

    fun clearCompare() {
        compareIdsFlow.value = emptyList()
    }
}
