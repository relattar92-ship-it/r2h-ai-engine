package com.r2h.twinklevoice

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.r2h.twinklevoice.orchestration.TwinkleOrchestrationViewModel
import com.r2h_twinklevoice.ui.DashboardScreen
import com.r2h_twinklevoice.ui.StudioConfigScreen
import com.r2h_twinklevoice.ui.VideoGenerationScreen
import com.r2h_twinklevoice.ui.VoiceRecordingScreen
import com.r2h_twinklevoice.ui.theme.TwinklePalette
import com.r2h_twinklevoice.ui.theme.TwinkleVoiceTheme

/**
 * Single-Activity host for R2H-TwinkleVoice.
 *
 * One [TwinkleOrchestrationViewModel] is shared across all screens. This is
 * intentional: the AI orchestration state machine is application-scoped, not
 * screen-scoped. When the user navigates from DashboardScreen to VoiceRecording,
 * the ViewModel keeps its state and the new screen reflects it immediately.
 *
 * Navigation graph:
 *   dashboard ──► voice_recording ──► dashboard (on result)
 *   dashboard ──► studio_config   ──► video_generation ──► dashboard (on revealed)
 */
class MainActivity : ComponentActivity() {

    // Scoped to the Activity lifecycle — survives configuration changes
    private val viewModel: TwinkleOrchestrationViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TwinkleVoiceTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color    = TwinklePalette.BgBase,
                ) {
                    TwinkleVoiceNavHost(viewModel)
                }
            }
        }
    }
}

// ── Navigation ────────────────────────────────────────────────────────────────

/** Route constants for compile-time safety. */
private object Routes {
    const val DASHBOARD        = "dashboard"
    const val VOICE_RECORDING  = "voice_recording"
    const val STUDIO_CONFIG    = "studio_config"
    const val VIDEO_GENERATION = "video_generation"
}

/**
 * Navigation host. The same [viewModel] instance is passed to every screen.
 * Navigation actions are lambdas passed down; screens never call NavController
 * directly so they remain testable in isolation.
 */
@Composable
private fun TwinkleVoiceNavHost(
    viewModel: TwinkleOrchestrationViewModel,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController    = navController,
        startDestination = Routes.DASHBOARD,
    ) {
        composable(Routes.DASHBOARD) {
            DashboardScreen(
                viewModel          = viewModel,
                onNavigateToVoice  = { navController.navigate(Routes.VOICE_RECORDING) },
                onNavigateToStudio = { navController.navigate(Routes.STUDIO_CONFIG) },
            )
        }

        composable(Routes.VOICE_RECORDING) {
            VoiceRecordingScreen(
                viewModel             = viewModel,
                onClose               = { navController.popBackStack() },
                onNavigateToDashboard = {
                    navController.navigate(Routes.DASHBOARD) {
                        // Pop the voice screen off the stack — result is on hero card
                        popUpTo(Routes.DASHBOARD) { inclusive = false }
                    }
                },
            )
        }

        composable(Routes.STUDIO_CONFIG) {
            StudioConfigScreen(
                viewModel                  = viewModel,
                onNavigate                 = { route -> navController.navigate(route) },
                onNavigateToVideoGeneration = { navController.navigate(Routes.VIDEO_GENERATION) },
            )
        }

        composable(Routes.VIDEO_GENERATION) {
            VideoGenerationScreen(
                viewModel         = viewModel,
                onBack            = { navController.popBackStack() },
                onProjectRevealed = {
                    navController.navigate(Routes.DASHBOARD) {
                        popUpTo(Routes.DASHBOARD) { inclusive = false }
                    }
                },
            )
        }
    }
}
