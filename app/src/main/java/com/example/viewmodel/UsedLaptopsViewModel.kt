package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.UsedLaptopCatalogRepository
import com.example.model.UsedConditionGrade
import com.example.model.UsedLaptop
import com.example.model.UsedLaptopFilterState
import com.example.model.UsedLaptopSortOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class UsedLaptopsUiState(
    val filterState: UsedLaptopFilterState = UsedLaptopFilterState(),
    val allUsedCount: Int = 0,
    val filteredUsedLaptops: List<UsedLaptop> = emptyList(),
    val selectedDetailUsedLaptop: UsedLaptop? = null,
    val lowestUsedPriceInr: Int = 10490,
    val maxSavingsPercent: Int = 75
)

class UsedLaptopsViewModel(application: Application) : AndroidViewModel(application) {

    init {
        UsedLaptopCatalogRepository.init(application.applicationContext)
    }

    private val filterFlow = MutableStateFlow(UsedLaptopFilterState())
    private val selectedDetailIdFlow = MutableStateFlow<String?>(null)

    private val initialCatalog = UsedLaptopCatalogRepository.allUsedLaptops
    private val initialFiltered = UsedLaptopCatalogRepository.filterAndSort(UsedLaptopFilterState())

    val uiState: StateFlow<UsedLaptopsUiState> = combine(
        filterFlow,
        selectedDetailIdFlow
    ) { filter, detailId ->
        val all = UsedLaptopCatalogRepository.allUsedLaptops
        val filtered = UsedLaptopCatalogRepository.filterAndSort(filter)
        val detail = detailId?.let { UsedLaptopCatalogRepository.getById(it) }
        UsedLaptopsUiState(
            filterState = filter,
            allUsedCount = all.size,
            filteredUsedLaptops = filtered,
            selectedDetailUsedLaptop = detail,
            lowestUsedPriceInr = all.minOfOrNull { it.lowestUsedPrice } ?: 10490,
            maxSavingsPercent = all.maxOfOrNull { it.savingsVsNewPercent } ?: 75
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = UsedLaptopsUiState(
                filterState = UsedLaptopFilterState(),
                allUsedCount = initialCatalog.size,
                filteredUsedLaptops = initialFiltered,
                selectedDetailUsedLaptop = null,
                lowestUsedPriceInr = initialCatalog.minOfOrNull { it.lowestUsedPrice } ?: 10490,
                maxSavingsPercent = initialCatalog.maxOfOrNull { it.savingsVsNewPercent } ?: 75
            )
        )

    fun updateSearchQuery(query: String) {
        filterFlow.update { it.copy(searchQuery = query) }
    }

    fun selectConditionGrade(grade: UsedConditionGrade) {
        filterFlow.update { it.copy(conditionGrade = grade) }
    }

    fun selectMaxPrice(maxPriceInr: Int?) {
        filterFlow.update { it.copy(maxPriceInr = maxPriceInr) }
    }

    fun toggleTrustedOnly() {
        filterFlow.update { it.copy(onlyTrustedSellers = !it.onlyTrustedSellers) }
    }

    fun toggleEasyToFix() {
        filterFlow.update { it.copy(onlyEasyToFix = !it.onlyEasyToFix) }
    }

    fun selectSortOption(option: UsedLaptopSortOption) {
        filterFlow.update { it.copy(sortOption = option) }
    }

    fun resetFilters() {
        filterFlow.value = UsedLaptopFilterState()
    }

    fun openUsedDetail(usedLaptopId: String) {
        selectedDetailIdFlow.value = usedLaptopId
    }

    fun dismissUsedDetail() {
        selectedDetailIdFlow.value = null
    }
}
