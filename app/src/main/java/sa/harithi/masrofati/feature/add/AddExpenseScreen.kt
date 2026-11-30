package sa.harithi.masrofati.feature.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.core.model.CategoryKind
import sa.harithi.masrofati.ui.components.CategoryBadge
import sa.harithi.masrofati.ui.components.LoadingState
import sa.harithi.masrofati.ui.components.MessageState
import sa.harithi.masrofati.ui.components.shortDate
import sa.harithi.masrofati.ui.theme.AppTheme
import sa.harithi.masrofati.ui.theme.Spacing

@Composable
fun AddExpenseScreen(
    expenseId: Long,
    startAsLoan: Boolean,
    onDone: () -> Unit,
    viewModel: AddExpenseViewModel = hiltViewModel(),
) {
    LaunchedEffect(expenseId, startAsLoan) { viewModel.start(expenseId, startAsLoan) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    AddEffect.Done -> onDone()
                    is AddEffect.ShowMessage -> snackbarHostState.showSnackbar(resources.getString(effect.message))
                }
            }
        }
    }

    AddExpenseContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onClose = onDone,
        onAmountChange = viewModel::onAmountChange,
        onCategorySelect = viewModel::onCategorySelect,
        onNoteChange = viewModel::onNoteChange,
        onHintClick = viewModel::onHintClick,
        onPersonChange = viewModel::onPersonChange,
        onDateChange = viewModel::onDateChange,
        onSave = viewModel::onSave,
        onDelete = viewModel::onDelete,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExpenseContent(
    state: AddUiState,
    snackbarHostState: SnackbarHostState,
    onClose: () -> Unit,
    onAmountChange: (String) -> Unit,
    onCategorySelect: (Long) -> Unit,
    onNoteChange: (String) -> Unit,
    onHintClick: (String) -> Unit,
    onPersonChange: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val form = state as? AddUiState.Form
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            when {
                                form?.isEdit == true -> R.string.edit_expense
                                form?.isLoan == true -> R.string.add_loan
                                else -> R.string.add_expense
                            },
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close))
                    }
                },
                actions = {
                    if (form?.isEdit == true) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete))
                        }
                    }
                    if (form != null) {
                        TextButton(onClick = onSave, enabled = !form.isSaving) { Text(stringResource(R.string.save)) }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        when (state) {
            AddUiState.Loading -> LoadingState(Modifier.fillMaxSize().padding(innerPadding))
            AddUiState.NotFound -> MessageState(
                icon = R.drawable.ic_warning,
                title = stringResource(R.string.not_found_title),
                message = stringResource(R.string.not_found_message),
                actionLabel = stringResource(R.string.back),
                onAction = onClose,
                modifier = Modifier.fillMaxSize().padding(innerPadding),
            )
            is AddUiState.Form -> ExpenseForm(
                form = state,
                onAmountChange = onAmountChange,
                onCategorySelect = onCategorySelect,
                onNoteChange = onNoteChange,
                onHintClick = onHintClick,
                onPersonChange = onPersonChange,
                onDateChange = onDateChange,
                onSave = onSave,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
            )
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_expense_title)) },
            text = { Text(stringResource(R.string.delete_expense_message)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseForm(
    form: AddUiState.Form,
    onAmountChange: (String) -> Unit,
    onCategorySelect: (Long) -> Unit,
    onNoteChange: (String) -> Unit,
    onHintClick: (String) -> Unit,
    onPersonChange: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val amountFocus = remember { FocusRequester() }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    // التركيز على المبلغ فورًا لتسجيل العملية في ثوانٍ (في الإضافة الجديدة فقط).
    LaunchedEffect(Unit) { if (!form.isEdit) amountFocus.requestFocus() }

    Column(
        modifier = modifier.padding(horizontal = Spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val fieldModifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()

        OutlinedTextField(
            value = form.amountText,
            onValueChange = onAmountChange,
            label = { Text(stringResource(R.string.amount)) },
            suffix = { Text(stringResource(R.string.currency_short)) },
            textStyle = MaterialTheme.typography.headlineMedium.copy(textAlign = TextAlign.Center),
            singleLine = true,
            isError = form.showErrors && (form.amount == null) || form.amountInvalid,
            supportingText = if (form.amountInvalid || (form.showErrors && form.amount == null)) {
                { Text(stringResource(R.string.amount_error)) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSave() }),
            modifier = fieldModifier.padding(top = Spacing.md).focusRequester(amountFocus),
        )

        Text(
            stringResource(R.string.category),
            style = MaterialTheme.typography.titleSmall,
            modifier = fieldModifier.padding(top = Spacing.md, bottom = Spacing.sm),
        )
        FlowRow(
            modifier = fieldModifier,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            form.categories.forEach { category ->
                FilterChip(
                    selected = category.id == form.categoryId,
                    onClick = { onCategorySelect(category.id) },
                    label = { Text(category.name) },
                    leadingIcon = { CategoryBadge(category, size = 24.dp) },
                    modifier = Modifier.heightIn(min = 40.dp),
                )
            }
        }

        val selected = form.selectedCategory
        if (form.isLoan) {
            OutlinedTextField(
                value = form.personName,
                onValueChange = onPersonChange,
                label = { Text(stringResource(R.string.loan_person)) },
                singleLine = true,
                isError = form.showErrors && form.personMissing,
                supportingText = if (form.showErrors && form.personMissing) {
                    { Text(stringResource(R.string.loan_person_error)) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                modifier = fieldModifier.padding(top = Spacing.md),
            )
            if (form.personSuggestions.isNotEmpty()) {
                FlowRow(fieldModifier, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    form.personSuggestions.forEach { name ->
                        SuggestionChip(onClick = { onPersonChange(name) }, label = { Text(name) })
                    }
                }
            }
        }

        if (selected != null && selected.hints.isNotEmpty() && !form.isLoan) {
            Text(
                stringResource(R.string.quick_hints),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = fieldModifier.padding(top = Spacing.md),
            )
            FlowRow(fieldModifier, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                selected.hints.forEach { hint ->
                    SuggestionChip(onClick = { onHintClick(hint) }, label = { Text(hint) })
                }
            }
        }

        OutlinedTextField(
            value = form.note,
            onValueChange = onNoteChange,
            label = { Text(stringResource(R.string.note_optional)) },
            singleLine = false,
            maxLines = 3,
            supportingText = { Text("${form.note.length} / $MAX_NOTE_LENGTH") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = fieldModifier.padding(top = Spacing.sm),
        )

        Text(
            stringResource(R.string.date),
            style = MaterialTheme.typography.titleSmall,
            modifier = fieldModifier.padding(top = Spacing.sm, bottom = Spacing.xs),
        )
        FlowRow(fieldModifier, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            val isToday = form.date == form.today
            val isYesterday = form.date == form.today.minusDays(1)
            FilterChip(
                selected = isToday,
                onClick = { onDateChange(form.today) },
                label = { Text(stringResource(R.string.today)) },
            )
            FilterChip(
                selected = isYesterday,
                onClick = { onDateChange(form.today.minusDays(1)) },
                label = { Text(stringResource(R.string.yesterday)) },
            )
            AssistChip(
                onClick = { showDatePicker = true },
                label = {
                    Text(if (isToday || isYesterday) stringResource(R.string.pick_date) else shortDate(form.date))
                },
                leadingIcon = {
                    Icon(painterResource(R.drawable.ic_calendar_month), null, Modifier.size(18.dp))
                },
            )
        }

        Spacer(Modifier.height(Spacing.lg))
        Button(
            onClick = onSave,
            enabled = !form.isSaving,
            modifier = fieldModifier.heightIn(min = 52.dp),
        ) {
            Icon(painterResource(R.drawable.ic_check), contentDescription = null)
            Text(stringResource(R.string.save), Modifier.padding(start = Spacing.sm))
        }
        Spacer(Modifier.height(Spacing.xl))
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = form.date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        onDateChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showDatePicker = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Preview(name = "عربي", locale = "ar", showBackground = true)
@Composable
private fun AddPreview() {
    val today = LocalDate.of(2026, 11, 30)
    AppTheme {
        AddExpenseContent(
            state = AddUiState.Form(
                editing = null,
                categories = listOf(
                    Category(1, "المواد الغذائية", "cart", 0, listOf("خضروات", "فواكه"), CategoryKind.NORMAL, 0, 0),
                    Category(2, "السلف", "loan", 1, emptyList(), CategoryKind.LOAN, 0, 1),
                ),
                amountText = "45",
                categoryId = 1,
                note = "",
                date = today,
                today = today,
                personName = "",
                personSuggestions = emptyList(),
            ),
            snackbarHostState = SnackbarHostState(),
            onClose = {}, onAmountChange = {}, onCategorySelect = {}, onNoteChange = {}, onHintClick = {},
            onPersonChange = {}, onDateChange = {}, onSave = {}, onDelete = {},
        )
    }
}
