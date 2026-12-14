package com.jrweb.callerpopup.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // Tags
    @Query("SELECT * FROM tags ORDER BY id ASC")
    fun getAllTags(): Flow<List<TagEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTag(tag: TagEntity)

    @Delete
    suspend fun deleteTag(tag: TagEntity)

    @Query("SELECT COUNT(*) FROM tags")
    suspend fun getTagCount(): Int

    // Customers
    @Transaction
    @Query("SELECT * FROM customers ORDER BY name ASC")
    fun getAllCustomersWithDetails(): Flow<List<CustomerFullDetails>>

    @Transaction
    @Query("SELECT * FROM customers WHERE phoneNormalized = :normalizedPhone LIMIT 1")
    suspend fun getCustomerByPhone(normalizedPhone: String): CustomerFullDetails?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: CustomerEntity)

    @Delete
    suspend fun deleteCustomer(customer: CustomerEntity)

    // Dynamic Key-Value Fields
    @Query("DELETE FROM customer_fields WHERE customerPhone = :normalizedPhone")
    suspend fun deleteFieldsForCustomer(normalizedPhone: String)

    @Insert
    suspend fun insertFields(fields: List<CustomerFieldEntity>)

    @Transaction
    suspend fun saveCustomerComplete(
        customer: CustomerEntity,
        fields: List<CustomerFieldEntity>
    ) {
        insertCustomer(customer)
        deleteFieldsForCustomer(customer.phoneNormalized)
        if (fields.isNotEmpty()) {
            insertFields(fields)
        }
    }
}
