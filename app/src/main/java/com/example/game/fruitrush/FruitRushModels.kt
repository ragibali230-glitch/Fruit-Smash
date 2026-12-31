package com.example.game.fruitrush

import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class FruitTile(
    val id: Int,
    val kind: FruitKind,
    val picked: Boolean = false,
    val wrongFlashUntil: Long = 0L,
)

data class SplashParticle(
    val id: Int,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val color: Color,
    val radius: Float,
    val life: Float,
)

data class FloatingPopup(
    val id: Int,
    val text: String,
    val x: Float,
    val y: Float,
    val color: Color,
    val life: Float,
)

data class FruitLevelConfig(
    val level: Int,
    val rows: Int,
    val cols: Int,
    val targetCount: Int,
    val timeSeconds: Int,
    val bombCount: Int,
    val rottenCount: Int,
    val distinctFruits: Int,
    val multiWave: Boolean,
)

object FruitRushGenerator {
    val regularFruits = listOf(
        FruitKind.BANANA,
        FruitKind.APPLE,
        FruitKind.MANGO,
        FruitKind.GRAPES,
        FruitKind.STRAWBERRY,
        FruitKind.ORANGE,
        FruitKind.WATERMELON,
    )

    fun soloConfig(level: Int): FruitLevelConfig {
        val clamped = level.coerceIn(1, 12)
        return when (clamped) {
            1 -> FruitLevelConfig(1, 3, 3, 3, 22, bombCount = 0, rottenCount = 0, distinctFruits = 3, multiWave = false)
            2 -> FruitLevelConfig(2, 3, 3, 4, 19, bombCount = 1, rottenCount = 0, distinctFruits = 4, multiWave = false)
            3 -> FruitLevelConfig(3, 4, 3, 4, 18, bombCount = 1, rottenCount = 1, distinctFruits = 4, multiWave = false)
            4 -> FruitLevelConfig(4, 4, 3, 5, 17, bombCount = 2, rottenCount = 1, distinctFruits = 5, multiWave = false)
            5 -> FruitLevelConfig(5, 4, 4, 5, 18, bombCount = 2, rottenCount = 1, distinctFruits = 5, multiWave = true)
            6 -> FruitLevelConfig(6, 4, 4, 6, 17, bombCount = 2, rottenCount = 2, distinctFruits = 6, multiWave = true)
            7 -> FruitLevelConfig(7, 4, 4, 6, 15, bombCount = 3, rottenCount = 2, distinctFruits = 6, multiWave = true)
            8 -> FruitLevelConfig(8, 5, 4, 7, 16, bombCount = 3, rottenCount = 2, distinctFruits = 7, multiWave = true)
            9 -> FruitLevelConfig(9, 5, 4, 7, 14, bombCount = 3, rottenCount = 3, distinctFruits = 7, multiWave = true)
            10 -> FruitLevelConfig(10, 5, 4, 8, 13, bombCount = 4, rottenCount = 2, distinctFruits = 7, multiWave = true)
            11 -> FruitLevelConfig(11, 5, 4, 8, 12, bombCount = 4, rottenCount = 3, distinctFruits = 7, multiWave = true)
            else -> FruitLevelConfig(12, 5, 4, 9, 11, bombCount = 5, rottenCount = 3, distinctFruits = 7, multiWave = true)
        }
    }

    fun generateBoard(
        rows: Int,
        cols: Int,
        targetCount: Int,
        bombCount: Int,
        rottenCount: Int,
        distinctFruits: Int,
        forcedTarget: FruitKind? = null,
        idOffset: Int = 0,
    ): Pair<FruitKind, List<FruitTile>> {
        val total = rows * cols
        val pool = regularFruits.shuffled().take(distinctFruits.coerceIn(3, regularFruits.size))
        val target = forcedTarget ?: pool.first()
        val others = pool.filter { it != target }.ifEmpty { regularFruits.filter { it != target } }

        val items = mutableListOf<FruitKind>()
        repeat(targetCount.coerceAtMost(total - bombCount - rottenCount)) {
            items.add(target)
        }
        repeat(bombCount.coerceAtLeast(0)) {
            if (items.size < total) items.add(FruitKind.BOMB)
        }
        repeat(rottenCount.coerceAtLeast(0)) {
            if (items.size < total) {
                // Keep rotten visually tricky when apple is target
                items.add(FruitKind.ROTTEN)
            }
        }
        while (items.size < total) {
            items.add(others[Random.nextInt(others.size)])
        }
        items.shuffle()
        return target to items.mapIndexed { idx, kind ->
            FruitTile(id = idOffset + idx, kind = kind)
        }
    }

    fun spawnConfetti(originX: Float, originY: Float, count: Int, startId: Int): List<SplashParticle> {
        val palette = listOf(
            Color(0xFFFF5A36),
            Color(0xFFFFB703),
            Color(0xFF00C48C),
            Color(0xFF0095FF),
            Color(0xFF8338EC),
            Color(0xFFFF2A6D),
        )
        return (0 until count).map { i ->
            val angle = Random.nextFloat() * 6.28318f
            val speed = 120f + Random.nextFloat() * 340f
            SplashParticle(
                id = startId + i,
                x = originX,
                y = originY,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed - 180f,
                color = palette[i % palette.size],
                radius = 6f + Random.nextFloat() * 7f,
                life = 1f,
            )
        }
    }
}
