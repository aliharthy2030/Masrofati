package sa.harithi.masrofati.feature.settings

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import sa.harithi.masrofati.R
import sa.harithi.masrofati.core.common.Money
import sa.harithi.masrofati.core.data.BackupRepository
import sa.harithi.masrofati.core.data.InvalidBackupException
import sa.harithi.masrofati.core.datastore.SettingsRepository
import sa.harithi.masrofati.core.datastore.ThemeMode
import sa.harithi.masrofati.core.datastore.UserSettings

sealed interface SettingsEffect {
    data class ShowMessage(@StringRes val message: Int, val count: Int? = null) : SettingsEffect
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val backupRepository: BackupRepository,
) : ViewModel() {

    val settings: StateFlow<UserSettings?> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _effects = Channel<SettingsEffect>(Channel.BUFFERED)
    val effects: Flow<SettingsEffect> = _effects.receiveAsFlow()

    fun onThemeChange(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun onDynamicColorChange(enabled: Boolean) {
        viewModelScope.launch { repository.setDynamicColor(enabled) }
    }

    fun onPaletteChange(name: String) {
        viewModelScope.launch { repository.setPalette(name) }
    }

    fun onMonthStartDayChange(day: Int) {
        viewModelScope.launch { repository.setMonthStartDay(day) }
    }

    /** نص فارغ = إلغاء الميزانية. يعيد false إن كان المبلغ غير صالح. */
    fun onBudgetChange(text: String): Boolean {
        val value = if (text.isBlank()) 0L else Money.parseToHalalas(text) ?: return false
        viewModelScope.launch { repository.setMonthlyBudget(value) }
        return true
    }

    fun onExportCsv(uri: Uri) = runFileTask { backupRepository.exportCsv(uri) to R.string.export_done }

    fun onExportBackup(uri: Uri) = runFileTask { backupRepository.exportBackup(uri) to R.string.backup_done }

    fun onImportBackup(uri: Uri) = runFileTask { backupRepository.importBackup(uri) to R.string.restore_done }

    private fun runFileTask(block: suspend () -> Pair<Result<Int>, Int>) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            val (result, successMessage) = block()
            result
                .onSuccess { count -> _effects.send(SettingsEffect.ShowMessage(successMessage, count)) }
                .onFailure { e ->
                    val msg = if (e is InvalidBackupException) R.string.restore_invalid else R.string.file_error
                    _effects.send(SettingsEffect.ShowMessage(msg))
                }
            _busy.value = false
        }
    }
}
