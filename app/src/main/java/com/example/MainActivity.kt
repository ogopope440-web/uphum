package com.example

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.core.configureAppCheck
import com.example.ui.HumuViewModel
import com.example.ui.components.DockTab
import com.example.ui.components.HumuBottomDock
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ForgeScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ListeningScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TranslatorScreen
import com.example.ui.theme.HumuTheme
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data class ChatRoute(val openHistory: Boolean = false)
@Serializable data object HistoryRoute
@Serializable data object SettingsRoute
@Serializable data object ListeningRoute
@Serializable data object ForgeRoute
@Serializable data object TranslatorRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent BEFORE setContent, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            HumuTheme {
                HumuAppRoot()
            }
        }
    }
}

@Composable
private fun HumuAppRoot(viewModel: HumuViewModel = viewModel()) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val selectedDockTab: DockTab? = when {
        currentDestination?.hasRoute<HomeRoute>() == true -> DockTab.HOME
        currentDestination?.hasRoute<HistoryRoute>() == true -> DockTab.HISTORY
        currentDestination?.hasRoute<SettingsRoute>() == true -> DockTab.SETTINGS
        else -> null
    }

    LaunchedEffect(uiState.navigateEvent) {
        when (uiState.navigateEvent) {
            "translator" -> {
                navController.navigate(TranslatorRoute)
                viewModel.consumeNavigateEvent()
            }
            "forge" -> {
                navController.navigate(ForgeRoute)
                viewModel.consumeNavigateEvent()
            }
        }
    }

    fun navigateDock(tab: DockTab) {
        when (tab) {
            DockTab.HOME -> navController.navigate(HomeRoute) {
                popUpTo(HomeRoute) { inclusive = false }
                launchSingleTop = true
            }
            DockTab.CHAT -> navController.navigate(ChatRoute(openHistory = false)) {
                launchSingleTop = true
            }
            DockTab.HISTORY -> navController.navigate(HistoryRoute) {
                popUpTo(HomeRoute) { inclusive = false }
                launchSingleTop = true
            }
            DockTab.SETTINGS -> navController.navigate(SettingsRoute) {
                popUpTo(HomeRoute) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = HomeRoute
        ) {
            composable<HomeRoute> {
                HomeScreen(
                    uiState = uiState,
                    onOpenChat = { navigateDock(DockTab.CHAT) },
                    onOpenForge = { navController.navigate(ForgeRoute) },
                    onOpenTranslator = { navController.navigate(TranslatorRoute) },
                    onOpenControl = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    onOpenTalk = { navController.navigate(ListeningRoute) },
                    onOpenHistory = { navigateDock(DockTab.HISTORY) },
                    onOpenSettings = { navigateDock(DockTab.SETTINGS) },
                    onQuickSend = { text ->
                        viewModel.sendChatMessage(text)
                        navController.navigate(ChatRoute(openHistory = false))
                    },
                    onPhotoSelected = { uri -> viewModel.attachPhoto(uri) },
                    onReturnFromAway = {
                        val summary = viewModel.returnFromAwayMode()
                        viewModel.sendChatMessage("আমি চলে এসেছি। সারাংশ দেখাও: $summary")
                        navController.navigate(ChatRoute(openHistory = false))
                    }
                )
            }

            composable<HistoryRoute> {
                HistoryScreen(
                    uiState = uiState,
                    onOpenSession = { session ->
                        viewModel.openHistorySession(session)
                        navController.navigate(ChatRoute(openHistory = false))
                    },
                    onDeleteSession = { viewModel.deleteHistorySession(it) }
                )
            }

            composable<ListeningRoute> {
                androidx.compose.runtime.DisposableEffect(Unit) {
                    onDispose { viewModel.onLiveScreenClosed() }
                }
                ListeningScreen(
                    uiState = uiState,
                    onStartListening = { viewModel.startVoiceListening(forLiveScreen = true) },
                    onStopListening = { viewModel.stopVoiceListening() },
                    onToggleMute = { viewModel.toggleVoiceMute() },
                    onMinimize = { navController.popBackStack() },
                    onEnd = {
                        viewModel.stopVoiceListening()
                        navController.popBackStack()
                    }
                )
            }

            composable<ChatRoute> { backStackEntry ->
                val openHistory = backStackEntry.toRoute<ChatRoute>().openHistory
                ChatScreen(
                    uiState = uiState,
                    showHistoryInitially = openHistory,
                    onBack = { navController.popBackStack() },
                    onSend = { text -> viewModel.sendChatMessage(text) },
                    onNewChat = { viewModel.startNewChat() },
                    onAttachPhoto = { uri -> viewModel.attachPhoto(uri) },
                    onToggleVoiceReplies = { viewModel.updateVoiceReplies(it) },
                    onStartVoiceInput = { viewModel.startVoiceListening(forLiveScreen = false) },
                    onSpeak = { viewModel.speakText(it) },
                    onOpenSession = { viewModel.openHistorySession(it) },
                    onDeleteSession = { viewModel.deleteHistorySession(it) },
                    onReturnFromAway = {
                        val summary = viewModel.returnFromAwayMode()
                        viewModel.sendChatMessage("আমি চলে এসেছি। সারাংশ দেখাও: $summary")
                    },
                    onDismissError = { viewModel.clearChatError() }
                )
            }

            composable<ForgeRoute> {
                ForgeScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onSelectProject = { viewModel.selectForgeProject(it) },
                    onNewProject = { viewModel.startNewForgeProject() },
                    onBuild = { prompt -> viewModel.buildForgeProject(prompt) }
                )
            }

            composable<TranslatorRoute> {
                TranslatorScreen(
                    uiState = uiState,
                    onBack = { navController.popBackStack() },
                    onSetMyLang = { viewModel.setMyLang(it) },
                    onSetPartnerLang = { viewModel.setPartnerLang(it) },
                    onSwapLangs = { viewModel.swapTranslatorLanguages() },
                    onSpeakMe = { viewModel.startTranslatorVoice(fromMe = true) },
                    onSpeakPartner = { viewModel.startTranslatorVoice(fromMe = false) },
                    onTranslateText = { viewModel.translateAndSpeak(it, fromMe = true) },
                    onReplay = { text, locale -> viewModel.speakText(text, localeTag = locale) },
                    onClear = { viewModel.clearTranslatorTurns() }
                )
            }

            composable<SettingsRoute> {
                SettingsScreen(
                    uiState = uiState,
                    onUpdateUserName = { viewModel.updateUserName(it) },
                    onUpdatePersona = { viewModel.updatePersona(it) },
                    onUpdateLanguage = { viewModel.updateLanguageMode(it) },
                    onUpdateResponseStyle = { viewModel.updateResponseStyle(it) },
                    onUpdatePreferredVoice = { viewModel.updatePreferredVoice(it) },
                    onUpdateLiveVoiceModel = { viewModel.updateLiveVoiceModel(it) },
                    onUpdateSpeechSpeed = { viewModel.updateSpeechSpeed(it) },
                    onUpdateVoiceReplies = { viewModel.updateVoiceReplies(it) },
                    onUpdateVoiceVolume = { viewModel.updateVoiceVolume(it) },
                    onUpdateListenOnOpen = { viewModel.updateListenOnOpen(it) },
                    onUpdateHeyHumu = { viewModel.updateHeyHumu(it) },
                    onUpdateBrainModel = { viewModel.updateBrainModel(it) },
                    onSaveBrainKeys = { viewModel.saveBrainKeys(it) },
                    onSaveAndTestBrainKeys = { viewModel.saveAndTestBrainKeys(it) },
                    onSaveVoiceKeys = { viewModel.saveVoiceKeys(it) },
                    onSaveAndTestVoiceKeys = { viewModel.saveAndTestVoiceKeys(it) },
                    onCheckConnection = { viewModel.checkAiConnection() },
                    onTestVoice = { viewModel.testVoiceOutput() },
                    onPreviewVoice = { viewModel.previewVoice(it) },
                    onClearConnectionMessage = { viewModel.clearConnectionMessage() }
                )
            }
        }

        if (selectedDockTab != null) {
            HumuBottomDock(
                selectedTab = selectedDockTab,
                onSelectTab = { navigateDock(it) },
                onOrbClick = { navController.navigate(ListeningRoute) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
