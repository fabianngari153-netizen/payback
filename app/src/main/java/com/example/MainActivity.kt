package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.GameViewModel
import com.example.game.ScreenState
import com.example.game.gl.CityGLRenderer
import com.example.ui.components.GameHud
import com.example.ui.components.MainMenuOverlay
import com.example.ui.components.PauseOverlay
import com.example.ui.components.ResultsOverlay
import com.example.ui.theme.MetroChaosTheme

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Immersive sleek full-screen game presentation while keeping safeDrawing insets respected
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController.hide(WindowInsetsCompat.Type.statusBars())

        setContent {
            MetroChaosTheme {
                MetroChaosApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun MetroChaosApp(viewModel: GameViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val glView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setEGLConfigChooser(8, 8, 8, 0, 16, 0)
            preserveEGLContextOnPause = true
            setRenderer(
                CityGLRenderer(
                    sim = viewModel.sim,
                    onHudUpdate = { snapshot ->
                        post { viewModel.onHudSnapshot(snapshot) }
                    }
                )
            )
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.onAppForegrounded()
                    glView.onResume()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.onAppBackgrounded()
                    glView.onPause()
                }
                Lifecycle.Event.ON_STOP -> {
                    viewModel.onAppBackgrounded()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            viewModel.onAppBackgrounded()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Smooth hardware Back button support
    BackHandler(enabled = state.screenState != ScreenState.MENU) {
        when (state.screenState) {
            ScreenState.PLAYING -> viewModel.pauseGame()
            ScreenState.PAUSED -> viewModel.resumeGame()
            ScreenState.RESULTS -> viewModel.returnToMenu()
            ScreenState.MENU -> Unit
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Real-time 3D OpenGL ES Open-World City always rendering underneath!
        AndroidView(
            factory = { glView },
            modifier = Modifier.fillMaxSize()
        )

        when (state.screenState) {
            ScreenState.MENU -> MainMenuOverlay(
                selectedMode = state.selectedMode,
                matchConfig = state.matchConfig,
                timeOfDay = state.timeOfDay,
                selectedPaint = state.selectedPaint,
                cameraMode = state.cameraMode,
                soundEnabled = state.soundEnabled,
                totalCash = state.totalCash,
                bestScore = state.bestScoreForMode,
                onSelectMode = viewModel::selectMode,
                onCycleTraffic = viewModel::cycleTraffic,
                onCycleHeatStart = viewModel::cycleHeatStart,
                onSelectStartingVehicle = viewModel::selectStartingVehicle,
                onSelectTime = viewModel::selectTimeOfDay,
                onSelectPaint = viewModel::selectPaint,
                onToggleCamera = viewModel::toggleCamera,
                onToggleSound = viewModel::toggleSound,
                onPlay = { viewModel.startGame(state.selectedMode) }
            )

            ScreenState.PLAYING -> GameHud(
                hud = state.hud,
                steeringStyle = state.steeringStyle,
                input = viewModel.sim.input,
                onToggleCamera = viewModel::toggleCamera,
                onPause = viewModel::pauseGame
            )

            ScreenState.PAUSED -> PauseOverlay(
                cameraMode = state.cameraMode,
                timeOfDay = state.timeOfDay,
                steeringStyle = state.steeringStyle,
                soundEnabled = state.soundEnabled,
                onResume = viewModel::resumeGame,
                onRestart = { viewModel.startGame(state.selectedMode) },
                onToggleCamera = viewModel::toggleCamera,
                onSelectTime = viewModel::selectTimeOfDay,
                onToggleSteering = viewModel::toggleSteeringStyle,
                onToggleSound = viewModel::toggleSound,
                onMainMenu = viewModel::returnToMenu
            )

            ScreenState.RESULTS -> ResultsOverlay(
                hud = state.hud,
                onPlayAgain = { viewModel.startGame(state.selectedMode) },
                onMainMenu = viewModel::returnToMenu
            )
        }
    }
}
