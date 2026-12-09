package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.DreadwaterViewModel
import com.example.model.GameState
import com.example.ui.screens.CaptainGameScreen
import com.example.ui.screens.DiceGameScreen
import com.example.ui.screens.LoadingScreen
import com.example.ui.screens.MainMenuRouter
import com.example.ui.screens.MapScreen
import com.example.ui.screens.OceanWorldCanvas
import com.example.ui.screens.PortScreen
import com.example.ui.screens.ResultScreen
import com.example.ui.screens.SailingHudOverlay
import com.example.ui.theme.DreadwaterTheme

class MainActivity : ComponentActivity() {
    private val viewModel: DreadwaterViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DreadwaterTheme {
                DreadwaterApp(
                    viewModel = viewModel,
                    onUpdateOrientation = { inGame ->
                        requestedOrientation = if (inGame) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DreadwaterApp(
    viewModel: DreadwaterViewModel,
    onUpdateOrientation: (Boolean) -> Unit
) {
    val hud by viewModel.hud.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onAppPause()
                Lifecycle.Event.ON_RESUME -> viewModel.onAppResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(hud.state) {
        onUpdateOrientation(hud.state != GameState.MENU)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Underlying Ocean World Canvas
        OceanWorldCanvas(
            world = viewModel.world,
            sprites = viewModel.sprites,
            hud = hud,
            onMinimapTap = { viewModel.openMap() }
        )

        // State Overlays
        when (hud.state) {
            GameState.MENU -> MainMenuRouter(
                hud = hud,
                sprites = viewModel.sprites,
                onPlay = { viewModel.startGame() },
                onOpenOverlay = { viewModel.openMenuOverlay(it) },
                onToggleSetting = { viewModel.toggleSetting(it) },
                onActivateDev = { viewModel.activateDeveloperMode(it) },
                onResetSave = { viewModel.resetSaveConfirmed() }
            )

            GameState.LOADING -> LoadingScreen(hud = hud)

            GameState.ROAMING, GameState.BATTLE, GameState.SINKING -> SailingHudOverlay(
                hud = hud,
                sprites = viewModel.sprites,
                onTurnLeft = { viewModel.setTurnLeft(it) },
                onTurnRight = { viewModel.setTurnRight(it) },
                onToggleAnchor = { viewModel.toggleAnchor() },
                onFire = { viewModel.fire(it) },
                onUseRepairKit = { viewModel.useRepairKit() },
                onStealCargo = { viewModel.portCtrl.stealMission() },
                onContextAction = { viewModel.triggerContextAction() }
            )

            GameState.MAP -> MapScreen(
                world = viewModel.world,
                hud = hud,
                onResume = { viewModel.closeMap() },
                onMainMenu = { viewModel.goToMainMenuFromMap() },
                onSetDestination = { x, y, lbl -> viewModel.setDestination(x, y, lbl) },
                onClearDestination = { viewModel.clearDestination() }
            )

            GameState.PORT -> PortScreen(
                hud = hud,
                portCtrl = viewModel.portCtrl,
                sprites = viewModel.sprites,
                onExitPort = { viewModel.exitPort() },
                onOpenDice = { viewModel.openDiceGame() },
                onOpenCaptain = { viewModel.openCaptainGame() }
            )

            GameState.DICE -> DiceGameScreen(
                hud = hud,
                tavernCtrl = viewModel.tavernCtrl
            )

            GameState.CAPTAIN -> CaptainGameScreen(
                hud = hud,
                tavernCtrl = viewModel.tavernCtrl
            )

            GameState.RESULT -> {
                val res = hud.battleResult
                if (res != null) {
                    ResultScreen(
                        result = res,
                        sprites = viewModel.sprites,
                        onContinue = { viewModel.continueAfterBattleResult() }
                    )
                }
            }
        }
    }
}
