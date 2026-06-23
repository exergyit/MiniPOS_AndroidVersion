package com.chaijunction.app.ui.purchase

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chaijunction.app.data.db.entities.SupplierEntity
import com.chaijunction.app.data.repository.PurchaseRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Spec Phase 3 — PU1-1: SupplierViewModel.
 *
 * No standalone SupplierRepository in spec Section 4; the Section-4.2 [PurchaseRepository] wraps
 * SupplierDao and exposes addSupplier / updateSupplier / deleteSupplier (parallel decision to
 * I1-1 with InventoryRepository's category methods).
 */
@HiltViewModel
class SupplierViewModel @Inject constructor(
    private val purchaseRepository: PurchaseRepository
) : ViewModel() {

    val suppliers: StateFlow<List<SupplierEntity>> =
        purchaseRepository.getAllSuppliers()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun addSupplier(name: String, phone: String, address: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            purchaseRepository.addSupplier(
                SupplierEntity(name = name.trim(), phone = phone.trim(), address = address.trim())
            )
        }
    }

    fun updateSupplier(supplier: SupplierEntity) {
        viewModelScope.launch { purchaseRepository.updateSupplier(supplier) }
    }

    fun deleteSupplier(supplier: SupplierEntity) {
        viewModelScope.launch { purchaseRepository.deleteSupplier(supplier) }
    }
}
