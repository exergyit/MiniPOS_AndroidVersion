package com.chaijunction.app.ui.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chaijunction.app.data.db.dao.InventoryWithDetails
import com.chaijunction.app.data.db.entities.CategoryEntity
import com.chaijunction.app.data.db.entities.ItemEntity
import com.chaijunction.app.data.repository.InventoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Spec Phase 2 — I1-6: InventoryViewModel.
 *
 * Surface required by the Inventory List (I1-2):
 *   - allItems          — every active item (Section 4.1 `getAllActiveItems`)
 *   - filteredItems     — `allItems` filtered by search query + selected category
 *   - lowStockItems     — variants where qty <= reorderLevel (Section 4.1 `getLowStockItems`)
 *   - categories        — every category (so the chip row can render)
 *   - inventoryRows     — per-variant qty + label + itemId, joined to its item
 *   - perItemTotalQty   — derived: itemId → sum of variant quantities (for the ItemCard)
 *
 * Inputs ([searchQuery], [selectedCategoryId]) are MutableStateFlows so the screen can update
 * them via simple setters; [filteredItems] rebuilds reactively via `combine`.
 *
 * `selectedCategoryId == null` ⇔ the "All" chip (no filter). Spec rule 4 — all state is StateFlow.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class InventoryViewModel @Inject constructor(
    private val inventoryRepository: InventoryRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow<Int?>(null)
    val selectedCategoryId: StateFlow<Int?> = _selectedCategoryId.asStateFlow()

    val categories: StateFlow<List<CategoryEntity>> =
        inventoryRepository.getAllCategories()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val allItems: StateFlow<List<ItemEntity>> =
        inventoryRepository.getAllActiveItems()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    /**
     * Reactive search: when the query changes, swap to `searchItems(query)`; when blank, fall
     * back to `getAllActiveItems()`. `flatMapLatest` cancels the previous Flow on every new query.
     */
    private val searchedItems: StateFlow<List<ItemEntity>> =
        _searchQuery
            .flatMapLatest { q ->
                if (q.isBlank()) inventoryRepository.getAllActiveItems()
                else inventoryRepository.searchItems(q.trim())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    /**
     * Final list shown by the Inventory List screen. Combines search-filtered items with the
     * category chip selection. Category filter is applied in-memory because Section 4.1 does not
     * expose a combined "search + category" query.
     */
    val filteredItems: StateFlow<List<ItemEntity>> =
        combine(searchedItems, _selectedCategoryId) { items, catId ->
            if (catId == null) items else items.filter { it.categoryId == catId }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val inventoryRows: StateFlow<List<InventoryWithDetails>> =
        inventoryRepository.getInventoryWithDetails()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val lowStockItems: StateFlow<List<InventoryWithDetails>> =
        inventoryRepository.getLowStockItems()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    /**
     * Spec Section 5 — Inventory List ItemCard:
     *   "current stock qty (sum across variants)".
     * Derived from [inventoryRows] keyed by itemId.
     */
    val perItemTotalQty: StateFlow<Map<Int, Double>> =
        inventoryRepository.getInventoryWithDetails()
            .map { rows ->
                rows.groupBy { it.itemId }.mapValues { entry -> entry.value.sumOf { it.quantity } }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyMap())

    /**
     * Spec Section 5 — ItemCard "low-stock warning icon if below reorderLevel".
     * Set of itemIds that have at least one variant under its reorder level.
     */
    val lowStockItemIds: StateFlow<Set<Int>> =
        inventoryRepository.getLowStockItems()
            .map { rows -> rows.map { it.itemId }.toSet() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptySet())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategoryFilter(categoryId: Int?) {
        _selectedCategoryId.value = categoryId
    }

    /** Spec Section 5 — Item Detail "Delete Item (soft delete — confirm dialog first)". */
    fun softDeleteItem(itemId: Int) {
        viewModelScope.launch { inventoryRepository.softDeleteItem(itemId) }
    }
}
