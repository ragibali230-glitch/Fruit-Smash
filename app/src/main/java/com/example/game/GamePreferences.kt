package com.example.game

import android.content.Context
import android.content.SharedPreferences

class GamePreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadState(): AppState {
        val sound = prefs.getBoolean(KEY_SOUND, true)
        val vibration = prefs.getBoolean(KEY_VIBRATION, true)
        val matches = prefs.getInt(KEY_MATCHES_COMPLETED, 0)
        return AppState(
            settings = GameSettings(soundEnabled = sound, vibrationEnabled = vibration),
            fruitRush = loadProgress(GameId.FRUIT_RUSH),
            bottleSmash = loadProgress(GameId.BOTTLE_SMASH),
            matchesCompleted = matches,
        )
    }

    private fun loadProgress(game: GameId): GameProgress {
        val prefix = game.name.lowercase()
        val highest = prefs.getInt("${prefix}_highest_level", 1).coerceIn(1, game.maxLevels)
        val highScore = prefs.getInt("${prefix}_high_score", 0)
        val stars = mutableMapOf<Int, Int>()
        for (lvl in 1..game.maxLevels) {
            val s = prefs.getInt("${prefix}_stars_$lvl", 0)
            if (s > 0) stars[lvl] = s
        }
        return GameProgress(highestLevel = highest, highScore = highScore, starsByLevel = stars)
    }

    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND, enabled).apply()
    }

    fun setVibrationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VIBRATION, enabled).apply()
    }

    fun recordSoloWin(game: GameId, level: Int, score: Int, stars: Int): GameProgress {
        val prefix = game.name.lowercase()
        val current = loadProgress(game)
        val newHighest = maxOf(current.highestLevel, (level + 1).coerceAtMost(game.maxLevels))
        val newHighScore = maxOf(current.highScore, score)
        val bestStars = maxOf(current.starsByLevel[level] ?: 0, stars.coerceIn(1, 3))
        prefs.edit()
            .putInt("${prefix}_highest_level", newHighest)
            .putInt("${prefix}_high_score", newHighScore)
            .putInt("${prefix}_stars_$level", bestStars)
            .apply()
        return loadProgress(game)
    }

    fun recordHighScore(game: GameId, score: Int): GameProgress {
        val prefix = game.name.lowercase()
        val current = loadProgress(game)
        val newHighScore = maxOf(current.highScore, score)
        if (newHighScore != current.highScore) {
            prefs.edit().putInt("${prefix}_high_score", newHighScore).apply()
        }
        return loadProgress(game)
    }

    fun incrementMatchesCompleted(): Int {
        val next = prefs.getInt(KEY_MATCHES_COMPLETED, 0) + 1
        prefs.edit().putInt(KEY_MATCHES_COMPLETED, next).apply()
        return next
    }

    fun resetProgress() {
        val sound = prefs.getBoolean(KEY_SOUND, true)
        val vibration = prefs.getBoolean(KEY_VIBRATION, true)
        prefs.edit()
            .clear()
            .putBoolean(KEY_SOUND, sound)
            .putBoolean(KEY_VIBRATION, vibration)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "fruit_and_smash_prefs"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_VIBRATION = "vibration_enabled"
        private const val KEY_MATCHES_COMPLETED = "matches_completed"
    }
}
