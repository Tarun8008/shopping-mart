package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ShoppingRepository
import com.example.data.model.AisleCategory
import com.example.data.model.ListColorTag
import com.example.data.model.QuickStaple
import com.example.data.model.ShoppingItem
import com.example.data.model.ShoppingList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
}

@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingViewModel(
    private val repository: ShoppingRepository,
) : ViewModel() {

    val listsState: StateFlow<UiState<List<ShoppingList>>> = repository.observeLists()
        .map<List<ShoppingList>, UiState<List<ShoppingList>>> { UiState.Success(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    private val _selectedListId = MutableStateFlow<Long?>(null)
    val selectedListId: StateFlow<Long?> = _selectedListId.asStateFlow()

    val itemsState: StateFlow<UiState<List<ShoppingItem>>> = _selectedListId
        .flatMapLatest { listId ->
            if (listId == null) {
                flowOf<UiState<List<ShoppingItem>>>(UiState.Success(emptyList()))
            } else {
                repository.observeItems(listId)
                    .map<List<ShoppingItem>, UiState<List<ShoppingItem>>> { UiState.Success(it) }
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

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun selectList(listId: Long?) {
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
            val newId = repository.createList(title, storeName, colorTag, budgetCents)
            if (openAfterCreate) {
                _selectedListId.value = newId
            }
            _feedbackMessage.value = "Created \"${title.trim()}\""
        }
    }

    fun createStarterList() {
        viewModelScope.launch {
            val newId = repository.createStarterGroceryList()
            _selectedListId.value = newId
            _feedbackMessage.value = "Weekly Market Run ready"
        }
    }

    fun updateList(
        existing: ShoppingList,
        title: String,
        storeName: String,
        colorTag: ListColorTag,
        budgetCents: Long,
        archived: Boolean,
    ) {
        viewModelScope.launch {
            repository.updateList(existing, title, storeName, colorTag, budgetCents, archived)
            _feedbackMessage.value = "Updated \"${title.trim()}\""
        }
    }

    fun toggleListArchived(list: ShoppingList) {
        viewModelScope.launch {
            val nextArchived = !list.archived
            repository.updateList(
                existing = list,
                title = list.title,
                storeName = list.storeName,
                colorTag = list.resolvedColorTag,
                budgetCents = list.budgetCents,
                archived = nextArchived,
            )
            _feedbackMessage.value = if (nextArchived) "Archived \"${list.title}\"" else "Restored \"${list.title}\""
            if (nextArchived && _selectedListId.value == list.id) {
                _selectedListId.value = null
            }
        }
    }

    fun deleteList(list: ShoppingList) {
        viewModelScope.launch {
            repository.deleteList(list.id)
            if (_selectedListId.value == list.id) {
                _selectedListId.value = null
            }
            _feedbackMessage.value = "Deleted \"${list.title}\""
        }
    }

    fun addItem(
        listId: Long,
        name: String,
        quantity: Long,
        unit: String,
        category: AisleCategory,
        priceCents: Long,
        note: String,
    ) {
        viewModelScope.launch {
            repository.addItem(listId, name, quantity, unit, category, priceCents, note)
        }
    }

    fun addQuickStaple(listId: Long, staple: QuickStaple) {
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
        existing: ShoppingItem,
        name: String,
        quantity: Long,
        unit: String,
        category: AisleCategory,
        priceCents: Long,
        note: String,
    ) {
        viewModelScope.launch {
            repository.updateItem(existing, name, quantity, unit, category, priceCents, note)
        }
    }

    fun toggleItemChecked(item: ShoppingItem) {
        viewModelScope.launch {
            repository.toggleItemChecked(item)
        }
    }

    fun adjustItemQuantity(item: ShoppingItem, delta: Long) {
        viewModelScope.launch {
            repository.adjustItemQuantity(item, delta)
        }
    }

    fun deleteItem(item: ShoppingItem) {
        viewModelScope.launch {
            repository.deleteItem(item.id)
            _feedbackMessage.value = "Removed \"${item.name}\""
        }
    }

    fun clearCheckedItems(listId: Long) {
        viewModelScope.launch {
            repository.clearCheckedItems(listId)
            _feedbackMessage.value = "Cleared checked items"
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
