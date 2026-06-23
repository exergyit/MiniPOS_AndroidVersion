package com.chaijunction.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.chaijunction.app.data.db.entities.CustomerEntity
import kotlinx.coroutines.flow.Flow

// Spec Section 3.7
@Dao
interface CustomerDao {

    @Query("SELECT * FROM customers ORDER BY totalOutstanding DESC")
    fun getAllCustomers(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE name LIKE '%' || :query || '%'")
    fun searchCustomers(query: String): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE id = :id")
    suspend fun getById(id: Int): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(customer: CustomerEntity): Long

    @Update
    suspend fun update(customer: CustomerEntity)

    @Query("UPDATE customers SET totalOutstanding = totalOutstanding + :delta WHERE id = :customerId")
    suspend fun adjustOutstanding(customerId: Int, delta: Double)
}
