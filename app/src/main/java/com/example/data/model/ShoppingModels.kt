package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ListColorTag(val label: String) {
    FOREST("Forest"),
    CITRUS("Citrus"),
    BERRY("Berry"),
    OCEAN("Ocean"),
    PLUM("Plum"),
}

enum class AisleCategory(val displayName: String, val sortOrder: Int) {
    PRODUCE("Produce", 0),
    DAIRY("Dairy & Eggs", 1),
    BAKERY("Bakery", 2),
    PANTRY("Pantry", 3),
    FROZEN("Frozen", 4),
    BEVERAGES("Beverages", 5),
    HOUSEHOLD("Household", 6),
    OTHER("Other", 7),
}

@Entity(tableName = "shopping_lists")
data class ShoppingList(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val storeName: String = "",
    val colorTag: String = ListColorTag.FOREST.name,
    val budgetCents: Long = 0L,
    val archived: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
) {
    @get:Ignore
    val resolvedColorTag: ListColorTag
        get() = ListColorTag.entries.firstOrNull { it.name == colorTag } ?: ListColorTag.FOREST
}

@Entity(
    tableName = "shopping_items",
    foreignKeys = [
        ForeignKey(
            entity = ShoppingList::class,
            parentColumns = ["id"],
            childColumns = ["listId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index(value = ["listId"])],
)
data class ShoppingItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val listId: Long,
    val name: String,
    val quantity: Long = 1L,
    val unit: String = "",
    val category: String = AisleCategory.PRODUCE.name,
    val priceCents: Long = 0L,
    val note: String = "",
    val checked: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
) {
    @get:Ignore
    val resolvedCategory: AisleCategory
        get() = AisleCategory.entries.firstOrNull { it.name == category } ?: AisleCategory.OTHER

    @get:Ignore
    val lineTotalCents: Long
        get() = quantity.coerceAtLeast(0L) * priceCents.coerceAtLeast(0L)
}

data class QuickStaple(
    val name: String,
    val defaultQuantity: Long,
    val defaultUnit: String,
    val category: AisleCategory,
    val estimatedPriceCents: Long,
)

object GroceryStaples {
    val quickItems: List<QuickStaple> = listOf(
        QuickStaple("Avocados", 3L, "pcs", AisleCategory.PRODUCE, 175L),
        QuickStaple("Baby Spinach", 1L, "bag", AisleCategory.PRODUCE, 399L),
        QuickStaple("Honeycrisp Apples", 4L, "pcs", AisleCategory.PRODUCE, 150L),
        QuickStaple("Cherry Tomatoes", 1L, "pint", AisleCategory.PRODUCE, 349L),
        QuickStaple("Oat Milk", 1L, "carton", AisleCategory.DAIRY, 449L),
        QuickStaple("Pasture Eggs", 1L, "dozen", AisleCategory.DAIRY, 599L),
        QuickStaple("Greek Yogurt", 1L, "tub", AisleCategory.DAIRY, 549L),
        QuickStaple("Sourdough Loaf", 1L, "loaf", AisleCategory.BAKERY, 650L),
        QuickStaple("Extra Virgin Olive Oil", 1L, "bottle", AisleCategory.PANTRY, 1299L),
        QuickStaple("Jasmine Rice", 1L, "bag", AisleCategory.PANTRY, 499L),
        QuickStaple("Frozen Blueberries", 1L, "bag", AisleCategory.FROZEN, 479L),
        QuickStaple("Sparkling Water", 1L, "pack", AisleCategory.BEVERAGES, 599L),
        QuickStaple("Dish Soap", 1L, "bottle", AisleCategory.HOUSEHOLD, 399L),
    )

    val unitSuggestions: List<String> = listOf("", "pcs", "kg", "lb", "g", "L", "pack", "bag", "box", "bottle", "dozen")
}
