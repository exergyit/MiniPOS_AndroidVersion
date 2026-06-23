package com.chaijunction.app.ui.udhaar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chaijunction.app.data.db.dao.LedgerEntryWithBill
import com.chaijunction.app.data.db.entities.CustomerEntity
import com.chaijunction.app.data.repository.UdhaarRepository
import com.chaijunction.app.navigation.NavRoutes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Spec Phase 5 / U1-3 + U1-4 — Customer detail (ledger view) state.
 *
 * Surfaces:
 *   - the customer (refreshed after every recordPayment so totalOutstanding stays live)
 *   - the ledger (CREDIT + PAYMENT entries, joined with bill numbers)
 *
 * `recordPayment` validates `amount <= totalOutstanding` upstream in [UdhaarRepository] and
 * surfaces failures via [paymentState] for the screen to show as a snackbar.
 */
data class CustomerDetailState(
    val customer: CustomerEntity? = null,
    val ledger: List<LedgerEntryWithBill> = emptyList()
)

sealed interface PaymentState {
    data object Idle : PaymentState
    data object Saving : PaymentState
    data object Success : PaymentState
    data class Error(val message: String) : PaymentState
}

@HiltViewModel
class CustomerDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val udhaarRepository: UdhaarRepository
) : ViewModel() {

    val customerId: Int = savedStateHandle.get<Int>(NavRoutes.ARG_CUSTOMER_ID) ?: -1

    private val _customer = MutableStateFlow<CustomerEntity?>(null)
    private val _paymentState = MutableStateFlow<PaymentState>(PaymentState.Idle)
    val paymentState: StateFlow<PaymentState> = _paymentState.asStateFlow()

    init { reloadCustomer() }

    val state: StateFlow<CustomerDetailState> = combine(
        _customer,
        udhaarRepository.getLedgerWithBills(customerId)
    ) { c, l -> CustomerDetailState(customer = c, ledger = l) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomerDetailState())

    private fun reloadCustomer() {
        viewModelScope.launch {
            _customer.value = udhaarRepository.getCustomerById(customerId)
        }
    }

    fun recordPayment(amount: Double, notes: String) {
        if (amount <= 0.0) {
            _paymentState.value = PaymentState.Error("Amount must be greater than 0")
            return
        }
        _paymentState.value = PaymentState.Saving
        viewModelScope.launch {
            try {
                udhaarRepository.recordPayment(customerId, amount, notes.trim())
                reloadCustomer()
                _paymentState.value = PaymentState.Success
            } catch (t: Throwable) {
                Timber.e(t, "recordPayment failed")
                _paymentState.value = PaymentState.Error(t.message ?: "Failed to record payment")
            }
        }
    }

    fun consumePaymentState() { _paymentState.value = PaymentState.Idle }
}
