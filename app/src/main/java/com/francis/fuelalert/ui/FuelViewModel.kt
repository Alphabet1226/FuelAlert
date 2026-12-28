package com.francis.fuelalert.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.francis.fuelalert.data.AlertSettings
import com.francis.fuelalert.data.FuelGrade
import com.francis.fuelalert.data.FuelRepository
import com.francis.fuelalert.data.FuelSnapshot
import com.francis.fuelalert.data.ThemeMode
import com.francis.fuelalert.monitor.FuelMonitorWorker
import com.francis.fuelalert.monitor.FuelNotificationManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class FuelUiState(
    val snapshot: FuelSnapshot? = null,
    val selectedProvince: String = "北京",
    val selectedGrade: FuelGrade = FuelGrade.GAS_92,
    val settings: AlertSettings = AlertSettings(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isHistoryLoading: Boolean = false,
    val errorMessage: String? = null,
    val toastMessage: String? = null
)

class FuelViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = FuelRepository(application)

    private val _uiState = MutableStateFlow(
        FuelUiState(
            snapshot = repo.getCachedSnapshot(),
            selectedProvince = repo.getSelectedProvince(),
            selectedGrade = repo.getSelectedGrade(),
            settings = repo.getSettings(),
            isLoading = repo.getCachedSnapshot() == null
        )
    )
    val uiState: StateFlow<FuelUiState> = _uiState.asStateFlow()

    init {
        refresh(userInitiated = false)
    }

    fun refresh(userInitiated: Boolean = true) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRefreshing = userInitiated,
                    isLoading = it.snapshot == null,
                    errorMessage = null
                )
            }
            val result = repo.refreshLive()
            result.onSuccess { live ->
                val settings = _uiState.value.settings
                FuelMonitorWorker.syncSchedule(
                    context = getApplication(),
                    enabled = settings.enabled,
                    nextWindowMillis = live.forecast.nextWindowEpochMillis,
                    leadHoursList = settings.leadHoursList,
                    quietHoursShift = settings.quietHoursShift
                )
                _uiState.update {
                    it.copy(
                        snapshot = live,
                        selectedProvince = live.selectedProvince,
                        selectedGrade = live.selectedGrade,
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = if (it.snapshot == null) {
                            err.message ?: "网络请求失败，请下拉重试"
                        } else {
                            null
                        },
                        toastMessage = if (userInitiated && it.snapshot != null) "暂无法更新，已展示最新缓存" else null
                    )
                }
            }
        }
    }

    fun selectGrade(grade: FuelGrade) {
        if (_uiState.value.selectedGrade == grade) return
        repo.setSelectedGrade(grade)
        _uiState.update { state ->
            val currentPrice = state.snapshot?.currentProvincePrices?.priceOf(grade)
            val suggestedTarget = if (!state.settings.targetPriceEnabled && currentPrice != null) {
                ((currentPrice - 0.30) * 20.0).roundToInt() / 20.0
            } else {
                state.settings.targetPrice
            }
            state.copy(
                selectedGrade = grade,
                snapshot = state.snapshot?.copy(selectedGrade = grade),
                settings = state.settings.copy(targetPrice = suggestedTarget)
            )
        }
    }

    fun selectProvince(province: String) {
        if (_uiState.value.selectedProvince == province) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedProvince = province,
                    snapshot = it.snapshot?.copy(selectedProvince = province),
                    isHistoryLoading = true
                )
            }
            val updated = repo.setSelectedProvince(province, _uiState.value.snapshot)
            _uiState.update {
                it.copy(
                    snapshot = updated ?: it.snapshot,
                    isHistoryLoading = false
                )
            }
        }
    }

    fun updateSettings(transform: (AlertSettings) -> AlertSettings) {
        val next = transform(_uiState.value.settings)
        repo.saveSettings(next)
        FuelMonitorWorker.syncSchedule(
            context = getApplication(),
            enabled = next.enabled,
            nextWindowMillis = _uiState.value.snapshot?.forecast?.nextWindowEpochMillis,
            leadHoursList = next.leadHoursList,
            quietHoursShift = next.quietHoursShift
        )
        _uiState.update { it.copy(settings = next) }
    }

    fun setThemeMode(mode: ThemeMode) {
        updateSettings { it.copy(themeMode = mode) }
    }

    fun sendTestNotification(): Boolean {
        val snap = _uiState.value.snapshot ?: return false
        val sent = FuelNotificationManager.sendWindowAlert(
            context = getApplication(),
            snapshot = snap,
            settings = _uiState.value.settings,
            isTest = true
        )
        _uiState.update {
            it.copy(
                toastMessage = if (sent) "已发送一条实时油价提醒到通知栏" else "请先允许通知权限以接收油价提醒"
            )
        }
        return sent
    }

    fun consumeToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }
}
