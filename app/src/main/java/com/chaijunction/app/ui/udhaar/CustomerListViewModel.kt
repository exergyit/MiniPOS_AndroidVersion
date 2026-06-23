package com.chaijunction.app.ui.udhaar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chaijunction.app.data.db.entities.CustomerEntity
import com.chaijunction.app.data.repository.UdhaarRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Spec Phase 5 / U1-1, U1-2 — Customer list state.
 *
 * Streams customers ordered by `totalOutstanding DESC` (Section 3.7) and exposes a `searchQuery`
 * so the list can be filtered live. Add-customer is delegated to [UdhaarRepository.addCustomer].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CustomerListViewModel @Inject constructor(
    private val udhaarRepository: UdhaarRepository
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val customers: StateFlow<List<CustomerEntity>> = _query
        .flatMapLatest { q ->
            if (q.isBlank()) udhaarRepository.getAllCustomers()
            else udhaarRepository.searchCustomers(q)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setQuery(q: String) { _query.value = q }

    fun addCustomer(name: String, phone: String, onCreated: (Int) -> Unit = {}) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val id = udhaarRepository.addCustomer(trimmed, phone.trim()).toInt()
            onCreated(id)
        }
    }
}
