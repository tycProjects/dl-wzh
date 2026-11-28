package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppLanguage
import com.example.data.model.CreateDraft
import com.example.data.model.ThemeMode
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.PreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PreferencesViewModel(
    private val prefsRepo: PreferencesRepository
) : ViewModel() {

    val preferencesState: StateFlow<AppPreferences?> = prefsRepo.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null
        )

    fun setLanguage(language: AppLanguage, markSelected: Boolean = true) {
        viewModelScope.launch {
            prefsRepo.setLanguage(language, markSelected)
        }
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            prefsRepo.toggleLanguage()
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            prefsRepo.setOnboardingCompleted(true)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            prefsRepo.setThemeMode(mode)
        }
    }

    fun saveDraft(draft: CreateDraft) {
        viewModelScope.launch {
            prefsRepo.saveDraft(draft)
        }
    }

    fun deleteDraft(draftId: String) {
        viewModelScope.launch {
            prefsRepo.deleteDraft(draftId)
        }
    }
}
