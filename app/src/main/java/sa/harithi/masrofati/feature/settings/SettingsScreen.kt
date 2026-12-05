package sa.harithi.masrofati.feature.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import sa.harithi.masrofati.ui.theme.AppPalette
import sa.harithi.masrofati.ui.theme.LocalDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import java.time.LocalDate
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.common.FinancialPeriod
import sa.harithi.masrofati.core.common.Money
import sa.harithi.masrofati.core.datastore.ThemeMode
import sa.harithi.masrofati.core.datastore.UserSettings
import sa.harithi.masrofati.ui.components.LoadingState
import sa.harithi.masrofati.ui.components.money
import sa.harithi.masrofati.ui.theme.Spacing

private enum class SettingsDialog { NONE, BUDGET, MONTH_START, RESTORE }

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenCategories: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(viewModel, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is SettingsEffect.ShowMessage -> {
                        val text = if (effect.count != null) {
                            resources.getString(effect.message, effect.count)
                        } else {
                            resources.getString(effect.message)
                        }
                        snackbarHostState.showSnackbar(text)
                    }
                }
            }
        }
    }

    // الوصول للملفات عبر منتقي النظام (SAF): لا أذونات تخزين.
    val today = remember { LocalDate.now() }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let(viewModel::onExportCsv)
    }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(viewModel::onExportBackup)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::onImportBackup)
    }

    when (val current = settings) {
        null -> LoadingState(Modifier.fillMaxSize())
        else -> SettingsContent(
            settings = current,
            busy = busy,
            snackbarHostState = snackbarHostState,
            onBack = onBack,
            onOpenCategories = onOpenCategories,
            onThemeChange = viewModel::onThemeChange,
            onDynamicColorChange = viewModel::onDynamicColorChange,
            onPaletteChange = viewModel::onPaletteChange,
            onMonthStartDayChange = viewModel::onMonthStartDayChange,
            onBudgetChange = viewModel::onBudgetChange,
            onExportCsv = { csvLauncher.launch("masrofati-$today.csv") },
            onBackup = { backupLauncher.launch("masrofati-backup-$today.json") },
            onRestore = { restoreLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    settings: UserSettings,
    busy: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onOpenCategories: () -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onPaletteChange: (String) -> Unit,
    onMonthStartDayChange: (Int) -> Unit,
    onBudgetChange: (String) -> Boolean,
    onExportCsv: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
) {
    val context = LocalContext.current
    var dialog by rememberSaveable { mutableStateOf(SettingsDialog.NONE) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val w = Modifier.widthIn(max = 720.dp).fillMaxWidth()
            if (busy) LinearProgressIndicator(w)

            SectionTitle(stringResource(R.string.settings_budget_section), w)
            SettingRow(
                icon = R.drawable.ic_account_balance_wallet,
                title = stringResource(R.string.settings_monthly_budget),
                value = if (settings.monthlyBudget > 0) money(settings.monthlyBudget) else stringResource(R.string.not_set),
                onClick = { dialog = SettingsDialog.BUDGET },
                modifier = w,
            )
            SettingRow(
                icon = R.drawable.ic_calendar_month,
                title = stringResource(R.string.settings_month_start),
                value = stringResource(R.string.settings_month_start_value, settings.monthStartDay),
                onClick = { dialog = SettingsDialog.MONTH_START },
                modifier = w,
            )
            SettingRow(
                icon = R.drawable.ic_category,
                title = stringResource(R.string.categories_title),
                value = stringResource(R.string.settings_categories_value),
                onClick = onOpenCategories,
                modifier = w,
            )

            HorizontalDivider(w.padding(vertical = Spacing.sm))
            SectionTitle(stringResource(R.string.settings_data_section), w)
            SettingRow(
                icon = R.drawable.ic_download,
                title = stringResource(R.string.export_csv),
                value = stringResource(R.string.export_csv_desc),
                onClick = onExportCsv,
                enabled = !busy,
                modifier = w,
            )
            SettingRow(
                icon = R.drawable.ic_savings,
                title = stringResource(R.string.backup),
                value = stringResource(R.string.backup_desc),
                onClick = onBackup,
                enabled = !busy,
                modifier = w,
            )
            SettingRow(
                icon = R.drawable.ic_upload,
                title = stringResource(R.string.restore),
                value = stringResource(R.string.restore_desc),
                onClick = { dialog = SettingsDialog.RESTORE },
                enabled = !busy,
                modifier = w,
            )

            HorizontalDivider(w.padding(vertical = Spacing.sm))
            SectionTitle(stringResource(R.string.settings_palette), w)
            PalettePicker(
                selected = AppPalette.fromName(settings.palette),
                enabled = !settings.dynamicColor,
                onSelect = { onPaletteChange(it.name) },
                modifier = w,
            )
            if (settings.dynamicColor) {
                Text(
                    stringResource(R.string.settings_palette_dynamic_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = w.padding(horizontal = Spacing.md),
                )
            }

            SectionTitle(stringResource(R.string.settings_theme), w)
            Column(w.selectableGroup()) {
                ThemeMode.entries.forEach { mode ->
                    val label = when (mode) {
                        ThemeMode.SYSTEM -> R.string.settings_theme_system
                        ThemeMode.LIGHT -> R.string.settings_theme_light
                        ThemeMode.DARK -> R.string.settings_theme_dark
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = Spacing.minTouchTarget)
                            .selectable(
                                selected = settings.themeMode == mode,
                                onClick = { onThemeChange(mode) },
                                role = Role.RadioButton,
                            )
                            .padding(horizontal = Spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = settings.themeMode == mode, onClick = null)
                        Text(stringResource(label), Modifier.padding(start = Spacing.md))
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Row(
                    w
                        .heightIn(min = Spacing.minTouchTarget)
                        .toggleable(
                            value = settings.dynamicColor,
                            onValueChange = onDynamicColorChange,
                            role = Role.Switch,
                        )
                        .padding(horizontal = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.settings_dynamic_color), Modifier.weight(1f))
                    Switch(checked = settings.dynamicColor, onCheckedChange = null)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                TextButton(
                    onClick = {
                        // اختيار لغة التطبيق من إعدادات النظام (Per-app language).
                        try {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                            )
                        } catch (e: ActivityNotFoundException) {
                            // بعض الأجهزة لا توفر الشاشة؛ نتجاهل بهدوء.
                        }
                    },
                    modifier = w.padding(horizontal = Spacing.sm),
                ) { Text(stringResource(R.string.settings_language)) }
            }
            Text(
                stringResource(R.string.settings_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = w.padding(Spacing.md),
            )
        }
    }

    when (dialog) {
        SettingsDialog.NONE -> Unit
        SettingsDialog.BUDGET -> BudgetDialog(
            current = settings.monthlyBudget,
            onDismiss = { dialog = SettingsDialog.NONE },
            onSave = { text -> if (onBudgetChange(text)) dialog = SettingsDialog.NONE },
        )
        SettingsDialog.MONTH_START -> MonthStartDialog(
            current = settings.monthStartDay,
            onDismiss = { dialog = SettingsDialog.NONE },
            onSelect = { day ->
                onMonthStartDayChange(day)
                dialog = SettingsDialog.NONE
            },
        )
        SettingsDialog.RESTORE -> AlertDialog(
            onDismissRequest = { dialog = SettingsDialog.NONE },
            title = { Text(stringResource(R.string.restore)) },
            text = { Text(stringResource(R.string.restore_warning)) },
            confirmButton = {
                TextButton(onClick = {
                    dialog = SettingsDialog.NONE
                    onRestore()
                }) { Text(stringResource(R.string.restore_choose_file)) }
            },
            dismissButton = {
                TextButton(onClick = { dialog = SettingsDialog.NONE }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** معاينة صغيرة لكل نمط: دائرة بلونه الأساسي ونصف بلونه الثالث، واسمه تحتها. */
@Composable
private fun PalettePicker(
    selected: AppPalette,
    enabled: Boolean,
    onSelect: (AppPalette) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalDarkTheme.current
    Row(
        modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Spacing.sm)
            .selectableGroup(),
    ) {
        AppPalette.entries.forEach { palette ->
            val scheme = if (dark) palette.dark else palette.light
            val isSelected = palette == selected
            Column(
                Modifier
                    .width(84.dp)
                    .selectable(
                        selected = isSelected,
                        enabled = enabled,
                        onClick = { onSelect(palette) },
                        role = Role.RadioButton,
                    )
                    .padding(vertical = Spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape,
                        )
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(scheme.tertiary),
                    )
                }
                Text(
                    stringResource(palette.label),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(top = Spacing.xs),
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .padding(horizontal = Spacing.md, vertical = Spacing.sm)
            .semantics { heading() },
    )
}

@Composable
private fun SettingRow(
    @DrawableRes icon: Int,
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier
            .heightIn(min = 64.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f).padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BudgetDialog(current: Long, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(if (current > 0) Money.toEditableText(current) else "") }
    val invalid = text.isNotBlank() && Money.parseToHalalas(text) == null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_monthly_budget)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { v -> text = v.filter { it.isDigit() || it == '.' || it == '٫' }.take(12) },
                label = { Text(stringResource(R.string.amount)) },
                suffix = { Text(stringResource(R.string.currency_short)) },
                supportingText = { Text(stringResource(R.string.budget_help)) },
                isError = invalid,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text) }, enabled = !invalid) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun MonthStartDialog(current: Int, onDismiss: () -> Unit, onSelect: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_month_start)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.settings_month_start_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(
                    Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                        .selectableGroup(),
                ) {
                    (FinancialPeriod.MIN_START_DAY..FinancialPeriod.MAX_START_DAY).forEach { day ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = Spacing.minTouchTarget)
                                .selectable(selected = day == current, onClick = { onSelect(day) }, role = Role.RadioButton),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = day == current, onClick = null)
                            Text(
                                stringResource(R.string.settings_month_start_value, day),
                                Modifier.padding(start = Spacing.md),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
