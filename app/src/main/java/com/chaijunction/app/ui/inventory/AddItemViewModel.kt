package com.chaijunction.app.ui.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.chaijunction.app.data.db.AppDatabase
import com.chaijunction.app.data.db.entities.CategoryEntity
import com.chaijunction.app.data.repository.InventoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Spec Phase 2 — I1-3: Add Item screen.
 *
 * Spec Section 5 — Add Item form fields:
 *   Name (required), Category (dropdown + "New Category"), GST Rate (0/5/12/18/28),
 *   Reorder Level (default 5), Thumbnail (optional), at least one variant (label + unit + price).
 *
 * On Save:
 *   1. Validate: name not empty, at least one variant with sellingPrice > 0
 *   2. Insert ItemEntity → itemId
 *   3. Insert ItemVariantEntity(s)
 *   4. Insert InventoryEntity(variantId, quantity=0) for each variant
 *
 * Steps 2-4 are wrapped in `db.withTransaction` even though spec rule 9 only mandates it for
 * Purchase / Bill / Payment — adding an item is also multi-step and should not leave orphan
 * variants if step 4 fails. (`addVariant` already inserts the InventoryEntity inside its body.)
 */
data class VariantDraft(
    val label: String = "",
    val unit: String = "",
    val sellingPrice: String = ""
)

data class AddItemFormState(
    val name: String = "",
    val categoryId: Int? = null,
    val gstRate: Double = 0.0,
    val reorderLevel: Int = 5,
    val imagePath: String? = null,
    val variants: List<VariantDraft> = listOf(VariantDraft())
)

sealed interface AddItemSaveState {
    data object Idle : AddItemSaveState
    data object Saving : AddItemSaveState
    data class Success(val itemId: Int) : AddItemSaveState
    data class Error(val message: String) : AddItemSaveState
}

@HiltViewModel
class AddItemViewModel @Inject constructor(
    private val db: AppDatabase,
    private val inventoryRepository: InventoryRepository
) : ViewModel() {

    private val _form = MutableStateFlow(AddItemFormState())
    val form: StateFlow<AddItemFormState> = _form.asStateFlow()

    private val _saveState = MutableStateFlow<AddItemSaveState>(AddItemSaveState.Idle)
    val saveState: StateFlow<AddItemSaveState> = _saveState.asStateFlow()

    val categories: StateFlow<List<CategoryEntity>> =
        inventoryRepository.getAllCategories()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun setName(value: String) { _form.value = _form.value.copy(name = value) }
    fun setCategoryId(id: Int?) { _form.value = _form.value.copy(categoryId = id) }
    fun setGstRate(value: Double) { _form.value = _form.value.copy(gstRate = value) }
    fun setReorderLevel(value: Int) { _form.value = _form.value.copy(reorderLevel = value.coerceAtLeast(0)) }
    fun setImagePath(path: String?) { _form.value = _form.value.copy(imagePath = path) }

    fun addVariantRow() {
        _form.value = _form.value.copy(variants = _form.value.variants + VariantDraft())
    }

    fun removeVariantRow(index: Int) {
        val list = _form.value.variants.toMutableList()
        if (list.size > 1 && index in list.indices) {
            list.removeAt(index)
            _form.value = _form.value.copy(variants = list)
        }
    }

    fun updateVariant(index: Int, transform: (VariantDraft) -> VariantDraft) {
        val list = _form.value.variants.toMutableList()
        if (index in list.indices) {
            list[index] = transform(list[index])
            _form.value = _form.value.copy(variants = list)
        }
    }

    /**
     * Spec — On Save validation: name not empty, ≥ 1 variant with `sellingPrice > 0`.
     * Returns a user-facing error string, or null if the form is valid.
     */
    private fun validate(state: AddItemFormState): String? {
        if (state.name.trim().isEmpty()) return "Item name is required"
        val validVariants = state.variants.filter { it.label.isNotBlank() && (it.sellingPrice.toDoubleOrNull() ?: 0.0) > 0.0 }
        if (validVariants.isEmpty()) return "At least one variant with label and price > 0 is required"
        return null
    }

    /** Add a category inline ("New Category" option in the dropdown). Returns the new id. */
    fun addCategoryInline(name: String, onResult: (Int) -> Unit) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val id = inventoryRepository.addCategory(CategoryEntity(name = trimmed)).toInt()
            setCategoryId(id)
            onResult(id)
        }
    }

    fun save() {
        val state = _form.value
        val err = validate(state)
        if (err != null) {
            _saveState.value = AddItemSaveState.Error(err)
            return
        }
        _saveState.value = AddItemSaveState.Saving
        viewModelScope.launch {
            try {
                val newId = db.withTransaction {
                    val itemId = inventoryRepository.addItem(
                        name = state.name.trim(),
                        categoryId = state.categoryId,
                        gstRate = state.gstRate,
                        imagePath = state.imagePath,
                        reorderLevel = state.reorderLevel
                    ).toInt()
                    state.variants
                        .filter { it.label.isNotBlank() && (it.sellingPrice.toDoubleOrNull() ?: 0.0) > 0.0 }
                        .forEach { v ->
                            inventoryRepository.addVariant(
                                itemId = itemId,
                                label = v.label.trim(),
                                unit = v.unit.trim(),
                                sellingPrice = v.sellingPrice.toDouble()
                            )
                        }
                    itemId
                }
                _saveState.value = AddItemSaveState.Success(newId)
            } catch (t: Throwable) {
                Timber.e(t, "AddItemViewModel.save failed")
                _saveState.value = AddItemSaveState.Error(t.message ?: "Failed to save item")
            }
        }
    }

    fun consumeSaveState() {
        _saveState.value = AddItemSaveState.Idle
    }
}
