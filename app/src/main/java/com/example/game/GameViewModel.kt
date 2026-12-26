package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class GameUiState(
    val screenState: ScreenState = ScreenState.MENU,
    val selectedMode: GameMode = GameMode.FREE_ROAM,
    val matchConfig: MatchConfig = MatchConfig(),
    val timeOfDay: TimeOfDay = TimeOfDay.SUNSET,
    val cameraMode: CameraMode = CameraMode.CHASE,
    val steeringStyle: SteeringStyle = SteeringStyle.BUTTONS,
    val soundEnabled: Boolean = true,
    val selectedPaint: PaintColorOption = PLAYER_PAINT_OPTIONS[0],
    val totalCash: Int = 0,
    val bestScoreForMode: Int = 0,
    val hud: HudSnapshot = HudSnapshot()
)

class GameViewModel(application: Application) : AndroidViewModel(application) {
    val prefs = GamePreferences(application)
    val audio = AudioSynth().apply {
        enabled = prefs.soundEnabled
    }

    private val initialPaint = PLAYER_PAINT_OPTIONS.firstOrNull { it.id == prefs.paintId } ?: PLAYER_PAINT_OPTIONS[0]
    private val initialConfig = MatchConfig(
        trafficDensity = prefs.trafficDensity,
        heatStart = prefs.heatStart,
        startingVehicle = prefs.startingVehicle
    )

    val sim = CitySimulation(
        initialPaint = initialPaint,
        initialTime = prefs.timeOfDay,
        initialCamera = prefs.cameraMode,
        onAudio = { event, vol -> audio.play(event, vol) }
    ).apply {
        matchConfig = initialConfig
    }

