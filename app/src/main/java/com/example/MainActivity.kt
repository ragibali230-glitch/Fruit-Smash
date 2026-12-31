package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.game.AppDestination
import com.example.game.GameId
import com.example.game.GamePreferences
import com.example.game.HapticManager
import com.example.game.PlayMode
import com.example.game.SoundManager
import com.example.game.bottlesmash.BottleSmashScreen
import com.example.game.fruitrush.FruitRushScreen
import com.example.ui.components.AdBannerStrip
import com.example.ui.components.InterstitialAdModal
import com.example.ui.components.RewardedAdModal
import com.example.ui.components.SettingsDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ModeSelectScreen
import com.example.ui.theme.FruitSmashTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = GamePreferences(applicationContext)
        val soundManager = SoundManager()
        val hapticManager = HapticManager(applicationContext)

        setContent {
            FruitSmashTheme {
                FruitAndSmashApp(
                    prefs = prefs,
                    soundManager = soundManager,
                    hapticManager = hapticManager,
                )
            }
        }
    }
}

@Composable
private fun FruitAndSmashApp(
    prefs: GamePreferences,
    soundManager: SoundManager,
    hapticManager: HapticManager,
) {
    var appState by remember {
        val loaded = prefs.loadState()
        soundManager.enabled = loaded.settings.soundEnabled
        hapticManager.enabled = loaded.settings.vibrationEnabled
        mutableStateOf(loaded)
    }
    var destination by remember { mutableStateOf<AppDestination>(AppDestination.Home) }
    var showSettings by remember { mutableStateOf(false) }

    // Balanced AdManager hooks
    var showInterstitial by remember { mutableStateOf(false) }
    var pendingRewardCallback by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    fun onMatchFinished(game: GameId, mode: PlayMode, level: Int, won: Boolean, score: Int, stars: Int) {
        val matches = prefs.incrementMatchesCompleted()
        val updatedProgress = if (mode == PlayMode.SOLO_LEVELS && won) {
            prefs.recordSoloWin(game, level, score, stars)
        } else {
            prefs.recordHighScore(game, score)
        }
        appState = appState.copy(
            fruitRush = if (game == GameId.FRUIT_RUSH) updatedProgress else appState.fruitRush,
            bottleSmash = if (game == GameId.BOTTLE_SMASH) updatedProgress else appState.bottleSmash,
            matchesCompleted = matches,
        )
        // Show interstitial test preview strictly once every 5 completed matches/levels
        if (matches > 0 && matches % 5 == 0) {
            showInterstitial = true
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Crossfade(
            targetState = destination,
            modifier = Modifier.weight(1f),
            label = "app_screen_transition",
        ) { screen ->
            when (screen) {
                AppDestination.Home -> {
                    HomeScreen(
                        appState = appState,
                        onSelectGame = { game ->
                            soundManager.playTap()
                            hapticManager.tap()
                            destination = AppDestination.ModeSelect(game)
                        },
                        onOpenSettings = {
                            soundManager.playTap()
                            hapticManager.tap()
                            showSettings = true
                        },
                    )
                }

                is AppDestination.ModeSelect -> {
                    val progress = if (screen.game == GameId.FRUIT_RUSH) {
                        appState.fruitRush
                    } else {
                        appState.bottleSmash
                    }
                    ModeSelectScreen(
                        game = screen.game,
                        progress = progress,
                        onBack = {
                            soundManager.playTap()
                            destination = AppDestination.Home
                        },
                        onStartMode = { mode, diff, level ->
                            soundManager.playTap()
                            hapticManager.tap()
                            destination = if (screen.game == GameId.FRUIT_RUSH) {
                                AppDestination.FruitRush(mode = mode, difficulty = diff, level = level)
                            } else {
                                AppDestination.BottleSmash(mode = mode, difficulty = diff, level = level)
                            }
                        },
                    )
                }

                is AppDestination.FruitRush -> {
                    FruitRushScreen(
                        mode = screen.mode,
                        difficulty = screen.difficulty,
                        level = screen.level,
                        maxLevels = GameId.FRUIT_RUSH.maxLevels,
                        soundManager = soundManager,
                        hapticManager = hapticManager,
                        onMatchFinished = { won, score, stars ->
                            onMatchFinished(GameId.FRUIT_RUSH, screen.mode, screen.level, won, score, stars)
                        },
                        onNextLevel = { nextLvl ->
                            soundManager.playTap()
                            destination = screen.copy(level = nextLvl)
                        },
                        onRequestRewardedTime = { onReward ->
                            pendingRewardCallback = "+8s Time" to onReward
                        },
                        onExit = {
                            soundManager.playTap()
                            destination = AppDestination.ModeSelect(GameId.FRUIT_RUSH)
                        },
                    )
                }

                is AppDestination.BottleSmash -> {
                    BottleSmashScreen(
                        mode = screen.mode,
                        difficulty = screen.difficulty,
                        level = screen.level,
                        maxLevels = GameId.BOTTLE_SMASH.maxLevels,
                        soundManager = soundManager,
                        hapticManager = hapticManager,
                        onMatchFinished = { won, score, stars ->
                            onMatchFinished(GameId.BOTTLE_SMASH, screen.mode, screen.level, won, score, stars)
                        },
                        onNextLevel = { nextLvl ->
                            soundManager.playTap()
                            destination = screen.copy(level = nextLvl)
                        },
                        onRequestExtraBall = { onReward ->
                            pendingRewardCallback = "+1 Extra Ball" to onReward
                        },
                        onExit = {
                            soundManager.playTap()
                            destination = AppDestination.ModeSelect(GameId.BOTTLE_SMASH)
                        },
                    )
                }
            }
        }

        // Thin fixed bottom banner strip (max 44.dp), never overlapping gameplay or buttons
        AdBannerStrip()
    }

    if (showSettings) {
        SettingsDialog(
            settings = appState.settings,
            onToggleSound = { enabled ->
                prefs.setSoundEnabled(enabled)
                soundManager.enabled = enabled
                appState = appState.copy(settings = appState.settings.copy(soundEnabled = enabled))
                if (enabled) soundManager.playTap()
            },
            onToggleVibration = { enabled ->
                prefs.setVibrationEnabled(enabled)
                hapticManager.enabled = enabled
                appState = appState.copy(settings = appState.settings.copy(vibrationEnabled = enabled))
                if (enabled) hapticManager.tap()
            },
            onResetProgress = {
                prefs.resetProgress()
                appState = prefs.loadState()
                hapticManager.pop()
            },
            onDismiss = { showSettings = false },
        )
    }

    if (showInterstitial) {
        InterstitialAdModal(
            matchesCompleted = appState.matchesCompleted,
            onDismiss = { showInterstitial = false },
        )
    }

    pendingRewardCallback?.let { (label, callback) ->
        RewardedAdModal(
            rewardLabel = label,
            onRewardEarned = {
                pendingRewardCallback = null
                callback()
            },
            onCancel = { pendingRewardCallback = null },
        )
    }
}
