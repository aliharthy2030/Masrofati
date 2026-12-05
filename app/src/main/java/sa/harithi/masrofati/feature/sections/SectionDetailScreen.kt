package sa.harithi.masrofati.feature.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.common.Money
import sa.harithi.masrofati.core.model.Category
import sa.harithi.masrofati.core.model.FinanceNote
import sa.harithi.masrofati.core.model.Obligation
import sa.harithi.masrofati.core.model.Section
import sa.harithi.masrofati.core.model.SectionType
import sa.harithi.masrofati.feature.loans.LoansScreen
import sa.harithi.masrofati.ui.components.AppDatePickerDialog
import sa.harithi.masrofati.ui.components.CategoryBadge
import sa.harithi.masrofati.ui.components.ErrorState
import sa.harithi.masrofati.ui.components.LoadingState
import sa.harithi.masrofati.ui.components.MessageState
import sa.harithi.masrofati.ui.components.SectionHeader
import sa.harithi.masrofati.ui.components.localNumber
import sa.harithi.masrofati.ui.components.money
import sa.harithi.masrofati.ui.components.shortDate
import sa.harithi.masrofati.ui.theme.Spacing

/** يحدد نوع القسم ثم يعرض محتواه: متابعة مبالغ، أو التزامات، أو ملاحظات. */
@Composable
fun SectionDetailScreen(
    sectionId: Long,
    onBack: () -> Unit,
    onOpenLoan: (Long) -> Unit,
    viewModel: SectionDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(sectionId) { viewModel.start(sectionId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    when (val current = state) {
        SectionDetailUiState.Loading -> LoadingState(Modifier.fillMaxSize())
        SectionDetailUiState.NotFound -> MessageState(
            icon = R.drawable.ic_warning,
            title = stringResource(R.string.not_found_title),
            message = stringResource(R.string.not_found_message),
            actionLabel = stringResource(R.string.back),
            onAction = onBack,
            modifier = Modifier.fillMaxSize(),
        )
        is SectionDetailUiState.Content -> when (current.section.type) {
            SectionType.TRACKING -> LoansScreen(
                sectionId = current.section.id,
                title = current.section.name,
                isLoans = current.section.isLoans,
                onBack = onBack,
                onOpenLoan = onOpenLoan,
            )
            SectionType.OBLIGATIONS -> ObligationsScreen(current.section, onBack)
            SectionType.NOTES -> NotesScreen(current.section, onBack)
        }
    }
}

@Composable
private fun CollectEffects(effects: Flow<SectionItemsEffect>, snackbarHostState: SnackbarHostState, onSaved: () -> Unit) {
    val resources = LocalResources.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(effects, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            effects.collect { effect ->
                when (effect) {
                    SectionItemsEffect.Saved -> onSaved()
                    is SectionItemsEffect.ShowMessage -> snackbarHostState.showSnackbar(resources.getString(effect.message))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SectionScaffold(
    section: Section,
    addLabel: String,
    onAdd: () -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(section.name) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text(addLabel) },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        content = content,
    )
}

// ───────────── الالتزامات ─────────────

/** حالة النافذة المفتوحة: 0 = لا شيء، -1 = إضافة، وغير ذلك = معرّف العنصر. */
private const val NONE = 0L
private const val NEW = -1L

@Composable
private fun ObligationsScreen(section: Section, onBack: () -> Unit, viewModel: ObligationsViewModel = hiltViewModel()) {
    LaunchedEffect(section.id) { viewModel.start(section.id) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var editingId by rememberSaveable { mutableLongStateOf(NONE) }
    var payingId by rememberSaveable { mutableLongStateOf(NONE) }
    CollectEffects(viewModel.effects, snackbarHostState) {
        editingId = NONE
        payingId = NONE
    }

    SectionScaffold(section, stringResource(R.string.add_obligation), { editingId = NEW }, onBack, snackbarHostState) { innerPadding ->
        when (val s = state) {
            ObligationsUiState.Loading -> LoadingState(Modifier.fillMaxSize().padding(innerPadding))
            ObligationsUiState.Error -> ErrorState(onBack, Modifier.fillMaxSize().padding(innerPadding))
            is ObligationsUiState.Content -> if (s.isEmpty) {
                MessageState(
                    icon = R.drawable.ic_event_upcoming,
                    title = stringResource(R.string.obligations_empty_title),
                    message = stringResource(R.string.obligations_empty_message),
                    actionLabel = stringResource(R.string.add_obligation),
                    onAction = { editingId = NEW },
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                )
            } else {
                ObligationsList(
                    state = s,
                    contentPadding = innerPadding,
                    onEdit = { editingId = it.id },
                    onPay = { payingId = it.id },
                    onUnpay = { viewModel.onMarkUnpaid(it.id) },
                    modifier = Modifier.fillMaxSize().consumeWindowInsets(innerPadding),
                )
            }
        }
    }

    val content = state as? ObligationsUiState.Content
    val all = content?.let { it.overdue + it.upcoming + it.paid }.orEmpty()
    if (editingId != NONE) {
        ObligationEditorDialog(
            original = all.firstOrNull { it.id == editingId },
            today = content?.today ?: LocalDate.now(),
            onDismiss = { editingId = NONE },
            onSave = { title, amount, due, recurring, note -> viewModel.onSave(editingId.coerceAtLeast(0), title, amount, due, recurring, note) },
            onDelete = { viewModel.onDelete(editingId) },
        )
    }
    val paying = all.firstOrNull { it.id == payingId }
    if (paying != null && content != null) {
        PayDialog(
            obligation = paying,
            categories = content.categories,
            onDismiss = { payingId = NONE },
            onConfirm = { categoryId -> viewModel.onMarkPaid(paying.id, categoryId) },
        )
    }
}

@Composable
private fun ObligationsList(
    state: ObligationsUiState.Content,
    contentPadding: PaddingValues,
    onEdit: (Obligation) -> Unit,
    onPay: (Obligation) -> Unit,
    onUnpay: (Obligation) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(top = contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding() + 88.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        val w = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = Spacing.md)
        item(key = "summary") {
            Card(
                modifier = w,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                Row(Modifier.padding(Spacing.lg)) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.obligations_unpaid_total), style = MaterialTheme.typography.labelLarge)
                        Text(money(state.unpaidTotal), style = MaterialTheme.typography.headlineSmall)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.obligations_due_30), style = MaterialTheme.typography.labelLarge)
                        Text(money(state.dueIn30Days), style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
        }
        if (state.overdue.isNotEmpty()) {
            item(key = "h_overdue") { SectionHeader(stringResource(R.string.obligations_overdue), Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
            items(state.overdue, key = { it.id }) { ObligationCard(it, state.today, onEdit, onPay, onUnpay, w) }
        }
        if (state.upcoming.isNotEmpty()) {
            item(key = "h_upcoming") { SectionHeader(stringResource(R.string.obligations_upcoming), Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
            items(state.upcoming, key = { it.id }) { ObligationCard(it, state.today, onEdit, onPay, onUnpay, w) }
        }
        if (state.paid.isNotEmpty()) {
            item(key = "h_paid") { SectionHeader(stringResource(R.string.obligations_paid), Modifier.widthIn(max = 720.dp).fillMaxWidth()) }
            items(state.paid, key = { it.id }) { ObligationCard(it, state.today, onEdit, onPay, onUnpay, w) }
        }
    }
}

@Composable
private fun ObligationCard(
    item: Obligation,
    today: LocalDate,
    onEdit: (Obligation) -> Unit,
    onPay: (Obligation) -> Unit,
    onUnpay: (Obligation) -> Unit,
    modifier: Modifier = Modifier,
) {
    val overdue = item.isOverdue(today)
    Card(
        onClick = { onEdit(item) },
        modifier = modifier,
        colors = if (overdue) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer)
        } else {
            CardDefaults.cardColors()
        },
    ) {
        Row(Modifier.padding(start = Spacing.md, end = Spacing.sm, top = Spacing.sm, bottom = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (item.recurringMonthly) {
                        Icon(
                            painterResource(R.drawable.ic_event_repeat),
                            contentDescription = stringResource(R.string.obligation_recurring),
                            modifier = Modifier.padding(start = Spacing.xs).size(16.dp),
                        )
                    }
                }
                Text(money(item.amount), style = MaterialTheme.typography.titleMedium)
                Text(obligationStatus(item, today), style = MaterialTheme.typography.bodySmall)
            }
            if (item.isPaid) {
                TextButton(onClick = { onUnpay(item) }) { Text(stringResource(R.string.obligation_unpay)) }
            } else {
                FilledTonalButton(onClick = { onPay(item) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(Spacing.xs))
                    Text(stringResource(R.string.obligation_pay))
                }
            }
        }
    }
}

@Composable
private fun obligationStatus(item: Obligation, today: LocalDate): String {
    val days = item.daysUntilDue(today)
    return when {
        item.isPaid -> stringResource(R.string.obligation_paid_on, shortDate(item.paidDate ?: item.dueDate))
        days < 0 -> stringResource(R.string.obligation_overdue_days, localNumber(-days), shortDate(item.dueDate))
        days == 0L -> stringResource(R.string.obligation_due_today)
        days == 1L -> stringResource(R.string.obligation_due_tomorrow)
        else -> stringResource(R.string.obligation_due_in, localNumber(days), shortDate(item.dueDate))
    }
}

@Composable
private fun ObligationEditorDialog(
    original: Obligation?,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (title: String, amount: String, due: LocalDate, recurring: Boolean, note: String) -> Unit,
    onDelete: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(original?.title.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf(original?.amount?.let(Money::toEditableText).orEmpty()) }
    var dueDay by rememberSaveable { mutableLongStateOf((original?.dueDate ?: today).toEpochDay()) }
    var recurring by rememberSaveable { mutableStateOf(original?.recurringMonthly ?: false) }
    var note by rememberSaveable { mutableStateOf(original?.note.orEmpty()) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val valid = title.isNotBlank() && Money.parseToHalalas(amount) != null

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_obligation_title)) },
            text = { Text(stringResource(R.string.delete_obligation_message)) },
            confirmButton = { TextButton(onClick = onDelete) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (original == null) R.string.add_obligation else R.string.edit_obligation)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(60) },
                    label = { Text(stringResource(R.string.obligation_title)) },
                    placeholder = { Text(stringResource(R.string.obligation_title_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { v -> amount = v.filter { it.isDigit() || it == '.' || it == '٫' || it == ',' }.take(12) },
                    label = { Text(stringResource(R.string.amount)) },
                    suffix = { Text(stringResource(R.string.currency_short)) },
                    singleLine = true,
                    isError = amount.isNotBlank() && Money.parseToHalalas(amount) == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                )
                AssistChip(
                    onClick = { pickDate = true },
                    label = { Text(stringResource(R.string.obligation_due_date, shortDate(LocalDate.ofEpochDay(dueDay)))) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_calendar_month), null, Modifier.size(18.dp)) },
                    modifier = Modifier.padding(top = Spacing.sm),
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Spacing.minTouchTarget)
                        .toggleable(value = recurring, onValueChange = { recurring = it }, role = Role.Switch),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.obligation_recurring), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.obligation_recurring_help),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = recurring, onCheckedChange = null)
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text(stringResource(R.string.note_optional)) },
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                )
                if (original != null) {
                    TextButton(onClick = { confirmDelete = true }, modifier = Modifier.padding(top = Spacing.sm)) {
                        Text(stringResource(R.string.delete_obligation_title), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(title, amount, LocalDate.ofEpochDay(dueDay), recurring, note) }, enabled = valid) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )

    if (pickDate) {
        AppDatePickerDialog(
            initial = LocalDate.ofEpochDay(dueDay),
            onDismiss = { pickDate = false },
            onPick = { dueDay = it.toEpochDay() },
        )
    }
}

