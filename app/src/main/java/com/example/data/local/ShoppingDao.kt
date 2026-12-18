package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.ShoppingItem
import com.example.data.model.ShoppingList
import kotlinx.coroutines.flow.Flow

@Dao
interface ShoppingDao {

    @Query("SELECT * FROM shopping_lists ORDER BY archived ASC, updatedAtMillis DESC")
    fun observeLists(): Flow<List<ShoppingList>>

    @Query("SELECT * FROM shopping_items WHERE listId = :listId ORDER BY checked ASC, createdAtMillis DESC")
    fun observeItemsForList(listId: Long): Flow<List<ShoppingItem>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertList(list: ShoppingList): Long

    @Update
    suspend fun updateList(list: ShoppingList)

    @Query("DELETE FROM shopping_lists WHERE id = :listId")
    suspend fun deleteListById(listId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: ShoppingItem): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ShoppingItem>)

    @Update
    suspend fun updateItem(item: ShoppingItem)

    @Query("UPDATE shopping_items SET checked = :checked, updatedAtMillis = :updatedAtMillis WHERE id = :itemId")
    suspend fun setItemChecked(itemId: Long, checked: Boolean, updatedAtMillis: Long)

    @Query("UPDATE shopping_items SET quantity = :quantity, updatedAtMillis = :updatedAtMillis WHERE id = :itemId")
    suspend fun updateItemQuantity(itemId: Long, quantity: Long, updatedAtMillis: Long)

    @Query("DELETE FROM shopping_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)

    @Query("DELETE FROM shopping_items WHERE listId = :listId AND checked = 1")
    suspend fun clearCheckedItems(listId: Long)
}
