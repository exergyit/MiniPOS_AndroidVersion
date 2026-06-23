package com.chaijunction.app.domain.model

/**
 * One line in the billing cart. Spec Section 4.3 — argument type for
 * `BillingRepository.saveBill(cartItems, customerId?, isUdhaar, discount)`.
 *
 * Carries the SNAPSHOTS that will be persisted on `SaleItemEntity` (spec Section 7 — Billing rule:
 * `sellingPrice` and `gstRate` are snapshots; never JOIN back to current item price for historical bills).
 *
 * - [variantId]    : ItemVariantEntity.id being sold.
 * - [qty]          : quantity sold (Double per spec rule 7).
 * - [sellingPrice] : per-unit price at the moment of sale (snapshot).
 * - [gstRate]      : GST % (e.g. 5.0, 12.0, 18.0) at the moment of sale (snapshot).
 */
data class CartLineItem(
    val variantId: Int,
    val qty: Double,
    val sellingPrice: Double,
    val gstRate: Double
)
