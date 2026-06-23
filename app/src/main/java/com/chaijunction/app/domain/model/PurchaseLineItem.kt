package com.chaijunction.app.domain.model

/**
 * One line on a Purchase form. Spec Section 4.2 — argument type for
 * `PurchaseRepository.savePurchase(supplierId, date, notes, lineItems: List<PurchaseLineItem>)`.
 *
 * - [variantId] : ItemVariantEntity.id being purchased.
 * - [qty]       : quantity received (in the variant's unit). Double per spec rule 7 (fractional units).
 * - [costPrice] : per-unit cost paid for this purchase. Snapshotted into PurchaseItemEntity.
 */
data class PurchaseLineItem(
    val variantId: Int,
    val qty: Double,
    val costPrice: Double
)
