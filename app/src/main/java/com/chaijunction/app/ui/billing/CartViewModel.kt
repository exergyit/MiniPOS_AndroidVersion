package com.chaijunction.app.ui.billing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chaijunction.app.data.db.dao.InventoryWithDetails
import com.chaijunction.app.data.db.entities.CustomerEntity
import com.chaijunction.app.data.repository.BillingRepository
import com.chaijunction.app.data.repository.InventoryRepository
import com.chaijunction.app.data.repository.UdhaarRepository
import com.chaijunction.app.domain.model.CartLineItem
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
import timber.log.Timber

/**
 * Spec Phase 4 / B1-1, B1-2, B1-3 — billing cart state.
 *
 * The cart is purely in-memory until [save] commits via [BillingRepository.saveBill] (Section 4.3),
 * which performs the atomic transaction (bill number, sale rows, stock-out, udhaar bookkeeping).
 *
 * Per-line `sellingPrice` and `gstRate` are SNAPSHOTS captured at the moment the variant is added
 * (spec Section 7 — Billing rule). They are read once from `ItemVariantEntity` / `ItemEntity` and
 * frozen on the line.
 */
data class CartLine(
    val variantId: Int,
    val itemId: Int,
    val itemName: String,
    val variantLabel: String,
    val unit: String,
    val sellingPrice: Double,
    val gstRate: Double,
    val qty: Double,
    val availableStock: Double
)

data class CartTotals(
    val subtotal: Double,
    val gstTotal: Double,
    val grandTotal: Double,
    val gstByRate: Map<Double, Double>
)

data class CartState(
    val lines: List<CartLine> = emptyList(),
    val customer: CustomerEntity? = null,
    val isUdhaar: Boolean = false,
    val discount: Double = 0.0,
    val totals: CartTotals = CartTotals(0.0, 0.0, 0.0, emptyMap())
)

sealed interface CartSaveState {
    data object Idle : CartSaveState
    data object Saving : CartSaveState
    data class Success(val billNumber: String) : CartSaveState
    data class Error(val message: String) : CartSaveState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CartViewModel @Inject constructor(
    private val billingRepository: BillingRepository,
    private val udhaarRepository: UdhaarRepository,
    private val inventoryRepository: InventoryRepository
) : ViewModel() {

    private val _state = MutableStateFlow(CartState())
    val state: StateFlow<CartState> = _state.asStateFlow()

    private val _saveState = MutableStateFlow<CartSaveState>(CartSaveState.Idle)
    val saveState: StateFlow<CartSaveState> = _saveState.asStateFlow()

    /** Variant picker source — every active variant w/ live qty (spec B1-2). */
    val pickableVariants: StateFlow<List<InventoryWithDetails>> =
        inventoryRepository.getInventoryWithDetails().stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
        )

    private val _customerQuery = MutableStateFlow("")
    val customerQuery: StateFlow<String> = _customerQuery.asStateFlow()

