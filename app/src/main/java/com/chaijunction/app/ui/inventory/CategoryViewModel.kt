package com.chaijunction.app.ui.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chaijunction.app.data.db.entities.CategoryEntity
import com.chaijunction.app.data.repository.InventoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Spec Phase 2 — I1-1: "CategoryViewModel + CategoryRepository wiring".
 *
 * There is no standalone CategoryRepository in Section 4 (the Section-4.1 `InventoryRepository`
 * already wraps `CategoryDao` and exposes getAllCategories / addCategory / updateCategory /
 * deleteCategory). We therefore back this ViewModel directly with [InventoryRepository]'s
 * category methods, matching the spec's repository layout exactly.
 *
 * Surface area (required by I1-1):
 *  - getAllCategories(): StateFlow   — exposed as the [categories] property
 *  - addCategory(), updateCategory(), deleteCategory()
 */
@HiltViewModel
class CategoryViewModel @Inject constructor(
    private val inventoryRepository: InventoryRepository
) : ViewModel() {

    /**
     * Cold `Flow<List<CategoryEntity>>` from Room, converted to a hot [StateFlow] that replays the
     * last value and stays subscribed for 5s after the last collector leaves (survives config
     * changes without re-querying Room).
     */
    val categories: StateFlow<List<CategoryEntity>> =
        inventoryRepository.getAllCategories()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
                initialValue = emptyList()
            )

    fun addCategory(name: String, iconName: String = "") {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            Timber.w("addCategory ignored: empty name")
            return
        }
        viewModelScope.launch {
            inventoryRepository.addCategory(
                CategoryEntity(name = trimmed, iconName = iconName)
            )
        }
    }

    fun updateCategory(category: CategoryEntity) {
        viewModelScope.launch {
            inventoryRepository.updateCategory(category)
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            inventoryRepository.deleteCategory(category)
        }
    }
}
