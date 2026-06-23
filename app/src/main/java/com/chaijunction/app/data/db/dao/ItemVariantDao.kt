package com.chaijunction.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.chaijunction.app.data.db.entities.ItemVariantEntity
import kotlinx.coroutines.flow.Flow

// Spec Section 3.3
@Dao
interface ItemVariantDao {

    @Query("SELECT * FROM item_variants WHERE itemId = :itemId AND isActive = 1")
    fun getVariantsForItem(itemId: Int): Flow<List<ItemVariantEntity>>

    @Query("SELECT * FROM item_variants WHERE id = :id")
    suspend fun getById(id: Int): ItemVariantEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(variant: ItemVariantEntity): Long

    @Update
    suspend fun update(variant: ItemVariantEntity)

    @Query("UPDATE item_variants SET isActive = 0 WHERE id = :id")
    suspend fun softDelete(id: Int)
}
