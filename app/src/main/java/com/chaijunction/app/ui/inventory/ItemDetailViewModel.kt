package com.chaijunction.app.ui.inventory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chaijunction.app.data.db.entities.CategoryEntity
import com.chaijunction.app.data.db.entities.ItemEntity
import com.chaijunction.app.data.db.entities.ItemVariantEntity
import com.chaijunction.app.data.repository.InventoryRepository
import com.chaijunction.app.navigation.NavRoutes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Spec Phase 2 — I1-4: Item Detail / Edit screen.
 *
 * Spec Section 5 — Item Detail:
 *   - Item name, category, GST rate, reorder level (all editable)
 *   - Thumbnail (tap to replace)
 *   - List of variants with label, unit, selling price (each editable inline) + Add Variant
 *   - Current stock per variant
 *   - Delete Item (soft delete with confirm)
 *
 * itemId is read from the nav arg via SavedStateHandle.
 */
data class ItemDetailUiState(
    val item: ItemEntity? = null,
    val variants: List<ItemVariantEntity> = emptyList(),
    val inventoryByVariant: Map<Int, Double> = emptyMap(),
    val categories: List<CategoryEntity> = emptyList()
)

@HiltViewModel
class ItemDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val inventoryRepository: InventoryRepository
) : ViewModel() {

    val itemId: Int = savedStateHandle.get<Int>(NavRoutes.ARG_ITEM_ID) ?: -1

    private val _item = MutableStateFlow<ItemEntity?>(null)
    private val variantsFlow = if (itemId > 0) inventoryRepository.getVariantsForItem(itemId) else flowOf(emptyList())
    private val inventoryFlow = inventoryRepository.getInventoryWithDetails()
    private val categoriesFlow = inventoryRepository.getAllCategories()

    val state: StateFlow<ItemDetailUiState> = combine(
        _item,
        variantsFlow,
        inventoryFlow,
        categoriesFlow
    ) { item, variants, inventory, categories ->
        ItemDetailUiState(
            item = item,
            variants = variants,
            inventoryByVariant = inventory.associate { it.variantId to it.quantity },
            categories = categories
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), ItemDetailUiState())

    private val _deleteState = MutableStateFlow(false)
    val deleted: StateFlow<Boolean> = _deleteState.asStateFlow()

    init { reloadItem() }

    private fun reloadItem() {
        if (itemId <= 0) return
        viewModelScope.launch {
            _item.value = inventoryRepository.getItemById(itemId)
        }
    }

    fun updateItem(transform: (ItemEntity) -> ItemEntity) {
        val current = _item.value ?: return
        val updated = transform(current)
        _item.value = updated
        viewModelScope.launch {
            try {
                inventoryRepository.updateItem(updated)
            } catch (t: Throwable) {
                Timber.e(t, "ItemDetailViewModel.updateItem failed")
            }
        }
    }

    fun updateVariant(variant: ItemVariantEntity) {
        viewModelScope.launch {
            try {
                inventoryRepository.updateVariant(variant)
            } catch (t: Throwable) {
                Timber.e(t, "ItemDetailViewModel.updateVariant failed")
            }
        }
    }

    fun addVariant(label: String, unit: String, sellingPrice: Double) {
        if (itemId <= 0 || label.isBlank() || sellingPrice <= 0.0) return
        viewModelScope.launch {
            inventoryRepository.addVariant(itemId, label.trim(), unit.trim(), sellingPrice)
        }
    }

    fun deleteVariant(variantId: Int) {
        viewModelScope.launch { inventoryRepository.softDeleteVariant(variantId) }
    }

    fun setImagePath(path: String?) {
        updateItem { it.copy(imagePath = path) }
    }

    /**
     * Spec — Delete Item: soft delete with confirm. Caller invokes after the confirm dialog.
     * Sets [deleted] = true so the screen can navigate back.
     */
    fun deleteItem() {
        if (itemId <= 0) return
        viewModelScope.launch {
            try {
                inventoryRepository.softDeleteItem(itemId)
                _deleteState.value = true
            } catch (t: Throwable) {
                Timber.e(t, "ItemDetailViewModel.deleteItem failed")
            }
        }
    }

    /** Helper exposed to the screen — convenience for the "current stock" line. */
    fun stockOf(variantId: Int, snapshot: ItemDetailUiState = state.value): Double =
        snapshot.inventoryByVariant[variantId] ?: 0.0

    /**
     * Re-read item after a category change, since `_item` is the source of truth for the form
     * fields. Not strictly needed because [updateItem] already mirrors changes, but keeps any
     * external mutations in sync.
     */
    @Suppress("unused")
    fun refresh() = reloadItem()
}
