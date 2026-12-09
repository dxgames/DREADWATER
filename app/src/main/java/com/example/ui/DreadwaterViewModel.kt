package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.browser.GameUrlPolicy
import com.example.browser.IndexUpdateChecker
import com.example.notifications.UpdatePreferences
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DreadwaterUiState(
    val isLoading: Boolean = true,
    val progress: Int = 0,
    val hasError: Boolean = false,
    val errorDescription: String? = null,
    val canGoBack: Boolean = false,
    val isMenuOpen: Boolean = false,
    val isHtmlFullscreen: Boolean = false,
    val blockedNoticeVisible: Boolean = false,
    val isCheckingUpdates: Boolean = false,
    val updateNoticeVisible: Boolean = false,
    val reloadSignal: Int = 0,
    val webViewGeneration: Int = 0,
)

class DreadwaterViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(DreadwaterUiState())
    val uiState: StateFlow<DreadwaterUiState> = _uiState.asStateFlow()

    private var blockedNoticeJob: Job? = null
    private var updateNoticeJob: Job? = null
    private var updateCheckJob: Job? = null
    private var knownIndexSignature: String? =
        UpdatePreferences.getLastKnownSignature(application)
    private var hasEnteredBackground = false
    private var consecutiveCrashCount = 0

    init {
        captureInitialIndexSignature()
    }

    private fun captureInitialIndexSignature() {
        viewModelScope.launch {
            val signature = IndexUpdateChecker.fetchIndexSignature(GameUrlPolicy.TARGET_URL)
            if (signature != null) {
                knownIndexSignature = signature
                UpdatePreferences.setLastKnownSignature(getApplication(), signature)
            }
        }
    }

    fun onAppStopped() {
        hasEnteredBackground = true
    }

    fun onAppStarted() {
        if (!hasEnteredBackground) return
        hasEnteredBackground = false
        checkForIndexUpdates()
    }

    fun forceUpdateCheckFromNotification() {
        checkForIndexUpdates()
    }

    private fun checkForIndexUpdates() {
        if (updateCheckJob?.isActive == true) return
        updateCheckJob = viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdates = true) }
            val latestSignature = IndexUpdateChecker.fetchIndexSignature(GameUrlPolicy.TARGET_URL)
            _uiState.update { it.copy(isCheckingUpdates = false) }

            if (latestSignature != null) {
                val previous = knownIndexSignature
                if (previous == null || previous != latestSignature || _uiState.value.hasError) {
                    knownIndexSignature = latestSignature
                    UpdatePreferences.setLastKnownSignature(getApplication(), latestSignature)
                    showUpdateNotice()
                    _uiState.update {
                        it.copy(
                            isLoading = true,
                            progress = 0,
                            hasError = false,
                            errorDescription = null,
                            isMenuOpen = false,
                            reloadSignal = it.reloadSignal + 1,
                        )
                    }
                }
            }
        }
    }

    private fun showUpdateNotice() {
        updateNoticeJob?.cancel()
        _uiState.update { it.copy(updateNoticeVisible = true) }
        updateNoticeJob = viewModelScope.launch {
            delay(2800L)
            _uiState.update { it.copy(updateNoticeVisible = false) }
        }
    }

    fun onPageStarted() {
        _uiState.update {
            it.copy(
                isLoading = true,
                hasError = false,
                errorDescription = null,
            )
        }
    }

    fun onProgressChanged(progress: Int, canGoBack: Boolean) {
        val clamped = progress.coerceIn(0, 100)
        _uiState.update { state ->
            state.copy(
                progress = clamped,
                isLoading = if (clamped >= 95 && !state.hasError) false else state.isLoading,
                canGoBack = canGoBack,
            )
        }
    }

    fun onPageFinished(canGoBack: Boolean) {
        consecutiveCrashCount = 0
        _uiState.update {
            it.copy(
                isLoading = false,
                progress = 100,
                canGoBack = canGoBack,
            )
        }
    }

    fun onMainFrameError(description: String?) {
        _uiState.update {
            it.copy(
                isLoading = false,
                hasError = true,
                errorDescription = description,
            )
        }
    }

    fun onRendererProcessGone(didCrash: Boolean) {
        consecutiveCrashCount += 1
        if (consecutiveCrashCount <= 1) {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    progress = 0,
                    hasError = false,
                    errorDescription = null,
                    isHtmlFullscreen = false,
                    webViewGeneration = it.webViewGeneration + 1,
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    hasError = true,
                    isHtmlFullscreen = false,
                    errorDescription = if (didCrash) "Renderer crashed" else "Renderer terminated",
                )
            }
        }
    }

    fun retryLoad() {
        consecutiveCrashCount = 0
        captureInitialIndexSignature()
        _uiState.update { state ->
            if (state.hasError) {
                state.copy(
                    isLoading = true,
                    progress = 0,
                    hasError = false,
                    errorDescription = null,
                    isMenuOpen = false,
                    webViewGeneration = state.webViewGeneration + 1,
                )
            } else {
                state.copy(
                    isLoading = true,
                    progress = 0,
                    hasError = false,
                    errorDescription = null,
                    isMenuOpen = false,
                    reloadSignal = state.reloadSignal + 1,
                )
            }
        }
    }

    fun setMenuOpen(open: Boolean) {
        _uiState.update { it.copy(isMenuOpen = open) }
    }

    fun setHtmlFullscreen(fullscreen: Boolean) {
        _uiState.update { it.copy(isHtmlFullscreen = fullscreen) }
    }

    fun onNavigationBlocked() {
        blockedNoticeJob?.cancel()
        _uiState.update { it.copy(blockedNoticeVisible = true) }
        blockedNoticeJob = viewModelScope.launch {
            delay(2800L)
            _uiState.update { it.copy(blockedNoticeVisible = false) }
        }
    }
}
