package com.craxiom.networksurvey.ui.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import top.yukonga.miuix.kmp.basic.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidViewBinding
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.craxiom.messaging.BluetoothRecordData
import com.craxiom.networksurvey.databinding.ContainerBluetoothDetailsFragmentBinding
import com.craxiom.networksurvey.databinding.ContainerWifiDetailsFragmentBinding
import com.craxiom.networksurvey.fragments.BLUETOOTH_DATA_KEY
import com.craxiom.networksurvey.fragments.BluetoothDetailsFragment
import com.craxiom.networksurvey.fragments.WifiDetailsFragment
import com.craxiom.networksurvey.model.WifiNetwork
import com.craxiom.networksurvey.ui.acknowledgments.AcknowledgmentsScreen
import com.craxiom.networksurvey.ui.cellular.baidumap.BaiduTowerMapScreen
import com.craxiom.networksurvey.ui.cellular.baidumap.RoadCoverageScreen
import com.craxiom.networksurvey.ui.bandlock.BandLockScreen
import com.craxiom.networksurvey.ui.bandlock.BandLockViewModel
import com.craxiom.networksurvey.ui.cellular.model.ServingCellInfo
import com.craxiom.networksurvey.ui.engparam.EngineeringParamsScreen
import com.craxiom.networksurvey.ui.speedtest.SpeedTestScreen
import com.craxiom.networksurvey.ui.main.appbar.TitleBar
import com.craxiom.networksurvey.ui.watchlist.WATCHLIST_ENTRY_ID_KEY
import com.craxiom.networksurvey.ui.watchlist.WatchlistHistoryDetailScreen
import com.craxiom.networksurvey.ui.watchlist.WatchlistHistoryDetailViewModel
import com.craxiom.networksurvey.ui.watchlist.WatchlistHistoryScreen
import com.craxiom.networksurvey.ui.watchlist.WatchlistHistoryViewModel
import com.craxiom.networksurvey.ui.watchlist.WatchlistScreen
import com.craxiom.networksurvey.ui.watchlist.WatchlistViewModel
import com.craxiom.networksurvey.ui.settings.ColorPaletteScreen
import com.craxiom.networksurvey.ui.settings.SettingsScreen
import com.craxiom.networksurvey.ui.rootdiag.RootDiagViewModel
import com.craxiom.networksurvey.ui.rootdiag.SignalingScreen
import com.craxiom.networksurvey.ui.wifi.SsidExclusionListViewModel

fun NavGraphBuilder.mainGraph(
    paddingValues: PaddingValues,
    mainNavController: NavHostController,
    sharedViewModel: SharedViewModel,
    rootDiag: RootDiagViewModel,
) {
    navigation(startDestination = NavDrawerOption.None.name, route = NavRoutes.MainRoute.name) {
        composable(NavDrawerOption.None.name) {
            HomeScreen(
                mainNavController = mainNavController,
                sharedViewModel = sharedViewModel,
                rootDiag = rootDiag,
            )
        }

        composable(NavDrawerOption.Settings.name) {
            SettingsFragmentInCompose(mainNavController, rootDiag)
        }

        // --------- 主题设置（KernelSU ColorPalette 风格独立页） --------- //
        composable(NavOption.ColorPalette.name) {
            ColorPaletteInCompose(mainNavController)
        }

        // --------- Deeper navigation (beyond the nav drawer) --------- //

        composable(NavOption.SsidExclusionList.name) {
            val viewModel =
                viewModel<SsidExclusionListViewModel>()
            com.craxiom.networksurvey.ui.wifi.SsidExclusionListScreen(
                viewModel = viewModel,
                onNavigateUp = { mainNavController.navigateUp() }
            )
        }

        composable(NavDrawerOption.Watchlist.name) {
            val watchlistViewModel = viewModel<WatchlistViewModel>()
            WatchlistScreen(
                viewModel = watchlistViewModel,
                onNavigateUp = { mainNavController.navigateUp() },
                onNavigateToHistory = { mainNavController.navigate(NavOption.WatchlistHistory.name) }
            )
        }

        composable(NavDrawerOption.EngineeringParams.name) {
            EngineeringParamsInCompose(mainNavController)
        }

        composable(NavDrawerOption.SpeedTest.name) {
            SpeedTestInCompose(mainNavController)
        }

        composable(NavOption.WatchlistHistory.name) {
            val watchlistHistoryViewModel = viewModel<WatchlistHistoryViewModel>()
            WatchlistHistoryScreen(
                viewModel = watchlistHistoryViewModel,
                onNavigateUp = { mainNavController.navigateUp() },
                onOpenDetail = { entryId ->
                    mainNavController.currentBackStackEntry?.savedStateHandle?.set(
                        WATCHLIST_ENTRY_ID_KEY,
                        entryId
                    )
                    mainNavController.navigate(NavOption.WatchlistHistoryDetail.name)
                }
            )
        }

        composable(NavOption.WatchlistHistoryDetail.name) {
            val entryId = mainNavController.previousBackStackEntry?.savedStateHandle
                ?.get<Long>(WATCHLIST_ENTRY_ID_KEY) ?: -1L
            val detailViewModel = viewModel<WatchlistHistoryDetailViewModel>()
            WatchlistHistoryDetailScreen(
                viewModel = detailViewModel,
                entryId = entryId,
                onNavigateUp = { mainNavController.navigateUp() }
            )
        }

        composable(NavOption.Acknowledgments.name) {
            AcknowledgmentsScreen(
                onNavigateUp = { mainNavController.navigateUp() }
            )
        }

        composable(NavOption.TowerMap.name) {
            val subscriptionId = mainNavController.previousBackStackEntry?.savedStateHandle
                ?.get<Int>(ServingCellInfo.SUBSCRIPTION_KEY)
            val initial = sharedViewModel.latestServingCellInfo
            BaiduTowerMapScreen(
                onBackButtonPressed = { mainNavController.navigateUp() },
                servingCellInfo = initial,
                subscriptionId = subscriptionId,
                rootDiag = rootDiag,
            )
        }

        composable(NavOption.RoadCoverage.name) {
            RoadCoverageScreen(rootDiag = rootDiag, onBack = { mainNavController.navigateUp() })
        }

        composable(NavOption.BandLock.name) { entry ->
            val mainEntry = remember(entry) { mainNavController.getBackStackEntry(NavRoutes.MainRoute.name) }
            val bandLock = viewModel<BandLockViewModel>(viewModelStoreOwner = mainEntry)
            BandLockScreen(rootDiag = rootDiag, onBack = { mainNavController.navigateUp() }, model = bandLock)
        }

        composable(NavOption.Signaling.name) {
            SignalingScreen(rootDiag, onBack = { mainNavController.navigateUp() })
        }

        composable(NavOption.WifiDetails.name) {
            val wifiNetwork =
                mainNavController.previousBackStackEntry?.savedStateHandle?.get<WifiNetwork>(
                    WifiNetwork.KEY
                )

            WifiDetailsInCompose(paddingValues, wifiNetwork)
        }

        composable(NavOption.BluetoothDetails.name) {
            val bluetoothRecordData =
                mainNavController.previousBackStackEntry?.savedStateHandle?.get<BluetoothRecordData>(
                    BLUETOOTH_DATA_KEY
                )

            BluetoothDetailsInCompose(paddingValues, bluetoothRecordData)
        }
    }
}

