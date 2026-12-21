package com.balloon.vault

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.balloon.vault.ui.screens.ChatWorkspaceWithSidebarScreen
import com.balloon.vault.ui.screens.FolderContentsScreen
import com.balloon.vault.ui.screens.FolderDetailScreen
import com.balloon.vault.ui.screens.OnboardingFlowScreen
import com.balloon.vault.ui.screens.SettingsScreen
import com.balloon.vault.ui.theme.BalloonColors
import com.balloon.vault.ui.theme.BalloonTheme
import com.balloon.vault.ui.viewmodel.BalloonViewModelFactory
import com.balloon.vault.ui.viewmodel.ChatViewModel
import com.balloon.vault.ui.viewmodel.OnboardingViewModel
import com.balloon.vault.ui.viewmodel.SettingsViewModel
import com.balloon.vault.ui.viewmodel.VaultViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.BLACK),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.BLACK)
        )
        super.onCreate(savedInstanceState)

        val appContainer = (application as BalloonApplication).container
        val factory = BalloonViewModelFactory(appContainer.repository)

        setContent {
            BalloonTheme {
                BalloonRootApp(
                    appContainer = appContainer,
                    factory = factory
                )
            }
        }
    }
}

@Composable
private fun BalloonRootApp(
    appContainer: AppContainer,
    factory: BalloonViewModelFactory
) {
    var bootReady by remember { mutableStateOf(false) }
    val hasApiKey by appContainer.repository.hasApiKeyFlow.collectAsState()

    LaunchedEffect(Unit) {
        appContainer.repository.initializeVault()
        bootReady = true
    }

    if (!bootReady) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BalloonColors.OledBlack)
        )
        return
    }

    val navController = rememberNavController()
    val startDestination = if (hasApiKey) "workspace" else "onboarding"
    val vaultViewModel: VaultViewModel = viewModel(factory = factory)
    val chatViewModel: ChatViewModel = viewModel(factory = factory)

    // Zero fade/crossfade ("потухание") transitions — crisp horizontal slides only!
    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = {
            slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.Start,
                tween(240, easing = FastOutSlowInEasing)
            )
        },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = {
            slideOutOfContainer(
                AnimatedContentTransitionScope.SlideDirection.End,
                tween(220, easing = FastOutSlowInEasing)
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .background(BalloonColors.OledBlack)
    ) {
        composable("onboarding") {
            val onboardingVm: OnboardingViewModel = viewModel(factory = factory)
            OnboardingFlowScreen(
                viewModel = onboardingVm,
                onOnboardingFinished = {
                    navController.navigate("workspace") {
                        popUpTo("onboarding") { inclusive = true }
                    }
                }
            )
        }

        // Main Screen: Active Chat + Touch-Drag Vault/Categories/Recent-Chats Sidebar
        composable(
            route = "workspace",
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None }
        ) {
            ChatWorkspaceWithSidebarScreen(
                vaultViewModel = vaultViewModel,
                chatViewModel = chatViewModel,
                onOpenFolder = { folderId ->
                    navController.navigate("folder/$folderId")
                },
                onOpenSettings = {
                    navController.navigate("settings")
                }
            )
        }

        composable(
            route = "folder/{folderId}",
            arguments = listOf(
                navArgument("folderId") { type = NavType.LongType }
            )
        ) { backStackEntry ->
            val folderId = backStackEntry.arguments?.getLong("folderId") ?: 1L
            FolderContentsScreen(
                folderId = folderId,
                viewModel = vaultViewModel,
                onBack = { navController.popBackStack() },
                onOpenFolderDetails = {
                    navController.navigate("folder/$folderId/details")
                },
                onOpenSourceChat = { sourceChatId, sourceMessageId, highlightSnippet ->
                    vaultViewModel.setSidebarOpen(false)
                    chatViewModel.openExistingChat(sourceChatId, sourceMessageId, highlightSnippet)
                    navController.popBackStack("workspace", inclusive = false)
                }
            )
        }

        composable(
            route = "folder/{folderId}/details",
            arguments = listOf(
                navArgument("folderId") { type = NavType.LongType }
            )
        ) { backStackEntry ->
            val folderId = backStackEntry.arguments?.getLong("folderId") ?: 1L
            FolderDetailScreen(
                folderId = folderId,
                viewModel = vaultViewModel,
                onBack = { navController.popBackStack() },
                onFolderDeleted = {
                    navController.popBackStack("workspace", inclusive = false)
                },
                onSearchInFolder = {
                    vaultViewModel.requestFocusFolderSearch()
                    navController.popBackStack()
                },
                onOpenSourceChat = { sourceChatId, sourceMessageId, highlightSnippet ->
                    vaultViewModel.setSidebarOpen(false)
                    chatViewModel.openExistingChat(sourceChatId, sourceMessageId, highlightSnippet)
                    navController.popBackStack("workspace", inclusive = false)
                }
            )
        }

        composable("settings") {
            val settingsVm: SettingsViewModel = viewModel(factory = factory)
            SettingsScreen(
                viewModel = settingsVm,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
