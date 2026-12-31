package com.example.game

enum class GameId(val title: String, val maxLevels: Int = 12) {
    FRUIT_RUSH("Fruit Rush"),
    BOTTLE_SMASH("Bottle Smash"),
}

enum class PlayMode(val label: String, val subtitle: String) {
    SPLIT_1V1("1v1 Split-Screen", "Play face-to-face on one phone"),
    VS_BOT("VS AI Bot", "Challenge a smart arcade bot"),
    SOLO_LEVELS("Solo Levels", "Progressive stages & hazards"),
}

enum class BotDifficulty(val label: String, val accentHex: Long) {
    EASY("Easy", 0xFF00C48C),
    MEDIUM("Medium", 0xFFFFB703),
    HARD("Hard", 0xFFEF233C),
}

sealed class AppDestination {
    data object Home : AppDestination()
    data class ModeSelect(val game: GameId) : AppDestination()
    data class FruitRush(
        val mode: PlayMode,
        val difficulty: BotDifficulty = BotDifficulty.MEDIUM,
        val level: Int = 1,
    ) : AppDestination()
    data class BottleSmash(
        val mode: PlayMode,
        val difficulty: BotDifficulty = BotDifficulty.MEDIUM,
        val level: Int = 1,
    ) : AppDestination()
}

data class GameSettings(
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
)

data class GameProgress(
    val highestLevel: Int = 1,
    val highScore: Int = 0,
    val starsByLevel: Map<Int, Int> = emptyMap(),
)

data class AppState(
    val settings: GameSettings = GameSettings(),
    val fruitRush: GameProgress = GameProgress(),
    val bottleSmash: GameProgress = GameProgress(),
    val matchesCompleted: Int = 0,
)
