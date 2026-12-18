package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.AisleCategory
import com.example.data.model.GroceryStaples
import com.example.data.model.ListColorTag
import com.example.data.model.ShoppingItem
import com.example.data.model.ShoppingList
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ShoppingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeLists(userId: String): Flow<List<ShoppingList>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val path = "users/$userId/lists"
        emitAll(
            db.collection("users").document(userId).collection("lists")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ShoppingList::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<ShoppingList> { it.archived }
                            .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeItems(userId: String, listId: String): Flow<List<ShoppingItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        require(listId.isNotBlank()) { "List ID must not be blank" }
        val path = "users/$userId/lists/$listId/items"
        emitAll(
            db.collection("users").document(userId)
                .collection("lists").document(listId)
                .collection("items")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ShoppingItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<ShoppingItem> { it.checked }
                            .thenBy { it.resolvedCategory.sortOrder }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createList(
        title: String,
        storeName: String,
        colorTag: ListColorTag,
        budgetCents: Long,
    ): Result<String> {
        val trimmedTitle = title.trim()
        val trimmedStore = storeName.trim()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lists"
        return try {
            val uid = requireUserId()
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 60) {
                "List title must be between 1 and 60 characters."
            }
            require(trimmedStore.length <= 40) {
                "Store name must be 40 characters or fewer."
            }
            require(budgetCents in 0L..100_000_000L) {
                "Budget must be between $0 and $1,000,000."
            }

            val docRef = db.collection("users").document(uid).collection("lists").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to trimmedTitle,
                "storeName" to trimmedStore,
                "colorTag" to colorTag.name,
                "budgetCents" to budgetCents,
                "archived" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createStarterGroceryList(): Result<String> {
        val createResult = createList(
            title = "Weekly Market Run",
            storeName = "Neighborhood Market",
            colorTag = ListColorTag.FOREST,
            budgetCents = 8500L,
        )
        val listId = createResult.getOrElse { return Result.failure(it) }
        var batchPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lists/$listId/items"
        return try {
            val uid = requireUserId()
            val itemsCol = db.collection("users").document(uid)
                .collection("lists").document(listId)
                .collection("items")
            batchPath = itemsCol.path

            val batch = db.batch()
            GroceryStaples.quickItems.take(6).forEach { staple ->
                val itemDoc = itemsCol.document()
                batch.set(
                    itemDoc,
                    mapOf(
                        "userId" to uid,
                        "listId" to listId,
                        "name" to staple.name,
                        "quantity" to staple.defaultQuantity,
                        "unit" to staple.defaultUnit,
                        "category" to staple.category.name,
                        "priceCents" to staple.estimatedPriceCents,
                        "note" to "",
                        "checked" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(listId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, batchPath)
            Result.failure(e)
        }
    }

    suspend fun updateList(
        listId: String,
        title: String,
        storeName: String,
        colorTag: ListColorTag,
        budgetCents: Long,
        archived: Boolean,
    ): Result<Unit> {
        val trimmedTitle = title.trim()
        val trimmedStore = storeName.trim()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lists/$listId"
        return try {
            val uid = requireUserId()
            require(listId.isNotBlank()) { "List ID must not be blank" }
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 60) {
                "List title must be between 1 and 60 characters."
            }
            require(trimmedStore.length <= 40) {
                "Store name must be 40 characters or fewer."
            }
            require(budgetCents in 0L..100_000_000L) {
                "Budget must be between $0 and $1,000,000."
            }

            val docRef = db.collection("users").document(uid).collection("lists").document(listId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to trimmedTitle,
                    "storeName" to trimmedStore,
                    "colorTag" to colorTag.name,
                    "budgetCents" to budgetCents,
                    "archived" to archived,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteList(listId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lists/$listId"
        return try {
            val uid = requireUserId()
            require(listId.isNotBlank()) { "List ID must not be blank" }
            val listRef = db.collection("users").document(uid).collection("lists").document(listId)
            docPath = listRef.path

            val itemDocs = listRef.collection("items").get().await().documents
            itemDocs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            listRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addItem(
        listId: String,
        name: String,
        quantity: Long,
        unit: String,
        category: AisleCategory,
        priceCents: Long,
        note: String,
    ): Result<Unit> {
        val trimmedName = name.trim()
        val trimmedUnit = unit.trim()
        val trimmedNote = note.trim()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lists/$listId/items"
        return try {
            val uid = requireUserId()
            require(listId.isNotBlank()) { "List ID must not be blank" }
            require(trimmedName.isNotEmpty() && trimmedName.length <= 80) {
                "Item name must be between 1 and 80 characters."
            }
            require(quantity in 1L..999L) { "Quantity must be between 1 and 999." }
            require(trimmedUnit.length <= 20) { "Unit must be 20 characters or fewer." }
            require(priceCents in 0L..10_000_000L) { "Price is out of range." }
            require(trimmedNote.length <= 160) { "Note must be 160 characters or fewer." }

            val itemRef = db.collection("users").document(uid)
                .collection("lists").document(listId)
                .collection("items").document()
            docPath = itemRef.path

            val payload = mapOf(
                "userId" to uid,
                "listId" to listId,
                "name" to trimmedName,
                "quantity" to quantity,
                "unit" to trimmedUnit,
                "category" to category.name,
                "priceCents" to priceCents,
                "note" to trimmedNote,
                "checked" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            itemRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateItem(
        listId: String,
        itemId: String,
        name: String,
        quantity: Long,
        unit: String,
        category: AisleCategory,
        priceCents: Long,
        note: String,
        checked: Boolean,
    ): Result<Unit> {
        val trimmedName = name.trim()
        val trimmedUnit = unit.trim()
        val trimmedNote = note.trim()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lists/$listId/items/$itemId"
        return try {
            val uid = requireUserId()
            require(listId.isNotBlank() && itemId.isNotBlank()) { "IDs must not be blank" }
            require(trimmedName.isNotEmpty() && trimmedName.length <= 80) {
                "Item name must be between 1 and 80 characters."
            }
            require(quantity in 1L..999L) { "Quantity must be between 1 and 999." }
            require(trimmedUnit.length <= 20) { "Unit must be 20 characters or fewer." }
            require(priceCents in 0L..10_000_000L) { "Price is out of range." }
            require(trimmedNote.length <= 160) { "Note must be 160 characters or fewer." }

            val itemRef = db.collection("users").document(uid)
                .collection("lists").document(listId)
                .collection("items").document(itemId)
            docPath = itemRef.path

            itemRef.update(
                mapOf(
                    "name" to trimmedName,
                    "quantity" to quantity,
                    "unit" to trimmedUnit,
                    "category" to category.name,
                    "priceCents" to priceCents,
                    "note" to trimmedNote,
                    "checked" to checked,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleItemChecked(listId: String, itemId: String, checked: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lists/$listId/items/$itemId"
        return try {
            val uid = requireUserId()
            require(listId.isNotBlank() && itemId.isNotBlank()) { "IDs must not be blank" }
            val itemRef = db.collection("users").document(uid)
                .collection("lists").document(listId)
                .collection("items").document(itemId)
            docPath = itemRef.path
            itemRef.update(
                mapOf(
                    "checked" to checked,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateItemQuantity(listId: String, itemId: String, quantity: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lists/$listId/items/$itemId"
        return try {
            val uid = requireUserId()
            require(listId.isNotBlank() && itemId.isNotBlank()) { "IDs must not be blank" }
            require(quantity in 1L..999L) { "Quantity must be between 1 and 999." }
            val itemRef = db.collection("users").document(uid)
                .collection("lists").document(listId)
                .collection("items").document(itemId)
            docPath = itemRef.path
            itemRef.update(
                mapOf(
                    "quantity" to quantity,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteItem(listId: String, itemId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lists/$listId/items/$itemId"
        return try {
            val uid = requireUserId()
            require(listId.isNotBlank() && itemId.isNotBlank()) { "IDs must not be blank" }
            val itemRef = db.collection("users").document(uid)
                .collection("lists").document(listId)
                .collection("items").document(itemId)
            docPath = itemRef.path
            itemRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearCheckedItems(listId: String, itemIds: List<String>): Result<Unit> {
        if (itemIds.isEmpty()) return Result.success(Unit)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/lists/$listId/items"
        return try {
            val uid = requireUserId()
            require(listId.isNotBlank()) { "List ID must not be blank" }
            val itemsCol = db.collection("users").document(uid)
                .collection("lists").document(listId)
                .collection("items")
            docPath = itemsCol.path
            itemIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { itemId ->
                    if (itemId.isNotBlank()) {
                        batch.delete(itemsCol.document(itemId))
                    }
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
