package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccessoryCatalogRepository
import com.example.model.Accessory
import com.example.model.AccessoryCartItem
import com.example.model.AccessoryCategory
import com.example.model.AccessorySortOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class AccessoriesUiState(
    val selectedCategory: AccessoryCategory = AccessoryCategory.ALL,
    val searchQuery: String = "",
    val selectedBrand: String = "All Brands",
    val sortOption: AccessorySortOption = AccessorySortOption.BEST_TRUSTED_VALUE,
    val maxPriceInr: Int = AccessoryCatalogRepository.ACCESSORY_MAX_PRICE,
    val accessories: List<Accessory> = emptyList(),
    val categoryCounts: Map<AccessoryCategory, Int> = emptyMap(),
    val availableBrands: List<String> = emptyList(),
    val totalCatalogCount: Int = 0,
    val cartItems: List<AccessoryCartItem> = emptyList(),
    val directCheckoutItems: List<AccessoryCartItem> = emptyList(),
    val isCheckoutOpen: Boolean = false,
    val isQuickBuyMode: Boolean = false,
    val selectedDetailAccessory: Accessory? = null
) {
    val cartQuantities: Map<String, Int>
        get() = cartItems.associate { it.accessory.id to it.quantity }

    val totalCartCount: Int
        get() = cartItems.sumOf { it.quantity }

    val totalCartPriceInr: Int
        get() = cartItems.sumOf { it.lineTotalInr }

    val checkoutTotalPriceInr: Int
        get() = directCheckoutItems.sumOf { it.lineTotalInr }

    val checkoutTotalItemCount: Int
        get() = directCheckoutItems.sumOf { it.quantity }

    val checkoutSavingsInr: Int
        get() = directCheckoutItems.sumOf { it.accessory.savingsVsCostliestTrusted * it.quantity }
}

class AccessoriesViewModel : ViewModel() {

    private data class FilterParams(
        val category: AccessoryCategory = AccessoryCategory.ALL,
        val searchQuery: String = "",
        val selectedBrand: String = "All Brands",
        val sortOption: AccessorySortOption = AccessorySortOption.BEST_TRUSTED_VALUE,
        val maxPriceInr: Int = AccessoryCatalogRepository.ACCESSORY_MAX_PRICE
    )

    private data class ModalState(
        val quickBuyAccessory: Accessory? = null,
        val isCartCheckoutOpen: Boolean = false,
        val detailAccessory: Accessory? = null
    )

    private val filterParams = MutableStateFlow(FilterParams())
    private val cartMap = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val modalState = MutableStateFlow(ModalState())

    val uiState: StateFlow<AccessoriesUiState> = combine(
        filterParams,
        cartMap,
        modalState
    ) { params, cart, modal ->
        val allItems = AccessoryCatalogRepository.allAccessories
        val byId = allItems.associateBy { it.id }

        val filtered = AccessoryCatalogRepository.filterAndSortAccessories(
            category = params.category,
            searchQuery = params.searchQuery,
            selectedBrand = params.selectedBrand,
            maxPriceInr = params.maxPriceInr,
            sortOption = params.sortOption,
            source = allItems
        )

        val resolvedCartItems = cart.mapNotNull { (id, qty) ->
            val acc = byId[id] ?: return@mapNotNull null
            if (qty <= 0) null else AccessoryCartItem(accessory = acc, quantity = qty)
        }

        val quickBuyAcc = modal.quickBuyAccessory
        val checkoutItems = when {
            quickBuyAcc != null -> listOf(AccessoryCartItem(accessory = quickBuyAcc, quantity = 1))
            modal.isCartCheckoutOpen -> resolvedCartItems
            else -> emptyList()
        }

        AccessoriesUiState(
            selectedCategory = params.category,
            searchQuery = params.searchQuery,
            selectedBrand = params.selectedBrand,
            sortOption = params.sortOption,
            maxPriceInr = params.maxPriceInr,
            accessories = filtered,
            categoryCounts = AccessoryCatalogRepository.categoryCounts,
            availableBrands = AccessoryCatalogRepository.availableBrands,
            totalCatalogCount = allItems.size,
            cartItems = resolvedCartItems,
            directCheckoutItems = checkoutItems,
            isCheckoutOpen = quickBuyAcc != null || modal.isCartCheckoutOpen,
            isQuickBuyMode = quickBuyAcc != null,
            selectedDetailAccessory = modal.detailAccessory
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AccessoriesUiState(
            accessories = AccessoryCatalogRepository.filterAndSortAccessories(),
            categoryCounts = AccessoryCatalogRepository.categoryCounts,
            availableBrands = AccessoryCatalogRepository.availableBrands,
            totalCatalogCount = AccessoryCatalogRepository.allAccessories.size
        )
    )

    fun selectCategory(category: AccessoryCategory) {
        filterParams.update { it.copy(category = category, selectedBrand = "All Brands") }
    }

    fun updateSearchQuery(query: String) {
        filterParams.update { it.copy(searchQuery = query) }
    }

    fun selectBrand(brand: String) {
        filterParams.update { it.copy(selectedBrand = brand) }
    }

    fun selectSortOption(option: AccessorySortOption) {
        filterParams.update { it.copy(sortOption = option) }
    }

    fun selectMaxPrice(priceInr: Int) {
        filterParams.update { it.copy(maxPriceInr = priceInr) }
    }

    fun resetFilters() {
        filterParams.value = FilterParams()
    }

    fun incrementCart(accessoryId: String) {
        cartMap.update { current ->
            val curQty = current[accessoryId] ?: 0
            current + (accessoryId to (curQty + 1).coerceAtMost(10))
        }
    }

    fun decrementCart(accessoryId: String) {
        cartMap.update { current ->
            val curQty = current[accessoryId] ?: 0
            if (curQty <= 1) {
                current - accessoryId
            } else {
                current + (accessoryId to (curQty - 1))
            }
        }
    }

    fun startDirectBuyNow(accessory: Accessory) {
        modalState.update {
            it.copy(
                quickBuyAccessory = accessory,
                isCartCheckoutOpen = false,
                detailAccessory = null
            )
        }
    }

    fun openCartCheckout() {
        if (cartMap.value.isNotEmpty()) {
            modalState.update {
                it.copy(
                    quickBuyAccessory = null,
                    isCartCheckoutOpen = true,
                    detailAccessory = null
                )
            }
        }
    }

    fun dismissCheckout() {
        modalState.update { it.copy(quickBuyAccessory = null, isCartCheckoutOpen = false) }
    }

    fun completeCheckoutAndClearCartIfNeeded(wasQuickBuy: Boolean) {
        if (!wasQuickBuy) {
            cartMap.value = emptyMap()
        }
        modalState.update { it.copy(quickBuyAccessory = null, isCartCheckoutOpen = false) }
    }

    fun openAccessoryDetail(accessory: Accessory) {
        modalState.update { it.copy(detailAccessory = accessory) }
    }

    fun dismissAccessoryDetail() {
        modalState.update { it.copy(detailAccessory = null) }
    }
}
