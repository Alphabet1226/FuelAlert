package com.francis.fuelalert.data

import android.content.Context
import com.francis.fuelalert.widget.FuelWidgetProvider

class FuelRepository(
    private val context: Context,
    private val api: FuelApiClient = FuelApiClient(),
    private val storage: FuelStorage = FuelStorage(context)
) {
    fun getCachedSnapshot(): FuelSnapshot? = storage.loadSnapshot()

    fun getSettings(): AlertSettings = storage.loadSettings()

    fun saveSettings(settings: AlertSettings) {
        storage.saveSettings(settings)
    }

    fun getSelectedProvince(): String = storage.loadProvince()

    fun getSelectedGrade(): FuelGrade = storage.loadGrade()

    fun setSelectedGrade(grade: FuelGrade) {
        storage.saveGrade(grade)
        val cached = storage.loadSnapshot()
        if (cached != null) {
            storage.saveSnapshot(cached.copy(selectedGrade = grade))
            FuelWidgetProvider.updateAllWidgets(context)
        }
    }

    suspend fun setSelectedProvince(province: String, currentSnapshot: FuelSnapshot?): FuelSnapshot? {
        storage.saveProvince(province)
        if (currentSnapshot != null) {
            val updatedBase = currentSnapshot.copy(selectedProvince = province)
            storage.saveSnapshot(updatedBase)
            FuelWidgetProvider.updateAllWidgets(context)
            val historyRes = api.fetchProvinceHistory(province)
            val withHistory = historyRes.getOrNull()?.let { hist ->
                updatedBase.copy(history = hist)
            } ?: updatedBase
            storage.saveSnapshot(withHistory)
            return withHistory
        }
        return null
    }

    suspend fun refreshLive(): Result<FuelSnapshot> {
        val province = storage.loadProvince()
        val grade = storage.loadGrade()
        val result = api.fetchLiveFuelData(province, grade)
        result.onSuccess { snap ->
            storage.saveSnapshot(snap)
            FuelWidgetProvider.updateAllWidgets(context)
        }
        return result
    }

    fun getStorage(): FuelStorage = storage
}
