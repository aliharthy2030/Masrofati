package sa.harithi.masrofati.feature.sections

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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import sa.harithi.masrofati.core.model.Section
import sa.harithi.masrofati.core.model.SectionType
import sa.harithi.masrofati.ui.components.CategoryBadge
import sa.harithi.masrofati.ui.components.ErrorState
import sa.harithi.masrofati.ui.components.LoadingState
import sa.harithi.masrofati.ui.components.money
import sa.harithi.masrofati.ui.components.shortDate
import sa.harithi.masrofati.ui.theme.CategoryColorCount
import sa.harithi.masrofati.ui.theme.CategoryIconKeys
import sa.harithi.masrofati.ui.theme.Spacing
import sa.harithi.masrofati.ui.theme.categoryColor
import sa.harithi.masrofati.ui.theme.categoryIconRes

@Composable
fun SectionsScreen(onOpenSection: (Long) -> Unit, viewModel: SectionsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is SectionsEffect.ShowMessage -> snackbarHostState.showSnackbar(resources.getString(effect.message))
                }
            }
        }
    }

    SectionsContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onOpenSection = onOpenSection,
        onAdd = viewModel::onAdd,
        onEdit = viewModel::onEdit,
        onEditorChange = viewModel::onEditorChange,
        onDismissEditor = viewModel::onDismissEditor,
        onSave = viewModel::onSave,
        onDelete = viewModel::onDelete,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectionsContent(
    state: SectionsUiState,
    snackbarHostState: SnackbarHostState,
    onOpenSection: (Long) -> Unit,
    onAdd: () -> Unit,
    onEdit: (Section) -> Unit,
    onEditorChange: ((SectionEditor) -> SectionEditor) -> Unit,
    onDismissEditor: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.tab_sections)) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(stringResource(R.string.add_section)) },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        when (state) {
            SectionsUiState.Loading -> LoadingState(Modifier.fillMaxSize().padding(innerPadding))
            SectionsUiState.Error -> ErrorState(onAdd, Modifier.fillMaxSize().padding(innerPadding))
            is SectionsUiState.Content -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().consumeWindowInsets(innerPadding),
                    contentPadding = PaddingValues(
                        top = innerPadding.calculateTopPadding(),
                        bottom = innerPadding.calculateBottomPadding() + 88.dp,
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    item(key = "hint") {
                        Text(
                            stringResource(R.string.sections_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = Spacing.md),
                        )
                    }
                    items(state.items, key = { it.section.id }) { summary ->
                        SectionCard(
                            summary = summary,
                            onClick = { onOpenSection(summary.section.id) },
                            onEdit = { onEdit(summary.section) },
                            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = Spacing.md),
                        )
                    }
                }
                state.editor?.let { SectionEditorDialog(it, onEditorChange, onDismissEditor, onSave, onDelete) }
            }
        }
    }
}

@Composable
private fun SectionCard(summary: SectionSummary, onClick: () -> Unit, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    val section = summary.section
    Card(onClick = onClick, modifier = modifier) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(start = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryBadge(section.asBadge(), size = 44.dp)
            Column(Modifier.weight(1f).padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
                Text(section.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    sectionSubtitle(summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (summary.overdue > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
            if (summary.amount > 0) {
                Text(money(summary.amount), style = MaterialTheme.typography.titleSmall)
            }
            IconButton(onClick = onEdit) {
                Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.edit_section))
            }
        }
    }
}

@Composable
private fun sectionSubtitle(summary: SectionSummary): String {
    val typeLabel = stringResource(summary.section.type.label())
    val detail = when (summary.section.type) {
        SectionType.TRACKING -> pluralStringResource(R.plurals.open_items_count, summary.count, summary.count)
        SectionType.OBLIGATIONS -> when {
            summary.overdue > 0 -> pluralStringResource(R.plurals.overdue_count, summary.overdue, summary.overdue)
            summary.nextDue != null -> stringResource(R.string.next_due_on, shortDate(summary.nextDue))
            else -> stringResource(R.string.no_upcoming_obligations)
        }
        SectionType.NOTES -> pluralStringResource(R.plurals.notes_count, summary.count, summary.count)
    }
    return "$typeLabel · $detail"
}

fun SectionType.label(): Int = when (this) {
    SectionType.TRACKING -> R.string.section_type_tracking
    SectionType.OBLIGATIONS -> R.string.section_type_obligations
    SectionType.NOTES -> R.string.section_type_notes
}

private fun SectionType.description(): Int = when (this) {
    SectionType.TRACKING -> R.string.section_type_tracking_desc
    SectionType.OBLIGATIONS -> R.string.section_type_obligations_desc
    SectionType.NOTES -> R.string.section_type_notes_desc
}

/** يعيد استخدام شارة التصنيف (أيقونة ولون) لعرض القسم. */
fun Section.asBadge() = Category(id, name, iconKey, colorIndex, emptyList(), CategoryKind.NORMAL, 0, 0)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SectionEditorDialog(
    editor: SectionEditor,
    onChange: ((SectionEditor) -> SectionEditor) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    if (editor.confirmDelete) {
        AlertDialog(
            onDismissRequest = { onChange { it.copy(confirmDelete = false) } },
            title = { Text(stringResource(R.string.delete_section_title, editor.original?.name.orEmpty())) },
            text = { Text(stringResource(R.string.delete_section_message)) },
            confirmButton = { TextButton(onClick = onDelete) { Text(stringResource(R.string.delete)) } },
            dismissButton = {
                TextButton(onClick = { onChange { it.copy(confirmDelete = false) } }) { Text(stringResource(R.string.cancel)) }
            },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (editor.original == null) R.string.add_section else R.string.edit_section)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = editor.name,
                    onValueChange = { v -> onChange { it.copy(name = v.take(40)) } },
                    label = { Text(stringResource(R.string.section_name)) },
                    placeholder = { Text(stringResource(R.string.section_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.section_type),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.xs),
                )
                if (editor.original != null) {
                    // نوع القسم ثابت بعد إنشائه حتى لا تضيع بياناته.
                    Text(
                        stringResource(editor.type.label()) + " — " + stringResource(R.string.section_type_fixed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(Modifier.selectableGroup()) {
                        SectionType.entries.forEach { type ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Spacing.minTouchTarget)
                                    .selectable(
                                        selected = editor.type == type,
                                        onClick = { onChange { it.copy(type = type) } },
                                        role = Role.RadioButton,
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = editor.type == type, onClick = null)
                                Column(Modifier.padding(start = Spacing.sm, top = Spacing.xs, bottom = Spacing.xs)) {
                                    Text(stringResource(type.label()), style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        stringResource(type.description()),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                Text(
                    stringResource(R.string.category_icon),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.xs),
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
                            Icon(
                                painterResource(categoryIconRes(key)),
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                Text(
                    stringResource(R.string.category_color),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.xs),
                )
                val colorLabel = stringResource(R.string.category_color)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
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
                        )
                    }
                }
                if (editor.original?.isDeletable == true) {
                    TextButton(
                        onClick = { onChange { it.copy(confirmDelete = true) } },
                        modifier = Modifier.padding(top = Spacing.sm),
                    ) { Text(stringResource(R.string.delete_section), color = MaterialTheme.colorScheme.error) }
                } else if (editor.original != null) {
                    Text(
                        stringResource(R.string.section_system_note),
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
