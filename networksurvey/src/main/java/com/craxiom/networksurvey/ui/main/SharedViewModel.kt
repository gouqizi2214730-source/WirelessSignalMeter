package com.craxiom.networksurvey.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.craxiom.messaging.BluetoothRecordData
import com.craxiom.networksurvey.model.WifiNetwork
import com.craxiom.networksurvey.ui.cellular.model.ServingCellInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * Sealed class representing all possible navigation events in the app.
 * Some events carry data needed for the destination screen.
 */
sealed class NavigationEvent {
    data class WifiDetails(val wifiNetwork: WifiNetwork) : NavigationEvent()
    data class BluetoothDetails(val bluetoothData: BluetoothRecordData) : NavigationEvent()
    data object SsidExclusionList : NavigationEvent()
    data object Watchlist : NavigationEvent()
    data object Settings : NavigationEvent()
}

/**
 * Sealed class representing dialog events.
 */
sealed class DialogEvent {
    data object BatteryOptimization : DialogEvent()
}

/**
 * The startup permission/location dialogs that the [NetworkSurveyActivity][com.craxiom.networksurvey.NetworkSurveyActivity]
 * drives. Only one is shown at a time; the activity owns the permission decision logic and sets the
 * current dialog here so it can be rendered by the shared Compose dialog components.
 */
sealed class StartupDialog {
    data object PermissionRationale : StartupDialog()
    data object BackgroundLocationRationale : StartupDialog()
    data object EnableGps : StartupDialog()
}

@HiltViewModel
class SharedViewModel @Inject constructor(application: Application) :
    AndroidViewModel(application) {

    // Navigation events using StateFlow
    private val _navigationEvent = MutableStateFlow<NavigationEvent?>(null)
    val navigationEvent: StateFlow<NavigationEvent?> = _navigationEvent.asStateFlow()

    // Dialog events using StateFlow
    private val _dialogEvent = MutableStateFlow<DialogEvent?>(null)
    val dialogEvent: StateFlow<DialogEvent?> = _dialogEvent.asStateFlow()

    // The currently visible startup permission/location dialog (driven by the activity)
    private val _startupDialog = MutableStateFlow<StartupDialog?>(null)
    val startupDialog: StateFlow<StartupDialog?> = _startupDialog.asStateFlow()

    // Whether the GNSS raw-measurement failure dialog is visible
    private val _gnssFailureDialogVisible = MutableStateFlow(false)
    val gnssFailureDialogVisible: StateFlow<Boolean> = _gnssFailureDialogVisible.asStateFlow()

    // Shared data that persists across screens
    // Note: @Volatile ensures thread-safe reads, though these should primarily be accessed from the main thread
    @Volatile
    private var _latestServingCellInfo: ServingCellInfo? = null
    val latestServingCellInfo: ServingCellInfo?
        get() = _latestServingCellInfo

    // Navigation trigger functions
    fun triggerNavigationToSsidExclusionList() {
        _navigationEvent.value = NavigationEvent.SsidExclusionList
    }

    fun triggerNavigationToWatchlist() {
        _navigationEvent.value = NavigationEvent.Watchlist
    }

    fun updateLatestServingCellInfo(servingCellInfo: ServingCellInfo) {
        _latestServingCellInfo = servingCellInfo
    }

    fun triggerNavigationToWifiDetails(wifiNetwork: WifiNetwork) {
        _navigationEvent.value = NavigationEvent.WifiDetails(wifiNetwork)
    }

    fun triggerNavigationToBluetooth(bluetoothRecordData: BluetoothRecordData) {
        _navigationEvent.value = NavigationEvent.BluetoothDetails(bluetoothRecordData)
    }

    fun triggerNavigationToSettings() {
        _navigationEvent.value = NavigationEvent.Settings
    }

    fun triggerBatteryOptimizationDialog() {
        _dialogEvent.value = DialogEvent.BatteryOptimization
    }

    /**
     * Clear the current navigation event after it has been handled.
     * This prevents the same event from being processed multiple times.
     */
    fun clearNavigationEvent() {
        _navigationEvent.value = null
    }

    /**
     * Clear the current dialog event after it has been handled.
     */
    fun clearDialogEvent() {
        _dialogEvent.value = null
    }

    /**
     * Show the given startup permission/location dialog. Setting a new value replaces any currently
     * shown startup dialog; in practice the activity only requests one at a time.
     */
    fun showStartupDialog(dialog: StartupDialog) {
        _startupDialog.value = dialog
    }

    /**
     * Clear the current startup dialog after it has been handled.
     */
    fun clearStartupDialog() {
        _startupDialog.value = null
    }

    /**
     * Show the GNSS raw-measurement failure dialog.
     */
    fun showGnssFailureDialog() {
        _gnssFailureDialogVisible.value = true
    }

    /**
     * Clear the GNSS raw-measurement failure dialog after it has been handled.
     */
    fun clearGnssFailureDialog() {
        _gnssFailureDialogVisible.value = false
    }
}