/** تأكيد الدفع مع خيار تسجيله مصروفًا في تصنيف حتى يظهر في التقارير. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PayDialog(
    obligation: Obligation,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onConfirm: (categoryId: Long?) -> Unit,
) {
    var record by rememberSaveable { mutableStateOf(true) }
    var categoryId by rememberSaveable { mutableLongStateOf(categories.firstOrNull { it.iconKey == "home" }?.id ?: categories.firstOrNull()?.id ?: 0L) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.obligation_pay_title, obligation.title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(money(obligation.amount), style = MaterialTheme.typography.headlineSmall)
                if (obligation.recurringMonthly) {
                    Text(
                        stringResource(R.string.obligation_next_created),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Spacing.minTouchTarget)
                        .toggleable(value = record, onValueChange = { record = it }, role = Role.Checkbox),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = record, onCheckedChange = null)
                    Text(stringResource(R.string.obligation_record_expense), Modifier.padding(start = Spacing.sm))
                }
                if (record) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        categories.forEach { c ->
                            FilterChip(
                                selected = c.id == categoryId,
                                onClick = { categoryId = c.id },
                                label = { Text(c.name) },
                                leadingIcon = { CategoryBadge(c, size = 24.dp) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(if (record && categoryId != 0L) categoryId else null) }) {
                Text(stringResource(R.string.obligation_pay))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

// ───────────── الملاحظات ─────────────

@Composable
private fun NotesScreen(section: Section, onBack: () -> Unit, viewModel: NotesViewModel = hiltViewModel()) {
    LaunchedEffect(section.id) { viewModel.start(section.id) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var editingId by rememberSaveable { mutableLongStateOf(NONE) }
    CollectEffects(viewModel.effects, snackbarHostState) { editingId = NONE }

    SectionScaffold(section, stringResource(R.string.add_note), { editingId = NEW }, onBack, snackbarHostState) { innerPadding ->
        when (val s = state) {
            NotesUiState.Loading -> LoadingState(Modifier.fillMaxSize().padding(innerPadding))
            NotesUiState.Error -> ErrorState(onBack, Modifier.fillMaxSize().padding(innerPadding))
            is NotesUiState.Content -> if (s.notes.isEmpty()) {
                MessageState(
                    icon = R.drawable.ic_sticky_note_2,
                    title = stringResource(R.string.notes_empty_title),
                    message = stringResource(R.string.notes_empty_message),
                    actionLabel = stringResource(R.string.add_note),
                    onAction = { editingId = NEW },
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().consumeWindowInsets(innerPadding),
                    contentPadding = PaddingValues(top = innerPadding.calculateTopPadding(), bottom = innerPadding.calculateBottomPadding() + 88.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    val w = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = Spacing.md)
                    item(key = "count") {
                        Row(w, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                pluralStringResource(R.plurals.notes_count, s.notes.size, s.notes.size),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            if (s.total > 0) Text(stringResource(R.string.total_value, money(s.total)), style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    items(s.notes, key = { it.id }) { note -> NoteCard(note, onClick = { editingId = note.id }, modifier = w) }
                }
            }
        }
    }

    if (editingId != NONE) {
        val notes = (state as? NotesUiState.Content)?.notes.orEmpty()
        NoteEditorDialog(
            original = notes.firstOrNull { it.id == editingId },
            onDismiss = { editingId = NONE },
            onSave = { title, body, amount -> viewModel.onSave(editingId.coerceAtLeast(0), title, body, amount) },
            onDelete = { viewModel.onDelete(editingId) },
        )
    }
}

@Composable
private fun NoteCard(note: FinanceNote, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(onClick = onClick, modifier = modifier) {
        Column(Modifier.padding(Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    note.title.ifBlank { note.body.lineSequence().firstOrNull().orEmpty() },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (note.amount > 0) Text(money(note.amount), style = MaterialTheme.typography.titleSmall)
            }
            if (note.body.isNotBlank() && note.title.isNotBlank()) {
                Text(
                    note.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun NoteEditorDialog(
    original: FinanceNote?,
    onDismiss: () -> Unit,
    onSave: (title: String, body: String, amount: String) -> Unit,
    onDelete: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(original?.title.orEmpty()) }
    var body by rememberSaveable { mutableStateOf(original?.body.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf(original?.amount?.takeIf { it > 0 }?.let(Money::toEditableText).orEmpty()) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val amountInvalid = amount.isNotBlank() && Money.parseToHalalas(amount) == null
    val valid = (title.isNotBlank() || body.isNotBlank()) && !amountInvalid

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_note_title)) },
            confirmButton = { TextButton(onClick = onDelete) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (original == null) R.string.add_note else R.string.edit_note)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text(stringResource(R.string.note_title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it.take(2000) },
                    label = { Text(stringResource(R.string.note_body)) },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { v -> amount = v.filter { it.isDigit() || it == '.' || it == '٫' || it == ',' }.take(12) },
                    label = { Text(stringResource(R.string.note_amount_optional)) },
                    suffix = { Text(stringResource(R.string.currency_short)) },
                    singleLine = true,
                    isError = amountInvalid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                )
                if (original != null) {
                    TextButton(onClick = { confirmDelete = true }, modifier = Modifier.padding(top = Spacing.sm)) {
                        Text(stringResource(R.string.delete_note_title), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(title, body, amount) }, enabled = valid) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
