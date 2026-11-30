package sa.harithi.masrofati.feature.categories

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.core.model.CategoryKind
import sa.harithi.masrofati.ui.components.CategoryBadge
import sa.harithi.masrofati.ui.components.ErrorState
import sa.harithi.masrofati.ui.components.LoadingState
import sa.harithi.masrofati.ui.components.money
import sa.harithi.masrofati.ui.theme.CategoryColorCount
import sa.harithi.masrofati.ui.theme.CategoryIconKeys
import sa.harithi.masrofati.ui.theme.Spacing
import sa.harithi.masrofati.ui.theme.categoryColor
import sa.harithi.masrofati.ui.theme.categoryIconRes

@Composable
fun CategoriesScreen(onBack: () -> Unit, viewModel: CategoriesViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is CategoriesEffect.ShowMessage -> snackbarHostState.showSnackbar(resources.getString(effect.message))
                }
            }
        }
    }

    CategoriesContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onAdd = viewModel::onAdd,
        onEdit = viewModel::onEdit,
        onEditorChange = viewModel::onEditorChange,
        onDismissEditor = viewModel::onDismissEditor,
        onSave = viewModel::onSave,
        onDelete = viewModel::onDelete,
        onRetry = onBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesContent(
    state: CategoriesUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (Category) -> Unit,
    onEditorChange: ((CategoryEditor) -> CategoryEditor) -> Unit,
    onDismissEditor: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.categories_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_category))
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        when (state) {
            CategoriesUiState.Loading -> LoadingState(Modifier.fillMaxSize().padding(innerPadding))
            CategoriesUiState.Error -> ErrorState(onRetry, Modifier.fillMaxSize().padding(innerPadding))
            is CategoriesUiState.Content -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().consumeWindowInsets(innerPadding),
                    contentPadding = PaddingValues(
                        top = innerPadding.calculateTopPadding(),
                        bottom = innerPadding.calculateBottomPadding() + 88.dp,
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    item(key = "hint") {
                        Text(
                            stringResource(R.string.categories_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(Spacing.md),
                        )
                    }
                    items(state.categories, key = { it.id }) { category ->
                        CategoryRow(
                            category = category,
                            onClick = { onEdit(category) },
                            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                        )
                    }
                }
                state.editor?.let { editor ->
                    CategoryEditorDialog(editor, onEditorChange, onDismissEditor, onSave, onDelete)
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(category: Category, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(category)
        Column(Modifier.weight(1f).padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
            Text(category.name, style = MaterialTheme.typography.bodyLarge)
            val subtitle = when {
                category.kind == CategoryKind.LOAN -> stringResource(R.string.category_loan_note)
                category.hints.isNotEmpty() -> category.hints.joinToString("، ")
                else -> ""
            }
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (category.monthlyBudget > 0) {
            Text(
                stringResource(R.string.budget_short, money(category.monthlyBudget)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Icon(
            painterResource(R.drawable.ic_edit),
            contentDescription = stringResource(R.string.edit),
            modifier = Modifier.padding(start = Spacing.sm),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditorDialog(
    editor: CategoryEditor,
    onChange: ((CategoryEditor) -> CategoryEditor) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    if (editor.confirmDelete) {
        AlertDialog(
            onDismissRequest = { onChange { it.copy(confirmDelete = false) } },
            title = { Text(stringResource(R.string.delete_category_title, editor.original?.name.orEmpty())) },
            text = { Text(stringResource(R.string.delete_category_message)) },
            confirmButton = { TextButton(onClick = onDelete) { Text(stringResource(R.string.delete)) } },
            dismissButton = {
                TextButton(onClick = { onChange { it.copy(confirmDelete = false) } }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (editor.original == null) R.string.add_category else R.string.edit_category))
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = editor.name,
                    onValueChange = { v -> onChange { it.copy(name = v.take(40)) } },
                    label = { Text(stringResource(R.string.category_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = editor.hints,
                    onValueChange = { v -> onChange { it.copy(hints = v.take(300)) } },
                    label = { Text(stringResource(R.string.category_hints)) },
                    supportingText = { Text(stringResource(R.string.category_hints_help)) },
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                )
                OutlinedTextField(
                    value = editor.budgetText,
                    onValueChange = { v ->
                        onChange { it.copy(budgetText = v.filter { c -> c.isDigit() || c == '.' || c == '٫' }.take(12)) }
                    },
                    label = { Text(stringResource(R.string.category_budget)) },
                    suffix = { Text(stringResource(R.string.currency_short)) },
                    supportingText = { Text(stringResource(R.string.category_budget_help)) },
                    isError = editor.budget == null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                )
                if (editor.original?.kind != CategoryKind.LOAN) {
                    Text(
                        stringResource(R.string.category_icon),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = Spacing.sm, bottom = Spacing.xs),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        CategoryIconKeys.forEach { key ->
                            val isSelected = key == editor.iconKey
                            Box(
                                Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    )
                                    .clickable(role = Role.RadioButton) { onChange { it.copy(iconKey = key) } }
                                    .semantics { selected = isSelected },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(painterResource(categoryIconRes(key)), contentDescription = null)
                            }
                        }
                    }
                }
                Text(
                    stringResource(R.string.category_color),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = Spacing.sm, bottom = Spacing.xs),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    val colorLabel = stringResource(R.string.category_color)
                    repeat(CategoryColorCount) { index ->
                        val isSelected = index == editor.colorIndex
                        Box(
                            Modifier
                                .size(48.dp)
                                .padding(Spacing.xs)
                                .clip(CircleShape)
                                .background(categoryColor(index))
                                .border(
                                    if (isSelected) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else BorderStroke(0.dp, categoryColor(index)),
                                    CircleShape,
                                )
                                .clickable(role = Role.RadioButton) { onChange { it.copy(colorIndex = index) } }
                                .semantics {
                                    selected = isSelected
                                    contentDescription = "$colorLabel ${index + 1}"
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
                Row(
                    Modifier.padding(top = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.preview), style = MaterialTheme.typography.labelLarge)
                    CategoryBadge(
                        Category(0, editor.name, editor.iconKey, editor.colorIndex, emptyList(), CategoryKind.NORMAL, 0, 0),
                        modifier = Modifier.padding(start = Spacing.sm),
                    )
                }
                if (editor.original?.isDeletable == true) {
                    TextButton(
                        onClick = { onChange { it.copy(confirmDelete = true) } },
                        modifier = Modifier.padding(top = Spacing.sm),
                    ) {
                        Text(stringResource(R.string.delete_category), color = MaterialTheme.colorScheme.error)
                    }
                } else if (editor.original != null) {
                    Text(
                        stringResource(R.string.category_system_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Spacing.sm),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onSave, enabled = editor.canSave) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
