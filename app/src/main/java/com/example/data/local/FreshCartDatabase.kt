package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.ShoppingItem
import com.example.data.model.ShoppingList

@Database(
    entities = [ShoppingList::class, ShoppingItem::class],
    version = 1,
    exportSchema = false,
)
abstract class FreshCartDatabase : RoomDatabase() {
    abstract fun shoppingDao(): ShoppingDao

    companion object {
        @Volatile
        private var instance: FreshCartDatabase? = null

        fun getInstance(context: Context): FreshCartDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FreshCartDatabase::class.java,
                    "freshcart_local.db",
                ).build().also { instance = it }
            }
        }
    }
}
