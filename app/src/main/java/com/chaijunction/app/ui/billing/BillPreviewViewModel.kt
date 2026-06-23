package com.chaijunction.app.ui.billing

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chaijunction.app.data.db.dao.SaleLineDetails
import com.chaijunction.app.data.db.entities.CustomerEntity
import com.chaijunction.app.data.db.entities.SaleEntity
import com.chaijunction.app.data.repository.BillingRepository
import com.chaijunction.app.data.repository.SettingsRepository
import com.chaijunction.app.data.settings.SettingsKeys
import com.chaijunction.app.navigation.NavRoutes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Spec Phase 4 / B1-4 — Bill preview screen state.
 *
 * Reads a saved sale by `billNumber` (nav arg). Provides the sale, its line details (joined to
 * variants/items for display), the customer (if any), and shop-level settings needed for the
 * header (shop name, gst number).
 */
data class BillPreviewState(
    val loading: Boolean = true,
    val sale: SaleEntity? = null,
    val lines: List<SaleLineDetails> = emptyList(),
    val customer: CustomerEntity? = null,
    val shopName: String = "",
    val gstNumber: String = "",
    val notFound: Boolean = false
)

@HiltViewModel
class BillPreviewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val billingRepository: BillingRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val billNumber: String = savedStateHandle.get<String>(NavRoutes.ARG_BILL_NUMBER).orEmpty()

    private val _state = MutableStateFlow(BillPreviewState())
    val state: StateFlow<BillPreviewState> = _state.asStateFlow()

    init { load() }

    private fun load() {
        viewModelScope.launch {
            val sale = billingRepository.getSaleByBillNumber(billNumber)
            if (sale == null) {
                _state.value = BillPreviewState(loading = false, notFound = true)
                return@launch
            }
            val lines = billingRepository.getSaleLines(sale.id)
            val customer = sale.customerId?.let { billingRepository.getCustomerById(it) }
            val shopName = settingsRepository.get(SettingsKeys.SHOP_NAME).orEmpty()
            val gstNumber = settingsRepository.get(SettingsKeys.GST_NUMBER).orEmpty()
            _state.value = BillPreviewState(
                loading = false,
                sale = sale,
                lines = lines,
                customer = customer,
                shopName = shopName,
                gstNumber = gstNumber
            )
        }
    }
}
