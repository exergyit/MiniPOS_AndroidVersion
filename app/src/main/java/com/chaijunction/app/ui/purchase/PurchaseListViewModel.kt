package com.chaijunction.app.ui.purchase

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chaijunction.app.data.db.dao.PurchaseWithItems
import com.chaijunction.app.data.db.entities.SupplierEntity
import com.chaijunction.app.data.repository.PurchaseRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Spec Phase 3 — PU1-2: Purchase List screen ViewModel. */
@HiltViewModel
class PurchaseListViewModel @Inject constructor(
    private val purchaseRepository: PurchaseRepository
) : ViewModel() {

    val purchases: StateFlow<List<PurchaseWithItems>> =
        purchaseRepository.getAllPurchases()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val suppliers: StateFlow<List<SupplierEntity>> =
        purchaseRepository.getAllSuppliers()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    /** Map of supplierId → supplier name, used by the row to render the label. */
    val supplierNames: StateFlow<Map<Int, String>> =
        combine(suppliers, suppliers) { s, _ -> s.associate { it.id to it.name } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyMap())
}
