package com.example.data.local

import com.example.data.model.AisleCategory
import com.example.data.model.GroceryStaples
import com.example.data.model.ListColorTag
import com.example.data.model.ShoppingItem
import com.example.data.model.ShoppingList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ShoppingRepository(private val dao: ShoppingDao) {

    fun observeLists(): Flow<List<ShoppingList>> = dao.observeLists()

    fun observeItems(listId: Long): Flow<List<ShoppingItem>> =
        dao.observeItemsForList(listId).map { items ->
            items.sortedWith(
                compareBy<ShoppingItem> { it.checked }
                    .thenBy { it.resolvedCategory.sortOrder }
                    .thenByDescending { it.createdAtMillis }
            )
        }

    suspend fun createList(
        title: String,
        storeName: String,
        colorTag: ListColorTag,
        budgetCents: Long,
    ): Long {
        val now = System.currentTimeMillis()
        return dao.insertList(
            ShoppingList(
                title = title.trim(),
                storeName = storeName.trim(),
                colorTag = colorTag.name,
                budgetCents = budgetCents.coerceIn(0L, 100_000_000L),
                archived = false,
                createdAtMillis = now,
                updatedAtMillis = now,
            )
        )
    }

    suspend fun createStarterGroceryList(): Long {
        val now = System.currentTimeMillis()
        val listId = createList(
            title = "Weekly Market Run",
            storeName = "Neighborhood Market",
            colorTag = ListColorTag.FOREST,
            budgetCents = 8500L,
        )
        val starterItems = GroceryStaples.quickItems.take(6).mapIndexed { index, staple ->
            ShoppingItem(
                listId = listId,
                name = staple.name,
                quantity = staple.defaultQuantity,
                unit = staple.defaultUnit,
                category = staple.category.name,
                priceCents = staple.estimatedPriceCents,
                note = "",
                checked = false,
                createdAtMillis = now - index,
                updatedAtMillis = now - index,
            )
        }
        dao.insertItems(starterItems)
        return listId
    }

    suspend fun updateList(
        existing: ShoppingList,
        title: String,
        storeName: String,
        colorTag: ListColorTag,
        budgetCents: Long,
        archived: Boolean,
    ) {
        dao.updateList(
            existing.copy(
                title = title.trim(),
                storeName = storeName.trim(),
                colorTag = colorTag.name,
                budgetCents = budgetCents.coerceIn(0L, 100_000_000L),
                archived = archived,
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteList(listId: Long) {
        dao.deleteListById(listId)
    }

    suspend fun addItem(
        listId: Long,
        name: String,
        quantity: Long,
        unit: String,
        category: AisleCategory,
        priceCents: Long,
        note: String,
    ) {
        val now = System.currentTimeMillis()
        dao.insertItem(
            ShoppingItem(
                listId = listId,
                name = name.trim(),
                quantity = quantity.coerceIn(1L, 999L),
                unit = unit.trim(),
                category = category.name,
                priceCents = priceCents.coerceIn(0L, 10_000_000L),
                note = note.trim(),
                checked = false,
                createdAtMillis = now,
                updatedAtMillis = now,
            )
        )
    }

    suspend fun updateItem(
        existing: ShoppingItem,
        name: String,
        quantity: Long,
        unit: String,
        category: AisleCategory,
        priceCents: Long,
        note: String,
    ) {
        dao.updateItem(
            existing.copy(
                name = name.trim(),
                quantity = quantity.coerceIn(1L, 999L),
                unit = unit.trim(),
                category = category.name,
                priceCents = priceCents.coerceIn(0L, 10_000_000L),
                note = note.trim(),
                updatedAtMillis = System.currentTimeMillis(),
            )
        )
    }

    suspend fun toggleItemChecked(item: ShoppingItem) {
        dao.setItemChecked(
            itemId = item.id,
            checked = !item.checked,
            updatedAtMillis = System.currentTimeMillis(),
        )
    }

    suspend fun adjustItemQuantity(item: ShoppingItem, delta: Long) {
        val nextQty = (item.quantity + delta).coerceIn(1L, 999L)
        if (nextQty == item.quantity) return
        dao.updateItemQuantity(
            itemId = item.id,
            quantity = nextQty,
            updatedAtMillis = System.currentTimeMillis(),
        )
    }

    suspend fun deleteItem(itemId: Long) {
        dao.deleteItemById(itemId)
    }

    suspend fun clearCheckedItems(listId: Long) {
        dao.clearCheckedItems(listId)
    }
}
