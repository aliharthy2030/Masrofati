package sa.harithi.masrofati

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import sa.harithi.masrofati.core.data.CategoryRepository
import sa.harithi.masrofati.core.data.SectionRepository
import sa.harithi.masrofati.core.datastore.SettingsRepository
import sa.harithi.masrofati.core.datastore.UserSettings

sealed interface MainUiState {
    data object Loading : MainUiState
    data class Ready(val settings: UserSettings) : MainUiState
}

@HiltViewModel
class MainViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    categoryRepository: CategoryRepository,
    sectionRepository: SectionRepository,
) : ViewModel() {

    init {
        // إنشاء التصنيفات العشرة الافتراضية عند أول تشغيل فقط.
        viewModelScope.launch {
            categoryRepository.ensureSeeded()
            sectionRepository.ensureSeeded()
        }
    }

    val uiState: StateFlow<MainUiState> = settingsRepository.settings
        .map<UserSettings, MainUiState> { MainUiState.Ready(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState.Loading)
}