    val customerResults: StateFlow<List<CustomerEntity>> =
        _customerQuery
            .flatMapLatest { q ->
                if (q.isBlank()) udhaarRepository.getAllCustomers()
                else udhaarRepository.searchCustomers(q)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ---------- Cart mutations ----------

    fun addOrIncrement(variant: InventoryWithDetails) {
        viewModelScope.launch {
            val variantEntity = inventoryRepository.getVariantById(variant.variantId) ?: return@launch
            val itemEntity = inventoryRepository.getItemById(variant.itemId) ?: return@launch
            mutate { state ->
                val idx = state.lines.indexOfFirst { it.variantId == variant.variantId }
                if (idx >= 0) {
                    val line = state.lines[idx]
                    val newQty = (line.qty + 1.0).coerceAtMost(variant.quantity)
                    val updated = state.lines.toMutableList()
                    updated[idx] = line.copy(qty = newQty, availableStock = variant.quantity)
                    state.copy(lines = updated)
                } else {
                    state.copy(
                        lines = state.lines + CartLine(
                            variantId = variant.variantId,
                            itemId = variant.itemId,
                            itemName = variant.itemName,
                            variantLabel = variant.label,
                            unit = variant.unit,
                            sellingPrice = variantEntity.sellingPrice,
                            gstRate = itemEntity.gstRate,
                            qty = if (variant.quantity >= 1.0) 1.0 else variant.quantity,
                            availableStock = variant.quantity
                        )
                    )
                }
            }
        }
    }

    fun setLineQty(variantId: Int, qty: Double) {
        mutate { state ->
            val idx = state.lines.indexOfFirst { it.variantId == variantId }
            if (idx < 0) return@mutate state
            val line = state.lines[idx]
            val clamped = qty.coerceIn(0.0, line.availableStock)
            val updated = state.lines.toMutableList()
            if (clamped <= 0.0) updated.removeAt(idx) else updated[idx] = line.copy(qty = clamped)
            state.copy(lines = updated)
        }
    }

    fun removeLine(variantId: Int) {
        mutate { it.copy(lines = it.lines.filterNot { l -> l.variantId == variantId }) }
    }

    fun setCustomer(c: CustomerEntity?) {
        mutate { it.copy(customer = c, isUdhaar = if (c == null) false else it.isUdhaar) }
    }

    fun setUdhaar(value: Boolean) {
        mutate { it.copy(isUdhaar = value && it.customer != null) }
    }

    fun setDiscount(value: Double) {
        mutate { it.copy(discount = value.coerceAtLeast(0.0)) }
    }

    fun setCustomerQuery(q: String) { _customerQuery.value = q }

    /** Inline-add a customer from the cart picker (spec B1-3 quick-add). */
    fun addCustomerInline(name: String, phone: String, onCreated: (CustomerEntity) -> Unit) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val id = udhaarRepository.addCustomer(trimmed, phone.trim()).toInt()
            val c = CustomerEntity(id = id, name = trimmed, phone = phone.trim())
            setCustomer(c)
            onCreated(c)
        }
    }

    // ---------- Save ----------

    fun save() {
        val snapshot = _state.value
        when {
            snapshot.lines.isEmpty() ->
                _saveState.value = CartSaveState.Error("Cart is empty")
            snapshot.lines.any { it.qty <= 0.0 } ->
                _saveState.value = CartSaveState.Error("Quantity must be > 0 on every line")
            snapshot.lines.any { it.qty > it.availableStock } ->
                _saveState.value = CartSaveState.Error("Insufficient stock on one or more items")
            snapshot.isUdhaar && snapshot.customer == null ->
                _saveState.value = CartSaveState.Error("Choose a customer for udhaar")
            snapshot.discount > snapshot.totals.subtotal + snapshot.totals.gstTotal ->
                _saveState.value = CartSaveState.Error("Discount exceeds bill total")
            else -> commit(snapshot)
        }
    }

    private fun commit(snapshot: CartState) {
        _saveState.value = CartSaveState.Saving
        viewModelScope.launch {
            try {
                val billNumber = billingRepository.saveBill(
                    cartItems = snapshot.lines.map {
                        CartLineItem(
                            variantId = it.variantId,
                            qty = it.qty,
                            sellingPrice = it.sellingPrice,
                            gstRate = it.gstRate
                        )
                    },
                    customerId = snapshot.customer?.id,
                    isUdhaar = snapshot.isUdhaar,
                    discount = snapshot.discount
                )
                _saveState.value = CartSaveState.Success(billNumber)
                _state.value = CartState() // reset cart for the next sale
            } catch (t: Throwable) {
                Timber.e(t, "saveBill failed")
                _saveState.value = CartSaveState.Error(t.message ?: "Failed to save bill")
            }
        }
    }

    fun consumeSaveState() { _saveState.value = CartSaveState.Idle }

    // ---------- Internals ----------

    private fun mutate(block: (CartState) -> CartState) {
        _state.value = block(_state.value).recomputeTotals()
    }
}

private fun CartState.recomputeTotals(): CartState {
    val subtotal = lines.sumOf { it.sellingPrice * it.qty }
    val gstTotal = lines.sumOf { it.sellingPrice * it.qty * (it.gstRate / 100.0) }
    val gstByRate = lines
        .groupBy { it.gstRate }
        .mapValues { (_, ls) -> ls.sumOf { it.sellingPrice * it.qty * (it.gstRate / 100.0) } }
    val grand = (subtotal + gstTotal - discount).coerceAtLeast(0.0)
    return copy(
        totals = CartTotals(
            subtotal = subtotal,
            gstTotal = gstTotal,
            grandTotal = grand,
            gstByRate = gstByRate
        )
    )
}