enum class NavDrawerOption {
    None,
    Watchlist,
    EngineeringParams,
    SpeedTest,
    Settings,
}

enum class NavOption {
    TowerMap,
    RoadCoverage,
    BandLock,
    Signaling,
    WifiDetails,
    BluetoothDetails,
    SsidExclusionList,
    Acknowledgments,
    WatchlistHistory,
    WatchlistHistoryDetail,
    ColorPalette
}

@Composable
fun EngineeringParamsInCompose(mainNavController: NavHostController) {
    EngineeringParamsScreen(onNavigateUp = { mainNavController.navigateUp() })
}

@Composable
fun SpeedTestInCompose(mainNavController: NavHostController) {
    SpeedTestScreen(onBack = { mainNavController.navigateUp() })
}

@Composable
fun SettingsFragmentInCompose(mainNavController: NavHostController, rootDiag: RootDiagViewModel) {
    Scaffold(
        topBar = { TitleBar("设置") { mainNavController.navigateUp() } },
        popupHost = { },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(paddingValues = innerPadding)) {
            com.craxiom.networksurvey.ui.settings.SettingsScreen(
                rootDiag = rootDiag,
                onNavigateToAcknowledgments = {
                    mainNavController.navigate(NavOption.Acknowledgments.name)
                },
                onNavigateToEngParams = {
                    mainNavController.navigate(NavDrawerOption.EngineeringParams.name)
                },
                onNavigateToTheme = {
                    mainNavController.navigate(NavOption.ColorPalette.name)
                }
            )
        }
    }
}

/**
 * 主题设置页（KernelSU ColorPalette 风格）。
 */
@Composable
fun ColorPaletteInCompose(mainNavController: NavHostController) {
    ColorPaletteScreen(onBack = { mainNavController.navigateUp() })
}

@Composable
fun WifiDetailsInCompose(paddingValues: PaddingValues, wifiNetwork: WifiNetwork?) {
    if (wifiNetwork != null) {
        AndroidViewBinding(
            ContainerWifiDetailsFragmentBinding::inflate,
            modifier = Modifier.padding(paddingValues = paddingValues)
        ) {
            val fragment: WifiDetailsFragment? = wifiDetailsFragmentContainerView.getFragment()
            fragment?.setWifiNetwork(wifiNetwork)
        }
    }
}

@Composable
fun BluetoothDetailsInCompose(
    paddingValues: PaddingValues,
    bluetoothRecordData: BluetoothRecordData?
) {
    if (bluetoothRecordData != null) {
        AndroidViewBinding(
            ContainerBluetoothDetailsFragmentBinding::inflate,
            modifier = Modifier.padding(paddingValues = paddingValues)
        ) {
            val fragment: BluetoothDetailsFragment? =
                bluetoothDetailsFragmentContainerView.getFragment()
            fragment?.setBluetoothData(bluetoothRecordData)
        }
    }
}