    private val _uiState = MutableStateFlow(
        GameUiState(
            screenState = ScreenState.MENU,
            selectedMode = GameMode.FREE_ROAM,
            matchConfig = initialConfig,
            timeOfDay = prefs.timeOfDay,
            cameraMode = prefs.cameraMode,
            steeringStyle = prefs.steeringStyle,
            soundEnabled = prefs.soundEnabled,
            selectedPaint = initialPaint,
            totalCash = prefs.totalCash,
            bestScoreForMode = prefs.getBestScore(GameMode.FREE_ROAM)
        )
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    init {
        sim.setRecordCallback { mode, score, raceTime, earnedCash ->
            prefs.totalCash += earnedCash
            var isRecord = false
            when (mode) {
                GameMode.FREE_ROAM -> {
                    if (score > prefs.bestFreeRoamScore) {
                        prefs.bestFreeRoamScore = score
                        isRecord = true
                    }
                }
                GameMode.BLITZ -> {
                    if (score > prefs.bestBlitzScore) {
                        prefs.bestBlitzScore = score
                        isRecord = true
                    }
                }
                GameMode.RACE -> {
                    if (prefs.bestRaceSeconds == 0f || raceTime < prefs.bestRaceSeconds) {
                        prefs.bestRaceSeconds = raceTime
                        isRecord = true
                    }
                }
                GameMode.KINGPIN -> {
                    if (score > prefs.bestKingpinScore) {
                        prefs.bestKingpinScore = score
                        isRecord = true
                    }
                }
                GameMode.SWAG -> {
                    if (sim.swagDelivered > prefs.bestSwagDeliveries) {
                        prefs.bestSwagDeliveries = sim.swagDelivered
                        isRecord = true
                    }
                }
                GameMode.BRAWL -> {
                    if (sim.knockouts > prefs.bestBrawlKos) {
                        prefs.bestBrawlKos = sim.knockouts
                        isRecord = true
                    }
                }
                GameMode.CONQUEST -> {
                    if (score > prefs.bestConquestScore) {
                        prefs.bestConquestScore = score
                        isRecord = true
                    }
                }
            }
            if (sim.busted) {
                prefs.totalCash = (prefs.totalCash - 150).coerceAtLeast(0)
            }
            _uiState.update {
                it.copy(
                    screenState = ScreenState.RESULTS,
                    totalCash = prefs.totalCash,
                    bestScoreForMode = prefs.getBestScore(mode)
                )
            }
            isRecord
        }
    }

    fun onHudSnapshot(snapshot: HudSnapshot) {
        _uiState.update { current ->
            val nextScreen = if (sim.screenState != current.screenState) sim.screenState else current.screenState
            current.copy(
                screenState = nextScreen,
                hud = snapshot
            )
        }
    }

    fun selectMode(mode: GameMode) {
        _uiState.update {
            it.copy(
                selectedMode = mode,
                bestScoreForMode = prefs.getBestScore(mode)
            )
        }
    }

    fun cycleTraffic() {
        val all = TrafficDensity.entries
        val next = all[(all.indexOf(_uiState.value.matchConfig.trafficDensity) + 1) % all.size]
        prefs.trafficDensity = next
        val cfg = _uiState.value.matchConfig.copy(trafficDensity = next)
        sim.matchConfig = cfg
        _uiState.update { it.copy(matchConfig = cfg) }
    }

    fun cycleHeatStart() {
        val all = HeatStartPreset.entries
        val next = all[(all.indexOf(_uiState.value.matchConfig.heatStart) + 1) % all.size]
        prefs.heatStart = next
        val cfg = _uiState.value.matchConfig.copy(heatStart = next)
        sim.matchConfig = cfg
        _uiState.update { it.copy(matchConfig = cfg) }
    }

    fun selectStartingVehicle(kind: VehicleKind) {
        prefs.startingVehicle = kind
        val cfg = _uiState.value.matchConfig.copy(startingVehicle = kind)
        sim.matchConfig = cfg
        sim.resetWorld(_uiState.value.selectedMode, startPlaying = false)
        _uiState.update { it.copy(matchConfig = cfg) }
    }

    fun selectTimeOfDay(tod: TimeOfDay) {
        prefs.timeOfDay = tod
        sim.timeOfDay = tod
        _uiState.update { it.copy(timeOfDay = tod) }
    }

    fun selectPaint(option: PaintColorOption) {
        prefs.paintId = option.id
        sim.setPaint(option)
        _uiState.update { it.copy(selectedPaint = option) }
    }

    fun toggleCamera() {
        val next = if (sim.cameraMode == CameraMode.CHASE) CameraMode.ACTION else CameraMode.CHASE
        prefs.cameraMode = next
        sim.cameraMode = next
        _uiState.update { it.copy(cameraMode = next) }
    }

    fun toggleSteeringStyle() {
        val next = if (_uiState.value.steeringStyle == SteeringStyle.BUTTONS) SteeringStyle.JOYSTICK else SteeringStyle.BUTTONS
        prefs.steeringStyle = next
        _uiState.update { it.copy(steeringStyle = next) }
    }

    fun onAppBackgrounded() {
        audio.mutedByLifecycle = true
        audio.stopAll()
        if (sim.screenState == ScreenState.PLAYING) {
            sim.screenState = ScreenState.PAUSED
            _uiState.update { it.copy(screenState = ScreenState.PAUSED) }
        }
    }

    fun onAppForegrounded() {
        audio.mutedByLifecycle = false
    }

    fun toggleSound() {
        val next = !_uiState.value.soundEnabled
        prefs.soundEnabled = next
        audio.enabled = next
        if (!next) audio.stopAll()
        _uiState.update { it.copy(soundEnabled = next) }
    }

    fun startGame(mode: GameMode = _uiState.value.selectedMode) {
        audio.stopAll()
        audio.mutedByLifecycle = false
        sim.matchConfig = _uiState.value.matchConfig
        sim.resetWorld(mode, startPlaying = true)
        _uiState.update {
            it.copy(
                screenState = ScreenState.PLAYING,
                selectedMode = mode,
                bestScoreForMode = prefs.getBestScore(mode),
                hud = sim.buildHudSnapshot()
            )
        }
    }

    fun pauseGame() {
        audio.stopAll()
        if (sim.screenState == ScreenState.PLAYING) {
            sim.screenState = ScreenState.PAUSED
            _uiState.update { it.copy(screenState = ScreenState.PAUSED) }
        }
    }

    fun resumeGame() {
        if (sim.screenState == ScreenState.PAUSED) {
            audio.mutedByLifecycle = false
            sim.screenState = ScreenState.PLAYING
            _uiState.update { it.copy(screenState = ScreenState.PLAYING) }
        }
    }

    fun returnToMenu() {
        audio.stopAll()
        if (sim.cash > 0 && sim.gameMode == GameMode.FREE_ROAM) {
            prefs.totalCash += sim.cash
            if (sim.score > prefs.bestFreeRoamScore) {
                prefs.bestFreeRoamScore = sim.score
            }
        }
        sim.resetWorld(_uiState.value.selectedMode, startPlaying = false)
        _uiState.update {
            it.copy(
                screenState = ScreenState.MENU,
                totalCash = prefs.totalCash,
                bestScoreForMode = prefs.getBestScore(it.selectedMode),
                hud = sim.buildHudSnapshot()
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        audio.release()
    }
}
