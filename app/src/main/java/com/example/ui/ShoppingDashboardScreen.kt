package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.auth.signOut
import com.example.data.model.AisleCategory
import com.example.data.model.ShoppingItem
import com.example.data.model.ShoppingList
import com.example.ui.components.AccountProfileDialog
import com.example.ui.components.BudgetSummaryCard
import com.example.ui.components.ItemEditorSheet
import com.example.ui.components.ListEditorSheet
import com.example.ui.components.QuickStaplesSheet
import com.example.ui.components.ShoppingItemRow
import com.example.ui.components.ShoppingListCard
import com.example.ui.components.accentColor
import com.example.ui.components.icon
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun ShoppingDashboardScreen(
    viewModel: ShoppingViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUser = remember { Firebase.auth.currentUser }

    val listsState by viewModel.listsState.collectAsStateWithLifecycle()
    val itemsState by viewModel.itemsState.collectAsStateWithLifecycle()
    val selectedListId by viewModel.selectedListId.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategoryFilter.collectAsStateWithLifecycle()
    val showArchived by viewModel.showArchived.collectAsStateWithLifecycle()
    val hideChecked by viewModel.hideChecked.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedbackMessage()
        }
    }

    var showCreateListSheet by remember { mutableStateOf(false) }
    var editingList by remember { mutableStateOf<ShoppingList?>(null) }
    var listPendingDelete by remember { mutableStateOf<ShoppingList?>(null) }
    var showAccountDialog by remember { mutableStateOf(false) }

    var showAddItemSheet by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ShoppingItem?>(null) }
    var showQuickStaplesSheet by remember { mutableStateOf(false) }

    val allLists = (listsState as? UiState.Success)?.data.orEmpty()
    val selectedList = remember(allLists, selectedListId) {
        allLists.firstOrNull { it.id == selectedListId }
    }

    LaunchedEffect(selectedListId, allLists) {
        if (selectedListId != null && listsState is UiState.Success && selectedList == null) {
            viewModel.selectList(null)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideLayout = maxWidth >= 840.dp

        if (!isWideLayout && selectedList != null) {
            BackHandler {
                viewModel.selectList(null)
            }
        }

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (isWideLayout) {
                    if (selectedList != null) {
                        ExtendedFloatingActionButton(
                            onClick = { showAddItemSheet = true },
                            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            text = { Text(stringResource(R.string.action_add_item)) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_add_item"),
                        )
                    } else {
                        ExtendedFloatingActionButton(
                            onClick = { showCreateListSheet = true },
                            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            text = { Text(stringResource(R.string.action_new_list)) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_new_list"),
                        )
                    }
                } else if (selectedList != null) {
                    ExtendedFloatingActionButton(
                        onClick = { showAddItemSheet = true },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.action_add_item)) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_item"),
                    )
                } else {
                    ExtendedFloatingActionButton(
                        onClick = { showCreateListSheet = true },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.action_new_list)) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_new_list"),
                    )
                }
            },
        ) { innerPadding ->
            if (isWideLayout) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    ListsPane(
                        listsState = listsState,
                        selectedListId = selectedListId,
                        showArchived = showArchived,
                        userPhotoUrl = currentUser?.photoUrl?.toString(),
                        onToggleShowArchived = viewModel::toggleShowArchived,
                        onSelectList = { viewModel.selectList(it.id) },
                        onNewList = { showCreateListSheet = true },
                        onCreateStarterList = viewModel::createStarterList,
                        onEditList = { editingList = it },
                        onToggleArchiveList = viewModel::toggleListArchived,
                        onDeleteList = { listPendingDelete = it },
                        onOpenAccount = { showAccountDialog = true },
                        modifier = Modifier
                            .width(370.dp)
                            .fillMaxHeight(),
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                    if (selectedList != null) {
                        ListDetailPane(
                            list = selectedList,
                            itemsState = itemsState,
                            searchQuery = searchQuery,
                            selectedCategory = selectedCategory,
                            hideChecked = hideChecked,
                            showBackButton = false,
                            onBack = {},
                            onSearchChange = viewModel::updateSearchQuery,
                            onSelectCategory = viewModel::setCategoryFilter,
                            onToggleHideChecked = viewModel::toggleHideChecked,
                            onToggleItemChecked = { item -> viewModel.toggleItemChecked(selectedList.id, item) },
                            onIncrementQty = { item -> viewModel.adjustItemQuantity(selectedList.id, item, 1L) },
                            onDecrementQty = { item -> viewModel.adjustItemQuantity(selectedList.id, item, -1L) },
                            onEditItem = { editingItem = it },
                            onDeleteItem = { item -> viewModel.deleteItem(selectedList.id, item) },
                            onClearChecked = { checked -> viewModel.clearCheckedItems(selectedList.id, checked) },
                            onOpenQuickStaples = { showQuickStaplesSheet = true },
                            onShareList = { items ->
                                val shareText = buildShareText(selectedList, items)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, selectedList.title)
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share shopping list"))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(32.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.widthIn(max = 360.dp),
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_empty_cart),
                                    contentDescription = stringResource(R.string.empty_lists_cd),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(180.dp)
                                        .clip(RoundedCornerShape(24.dp)),
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Select a shopping list",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Pick a list from the sidebar or create a new one to start adding groceries.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            } else {
                if (selectedList == null) {
                    ListsPane(
                        listsState = listsState,
                        selectedListId = null,
                        showArchived = showArchived,
                        userPhotoUrl = currentUser?.photoUrl?.toString(),
                        onToggleShowArchived = viewModel::toggleShowArchived,
                        onSelectList = { viewModel.selectList(it.id) },
                        onNewList = { showCreateListSheet = true },
                        onCreateStarterList = viewModel::createStarterList,
                        onEditList = { editingList = it },
                        onToggleArchiveList = viewModel::toggleListArchived,
                        onDeleteList = { listPendingDelete = it },
                        onOpenAccount = { showAccountDialog = true },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    )
                } else {
                    ListDetailPane(
                        list = selectedList,
                        itemsState = itemsState,
                        searchQuery = searchQuery,
                        selectedCategory = selectedCategory,
                        hideChecked = hideChecked,
                        showBackButton = true,
                        onBack = { viewModel.selectList(null) },
                        onSearchChange = viewModel::updateSearchQuery,
                        onSelectCategory = viewModel::setCategoryFilter,
                        onToggleHideChecked = viewModel::toggleHideChecked,
                        onToggleItemChecked = { item -> viewModel.toggleItemChecked(selectedList.id, item) },
                        onIncrementQty = { item -> viewModel.adjustItemQuantity(selectedList.id, item, 1L) },
                        onDecrementQty = { item -> viewModel.adjustItemQuantity(selectedList.id, item, -1L) },
                        onEditItem = { editingItem = it },
                        onDeleteItem = { item -> viewModel.deleteItem(selectedList.id, item) },
                        onClearChecked = { checked -> viewModel.clearCheckedItems(selectedList.id, checked) },
                        onOpenQuickStaples = { showQuickStaplesSheet = true },
                        onShareList = { items ->
                            val shareText = buildShareText(selectedList, items)
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, selectedList.title)
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share shopping list"))
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    )
                }
            }
        }
    }

    if (showCreateListSheet) {
        ListEditorSheet(
            existingList = null,
            onDismiss = { showCreateListSheet = false },
            onSave = { title, storeName, colorTag, budgetCents ->
                viewModel.createList(title, storeName, colorTag, budgetCents)
                showCreateListSheet = false
            },
        )
    }

    editingList?.let { target ->
        ListEditorSheet(
            existingList = target,
            onDismiss = { editingList = null },
            onSave = { title, storeName, colorTag, budgetCents ->
                viewModel.updateList(
                    listId = target.id,
                    title = title,
                    storeName = storeName,
                    colorTag = colorTag,
                    budgetCents = budgetCents,
                    archived = target.archived,
                )
                editingList = null
            },
        )
    }

    listPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { listPendingDelete = null },
            title = { Text("Delete \"${target.title}\"?") },
            text = { Text("This will permanently remove the list and all of its items.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteList(target)
                        listPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("confirm_delete_list_button"),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { listPendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showAddItemSheet && selectedList != null) {
        ItemEditorSheet(
            existingItem = null,
            onDismiss = { showAddItemSheet = false },
            onSave = { name, quantity, unit, category, priceCents, note ->
                viewModel.addItem(selectedList.id, name, quantity, unit, category, priceCents, note)
                showAddItemSheet = false
            },
        )
    }

    editingItem?.let { target ->
        val list = selectedList
        if (list != null) {
            ItemEditorSheet(
                existingItem = target,
                onDismiss = { editingItem = null },
                onSave = { name, quantity, unit, category, priceCents, note ->
                    viewModel.updateItem(
                        listId = list.id,
                        itemId = target.id,
                        name = name,
                        quantity = quantity,
                        unit = unit,
                        category = category,
                        priceCents = priceCents,
                        note = note,
                        checked = target.checked,
                    )
                    editingItem = null
                },
                onDelete = {
                    viewModel.deleteItem(list.id, target)
                    editingItem = null
                },
            )
        }
    }

    if (showQuickStaplesSheet && selectedList != null) {
        val currentItems = (itemsState as? UiState.Success)?.data.orEmpty()
        val existingNames = remember(currentItems) {
            currentItems.map { it.name.trim().lowercase() }.toSet()
        }
        QuickStaplesSheet(
            existingItemNames = existingNames,
            onAddStaple = { staple -> viewModel.addQuickStaple(selectedList.id, staple) },
            onDismiss = { showQuickStaplesSheet = false },
        )
    }

    if (showAccountDialog) {
        AccountProfileDialog(
            displayName = currentUser?.displayName,
            email = currentUser?.email,
            photoUrl = currentUser?.photoUrl?.toString(),
            onSignOut = {
                showAccountDialog = false
                scope.launch {
                    signOut(credentialManager = credentialManager, scope = scope)
                }
            },
            onDismiss = { showAccountDialog = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListsPane(
    listsState: UiState<List<ShoppingList>>,
    selectedListId: String?,
    showArchived: Boolean,
    userPhotoUrl: String?,
    onToggleShowArchived: () -> Unit,
    onSelectList: (ShoppingList) -> Unit,
    onNewList: () -> Unit,
    onCreateStarterList: () -> Unit,
    onEditList: (ShoppingList) -> Unit,
    onToggleArchiveList: (ShoppingList) -> Unit,
    onDeleteList: (ShoppingList) -> Unit,
    onOpenAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.ShoppingBasket,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = onOpenAccount,
                    modifier = Modifier.testTag("account_button"),
                ) {
                    if (!userPhotoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = userPhotoUrl,
                            contentDescription = "Account menu",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Account menu",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            },
        )

        when (listsState) {
            is UiState.Loading -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            is UiState.Error -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = listsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }

            is UiState.Success -> {
                val lists = listsState.data
                val archivedCount = lists.count { it.archived }
                val visibleLists = remember(lists, showArchived) {
                    if (showArchived) lists else lists.filter { !it.archived }
                }

                if (lists.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.widthIn(max = 360.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_cart),
                                contentDescription = stringResource(R.string.empty_lists_cd),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(190.dp)
                                    .clip(RoundedCornerShape(24.dp)),
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                text = stringResource(R.string.empty_lists_title),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.empty_lists_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(22.dp))
                            Button(
                                onClick = onCreateStarterList,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("starter_list_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.action_starter_list))
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onNewList,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("empty_new_list_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.action_new_list))
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 96.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(key = "lists_header_row") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${visibleLists.size} ${if (visibleLists.size == 1) "List" else "Lists"}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (archivedCount > 0) {
                                    FilterChip(
                                        selected = showArchived,
                                        onClick = onToggleShowArchived,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Archive,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        label = {
                                            Text(
                                                if (showArchived) "Showing archived ($archivedCount)"
                                                else "Archived ($archivedCount)"
                                            )
                                        },
                                    )
                                }
                            }
                        }

                        if (visibleLists.isEmpty()) {
                            item(key = "all_archived_notice") {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(24.dp),
                                    ) {
                                        Text(
                                            text = "No active lists",
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Tap New List below or toggle Archived to restore a previous list.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(visibleLists, key = { it.id }) { list ->
                                ShoppingListCard(
                                    list = list,
                                    isSelected = list.id == selectedListId,
                                    onClick = { onSelectList(list) },
                                    onEdit = { onEditList(list) },
                                    onToggleArchive = { onToggleArchiveList(list) },
                                    onDelete = { onDeleteList(list) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListDetailPane(
    list: ShoppingList,
    itemsState: UiState<List<ShoppingItem>>,
    searchQuery: String,
    selectedCategory: AisleCategory?,
    hideChecked: Boolean,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (AisleCategory?) -> Unit,
    onToggleHideChecked: () -> Unit,
    onToggleItemChecked: (ShoppingItem) -> Unit,
    onIncrementQty: (ShoppingItem) -> Unit,
    onDecrementQty: (ShoppingItem) -> Unit,
    onEditItem: (ShoppingItem) -> Unit,
    onDeleteItem: (ShoppingItem) -> Unit,
    onClearChecked: (List<ShoppingItem>) -> Unit,
    onOpenQuickStaples: () -> Unit,
    onShareList: (List<ShoppingItem>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allItems = (itemsState as? UiState.Success)?.data.orEmpty()
    val checkedItems by remember(allItems) {
        derivedStateOf { allItems.filter { it.checked } }
    }

    val filteredItems by remember(allItems, searchQuery, selectedCategory, hideChecked) {
        derivedStateOf {
            allItems.filter { item ->
                val matchesSearch = searchQuery.isBlank() ||
                    item.name.contains(searchQuery.trim(), ignoreCase = true) ||
                    item.note.contains(searchQuery.trim(), ignoreCase = true)
                val matchesCategory = selectedCategory == null || item.resolvedCategory == selectedCategory
                val matchesChecked = !hideChecked || !item.checked
                matchesSearch && matchesCategory && matchesChecked
            }
        }
    }

    val groupedActive by remember(filteredItems) {
        derivedStateOf {
            filteredItems
                .filter { !it.checked }
                .groupBy { it.resolvedCategory }
                .toSortedMap(compareBy { it.sortOrder })
        }
    }
    val filteredChecked by remember(filteredItems) {
        derivedStateOf { filteredItems.filter { it.checked } }
    }

    Column(modifier = modifier) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
            navigationIcon = {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("back_to_lists_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                }
            },
            title = {
                Column {
                    Text(
                        text = list.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (list.storeName.isNotBlank()) {
                        Text(
                            text = list.storeName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            },
            actions = {
                TextButton(
                    onClick = onOpenQuickStaples,
                    modifier = Modifier.testTag("quick_staples_button"),
                ) {
                    Text(stringResource(R.string.action_quick_staples))
                }
                if (allItems.isNotEmpty()) {
                    IconButton(
                        onClick = { onShareList(allItems) },
                        modifier = Modifier.testTag("share_list_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = stringResource(R.string.action_share_list),
                        )
                    }
                }
                if (checkedItems.isNotEmpty()) {
                    IconButton(
                        onClick = { onClearChecked(checkedItems) },
                        modifier = Modifier.testTag("clear_checked_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ClearAll,
                            contentDescription = stringResource(R.string.action_clear_checked),
                        )
                    }
                }
            },
        )

        when (itemsState) {
            is UiState.Loading -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            is UiState.Error -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = itemsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }

            is UiState.Success -> {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "budget_summary") {
                        BudgetSummaryCard(
                            items = allItems,
                            budgetCents = list.budgetCents,
                        )
                    }

                    if (allItems.isNotEmpty()) {
                        item(key = "search_and_filters") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchChange,
                                    placeholder = { Text("Search items or notes…") },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Search, contentDescription = null)
                                    },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { onSearchChange("") }) {
                                                Icon(
                                                    Icons.Rounded.Close,
                                                    contentDescription = "Clear search",
                                                )
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("item_search_input"),
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilterChip(
                                        selected = selectedCategory == null,
                                        onClick = { onSelectCategory(null) },
                                        label = { Text("All aisles") },
                                    )
                                    FilterChip(
                                        selected = hideChecked,
                                        onClick = onToggleHideChecked,
                                        leadingIcon = {
                                            Icon(
                                                Icons.Outlined.VisibilityOff,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        label = { Text("Hide in cart") },
                                    )
                                    AisleCategory.entries.forEach { category ->
                                        val count = allItems.count { it.resolvedCategory == category && (!hideChecked || !it.checked) }
                                        if (count > 0) {
                                            FilterChip(
                                                selected = selectedCategory == category,
                                                onClick = {
                                                    onSelectCategory(if (selectedCategory == category) null else category)
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = category.icon(),
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                },
                                                label = { Text("${category.displayName} ($count)") },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (allItems.isEmpty()) {
                        item(key = "empty_items_card") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                shape = RoundedCornerShape(22.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(24.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ShoppingBasket,
                                        contentDescription = null,
                                        tint = list.resolvedColorTag.accentColor(),
                                        modifier = Modifier.size(44.dp),
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "No items in ${list.title} yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Tap Add Item below or browse Staples to fill your basket quickly.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    OutlinedButton(onClick = onOpenQuickStaples) {
                                        Text("Browse Quick Staples")
                                    }
                                }
                            }
                        }
                    } else if (filteredItems.isEmpty()) {
                        item(key = "no_filter_matches") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "No items match your current filter.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(20.dp),
                                )
                            }
                        }
                    } else {
                        groupedActive.forEach { (category, categoryItems) ->
                            item(key = "header_${category.name}") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                                ) {
                                    Icon(
                                        imageVector = category.icon(),
                                        contentDescription = null,
                                        tint = category.accentColor(),
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = category.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${categoryItems.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            items(categoryItems, key = { it.id }) { item ->
                                ShoppingItemRow(
                                    item = item,
                                    onToggleChecked = { onToggleItemChecked(item) },
                                    onDecrementQty = { onDecrementQty(item) },
                                    onIncrementQty = { onIncrementQty(item) },
                                    onEdit = { onEditItem(item) },
                                    onDelete = { onDeleteItem(item) },
                                )
                            }
                        }

                        if (filteredChecked.isNotEmpty()) {
                            item(key = "checked_section_header") {
                                Column(modifier = Modifier.padding(top = 8.dp)) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Outlined.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "In Cart (${filteredChecked.size})",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        AnimatedVisibility(visible = checkedItems.isNotEmpty()) {
                                            TextButton(onClick = { onClearChecked(checkedItems) }) {
                                                Text("Clear all")
                                            }
                                        }
                                    }
                                }
                            }

                            items(filteredChecked, key = { "checked_${it.id}" }) { item ->
                                ShoppingItemRow(
                                    item = item,
                                    onToggleChecked = { onToggleItemChecked(item) },
                                    onDecrementQty = { onDecrementQty(item) },
                                    onIncrementQty = { onIncrementQty(item) },
                                    onEdit = { onEditItem(item) },
                                    onDelete = { onDeleteItem(item) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildShareText(list: ShoppingList, items: List<ShoppingItem>): String {
    val sb = StringBuilder()
    sb.append(list.title)
    if (list.storeName.isNotBlank()) {
        sb.append(" (${list.storeName})")
    }
    sb.appendLine()
    sb.appendLine()
    items.groupBy { it.resolvedCategory }
        .toSortedMap(compareBy { it.sortOrder })
        .forEach { (category, catItems) ->
            sb.appendLine(category.displayName)
            catItems.forEach { item ->
                val mark = if (item.checked) "[x]" else "[ ]"
                val unitPart = if (item.unit.isNotBlank()) " ${item.unit}" else ""
                sb.appendLine("  $mark ${item.name} (${item.quantity}$unitPart)")
            }
            sb.appendLine()
        }
    return sb.toString().trim()
}
