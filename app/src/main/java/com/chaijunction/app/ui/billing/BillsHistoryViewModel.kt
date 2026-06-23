package com.chaijunction.app.ui.billing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chaijunction.app.data.db.dao.SaleWithItems
import com.chaijunction.app.data.db.entities.CustomerEntity
import com.chaijunction.app.data.repository.BillingRepository
import com.chaijunction.app.data.repository.UdhaarRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Spec Phase 4 / B1-6 — Saved Bills (history) screen state.
 *
 * Just streams every sale ordered by recency (DAO already sorts by `date DESC`) and a small
 * `customerNames` map for display.
 */
@HiltViewModel
class BillsHistoryViewModel @Inject constructor(
    private val billingRepository: BillingRepository,
    udhaarRepository: UdhaarRepository
) : ViewModel() {

    val bills: StateFlow<List<SaleWithItems>> =
        billingRepository.getAllSales()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val customerNames: StateFlow<Map<Int, String>> =
        udhaarRepository.getAllCustomers()
            .map { list -> list.associate { c: CustomerEntity -> c.id to c.name } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())
}
