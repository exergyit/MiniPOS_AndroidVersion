package com.chaijunction.app.ui.purchase

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chaijunction.app.data.db.dao.InventoryWithDetails
import com.chaijunction.app.data.db.entities.SupplierEntity
import com.chaijunction.app.data.repository.InventoryRepository
import com.chaijunction.app.data.repository.PurchaseRepository
import com.chaijunction.app.domain.model.PurchaseLineItem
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
 * Spec Phase 3 — PU1-3 / PU1-4: New Purchase form + save.
 *
 * Form state:
 *   - supplierId   : nullable; user can also create a new supplier inline
 *   - date         : ms epoch; default = now
 *   - notes        : free text
 *   - lines        : dynamic list of [PurchaseLineDraft]
 *
 * Save:
 *   - Validates ≥ 1 line with `qty > 0` and `costPrice >= 0`
 *   - Calls [PurchaseRepository.savePurchase] which runs the spec-Section-4.2 transaction.
 */
data class PurchaseLineDraft(
    val variantId: Int,
    val itemName: String,
    val variantLabel: String,
    val unit: String,
    val qty: String = "",
    val costPrice: String = ""
) {
    fun isValid(): Boolean = (qty.toDoubleOrNull() ?: 0.0) > 0.0 && (costPrice.toDoubleOrNull() ?: -1.0) >= 0.0
    fun lineTotal(): Double = (qty.toDoubleOrNull() ?: 0.0) * (costPrice.toDoubleOrNull() ?: 0.0)
}

data class NewPurchaseFormState(
    val supplierId: Int? = null,
    val date: Long = System.currentTimeMillis(),
    val notes: String = "",
    val lines: List<PurchaseLineDraft> = emptyList()
)

sealed interface NewPurchaseSaveState {
    data object Idle : NewPurchaseSaveState
    data object Saving : NewPurchaseSaveState
    data class Success(val purchaseId: Int) : NewPurchaseSaveState
    data class Error(val message: String) : NewPurchaseSaveState
}

@HiltViewModel
class NewPurchaseViewModel @Inject constructor(
    private val purchaseRepository: PurchaseRepository,
    inventoryRepository: InventoryRepository
) : ViewModel() {

    private val _form = MutableStateFlow(NewPurchaseFormState())
    val form: StateFlow<NewPurchaseFormState> = _form.asStateFlow()

    private val _saveState = MutableStateFlow<NewPurchaseSaveState>(NewPurchaseSaveState.Idle)
    val saveState: StateFlow<NewPurchaseSaveState> = _saveState.asStateFlow()

    val suppliers: StateFlow<List<SupplierEntity>> =
        purchaseRepository.getAllSuppliers()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    /** All available variants for the picker (joined with item name + reorder for context). */
    val pickableVariants: StateFlow<List<InventoryWithDetails>> =
        inventoryRepository.getInventoryWithDetails()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun setSupplierId(id: Int?) { _form.value = _form.value.copy(supplierId = id) }
    fun setDate(ms: Long) { _form.value = _form.value.copy(date = ms) }
    fun setNotes(text: String) { _form.value = _form.value.copy(notes = text) }

    fun addLine(variant: InventoryWithDetails) {
        if (_form.value.lines.any { it.variantId == variant.variantId }) return
        _form.value = _form.value.copy(
            lines = _form.value.lines + PurchaseLineDraft(
                variantId = variant.variantId,
                itemName = variant.itemName,
                variantLabel = variant.label,
                unit = variant.unit
            )
        )
    }

    fun removeLine(index: Int) {
        val list = _form.value.lines.toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            _form.value = _form.value.copy(lines = list)
        }
    }

    fun updateLine(index: Int, transform: (PurchaseLineDraft) -> PurchaseLineDraft) {
        val list = _form.value.lines.toMutableList()
        if (index in list.indices) {
            list[index] = transform(list[index])
            _form.value = _form.value.copy(lines = list)
        }
    }

    /** Inline supplier creation from the picker. */
    fun addSupplierInline(name: String, phone: String, address: String, onCreated: (Int) -> Unit) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = purchaseRepository.addSupplier(
                SupplierEntity(name = name.trim(), phone = phone.trim(), address = address.trim())
            ).toInt()
            setSupplierId(id)
            onCreated(id)
        }
    }

    fun save() {
        val state = _form.value
        val validLines = state.lines.filter { it.isValid() }
        if (validLines.isEmpty()) {
            _saveState.value = NewPurchaseSaveState.Error("Add at least one line with qty > 0 and a cost price")
            return
        }
        _saveState.value = NewPurchaseSaveState.Saving
        viewModelScope.launch {
            try {
                val purchaseId = purchaseRepository.savePurchase(
                    supplierId = state.supplierId,
                    date = state.date,
                    notes = state.notes.trim(),
                    lineItems = validLines.map {
                        PurchaseLineItem(
                            variantId = it.variantId,
                            qty = it.qty.toDouble(),
                            costPrice = it.costPrice.toDouble()
                        )
                    }
                )
                _saveState.value = NewPurchaseSaveState.Success(purchaseId)
            } catch (t: Throwable) {
                Timber.e(t, "NewPurchaseViewModel.save failed")
                _saveState.value = NewPurchaseSaveState.Error(t.message ?: "Failed to save purchase")
            }
        }
    }

    fun consumeSaveState() { _saveState.value = NewPurchaseSaveState.Idle }
}
