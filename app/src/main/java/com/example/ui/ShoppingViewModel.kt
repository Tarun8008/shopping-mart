package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AisleCategory
import com.example.data.model.ListColorTag
import com.example.data.model.QuickStaple
import com.example.data.model.ShoppingItem
import com.example.data.model.ShoppingList
import com.example.data.remote.ShoppingRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingViewModel(
    private val repository: ShoppingRepository,
    private val currentUserId: String,
) : ViewModel() {

    val listsState: StateFlow<UiState<List<ShoppingList>>> = repository.observeLists(currentUserId)
        .map<List<ShoppingList>, UiState<List<ShoppingList>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing shopping lists", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load shopping lists"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    private val _selectedListId = MutableStateFlow<String?>(null)
    val selectedListId: StateFlow<String?> = _selectedListId.asStateFlow()

    val itemsState: StateFlow<UiState<List<ShoppingItem>>> = _selectedListId
        .flatMapLatest { listId ->
            if (listId.isNullOrBlank()) {
                flowOf<UiState<List<ShoppingItem>>>(UiState.Success(emptyList()))
            } else {
                repository.observeItems(currentUserId, listId)
                    .map<List<ShoppingItem>, UiState<List<ShoppingItem>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing items for list $listId", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load list items"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow<AisleCategory?>(null)
    val selectedCategoryFilter: StateFlow<AisleCategory?> = _selectedCategoryFilter.asStateFlow()

    private val _showArchived = MutableStateFlow(false)
    val showArchived: StateFlow<Boolean> = _showArchived.asStateFlow()

    private val _hideChecked = MutableStateFlow(false)
    val hideChecked: StateFlow<Boolean> = _hideChecked.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun selectList(listId: String?) {
        _selectedListId.value = listId
        _searchQuery.value = ""
        _selectedCategoryFilter.value = null
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategoryFilter(category: AisleCategory?) {
        _selectedCategoryFilter.value = category
    }

    fun toggleShowArchived() {
        _showArchived.value = !_showArchived.value
    }

    fun toggleHideChecked() {
        _hideChecked.value = !_hideChecked.value
    }

    fun clearFeedbackMessage() {
        _feedbackMessage.value = null
    }

    fun createList(
        title: String,
        storeName: String,
        colorTag: ListColorTag,
        budgetCents: Long,
        openAfterCreate: Boolean = true,
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.createList(title, storeName, colorTag, budgetCents)
            _isMutating.value = false
            result.onSuccess { newListId ->
                if (openAfterCreate) {
                    _selectedListId.value = newListId
                }
                _feedbackMessage.value = "Created \"$title\""
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Couldn't create list"
            }
        }
    }

    fun createStarterList() {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.createStarterGroceryList()
            _isMutating.value = false
            result.onSuccess { newListId ->
                _selectedListId.value = newListId
                _feedbackMessage.value = "Weekly Market Run ready"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Couldn't create starter list"
            }
        }
    }

    fun updateList(
        listId: String,
        title: String,
        storeName: String,
        colorTag: ListColorTag,
        budgetCents: Long,
        archived: Boolean,
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.updateList(listId, title, storeName, colorTag, budgetCents, archived)
            _isMutating.value = false
            result.onSuccess {
                _feedbackMessage.value = "Updated \"$title\""
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Couldn't update list"
            }
        }
    }

    fun toggleListArchived(list: ShoppingList) {
        viewModelScope.launch {
            _isMutating.value = true
            val nextArchived = !list.archived
            val result = repository.updateList(
                listId = list.id,
                title = list.title,
                storeName = list.storeName,
                colorTag = list.resolvedColorTag,
                budgetCents = list.budgetCents,
                archived = nextArchived,
            )
            _isMutating.value = false
            result.onSuccess {
                _feedbackMessage.value = if (nextArchived) "Archived \"${list.title}\"" else "Restored \"${list.title}\""
                if (nextArchived && _selectedListId.value == list.id) {
                    _selectedListId.value = null
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Couldn't update archive status"
            }
        }
    }

    fun deleteList(list: ShoppingList) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.deleteList(list.id)
            _isMutating.value = false
            result.onSuccess {
                if (_selectedListId.value == list.id) {
                    _selectedListId.value = null
                }
                _feedbackMessage.value = "Deleted \"${list.title}\""
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Couldn't delete list"
            }
        }
    }

    fun addItem(
        listId: String,
        name: String,
        quantity: Long,
        unit: String,
        category: AisleCategory,
        priceCents: Long,
        note: String,
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.addItem(listId, name, quantity, unit, category, priceCents, note)
            _isMutating.value = false
            result.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Couldn't add item"
            }
        }
    }

    fun addQuickStaple(listId: String, staple: QuickStaple) {
        addItem(
            listId = listId,
            name = staple.name,
            quantity = staple.defaultQuantity,
            unit = staple.defaultUnit,
            category = staple.category,
            priceCents = staple.estimatedPriceCents,
            note = "",
        )
    }

    fun updateItem(
        listId: String,
        itemId: String,
        name: String,
        quantity: Long,
        unit: String,
        category: AisleCategory,
        priceCents: Long,
        note: String,
        checked: Boolean,
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.updateItem(listId, itemId, name, quantity, unit, category, priceCents, note, checked)
            _isMutating.value = false
            result.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Couldn't update item"
            }
        }
    }

    fun toggleItemChecked(listId: String, item: ShoppingItem) {
        viewModelScope.launch {
            val result = repository.toggleItemChecked(listId, item.id, !item.checked)
            result.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Couldn't update item"
            }
        }
    }

    fun adjustItemQuantity(listId: String, item: ShoppingItem, delta: Long) {
        val nextQty = (item.quantity + delta).coerceIn(1L, 999L)
        if (nextQty == item.quantity) return
        viewModelScope.launch {
            val result = repository.updateItemQuantity(listId, item.id, nextQty)
            result.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Couldn't update quantity"
            }
        }
    }

    fun deleteItem(listId: String, item: ShoppingItem) {
        viewModelScope.launch {
            val result = repository.deleteItem(listId, item.id)
            result.onSuccess {
                _feedbackMessage.value = "Removed \"${item.name}\""
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Couldn't remove item"
            }
        }
    }

    fun clearCheckedItems(listId: String, checkedItems: List<ShoppingItem>) {
        if (checkedItems.isEmpty()) return
        viewModelScope.launch {
            _isMutating.value = true
            val result = repository.clearCheckedItems(listId, checkedItems.map { it.id })
            _isMutating.value = false
            result.onSuccess {
                _feedbackMessage.value = "Cleared ${checkedItems.size} checked item(s)"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Couldn't clear checked items"
            }
        }
    }

    private companion object {
        const val TAG = "ShoppingVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
