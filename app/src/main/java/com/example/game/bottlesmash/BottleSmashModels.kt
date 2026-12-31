package com.example.game.bottlesmash

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.GlassAmber
import com.example.ui.theme.GlassCobalt
import com.example.ui.theme.GlassEmerald
import com.example.ui.theme.GlassRuby
import com.example.ui.theme.GlassViolet
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

enum class TargetKind {
    BOTTLE,
    BOMB,
    DANGER_CAN,
}

data class ShelfPlatform(
    val id: Int,
    val baseX: Float,
    val y: Float,
    val width: Float,
    val height: Float = 24f,
    val moveRange: Float = 0f,
    val moveSpeed: Float = 0f,
    val phase: Float = 0f,
) {
    fun currentX(timeSec: Float): Float {
        if (moveRange == 0f || moveSpeed == 0f) return baseX
        return baseX + sin(timeSec * moveSpeed + phase) * moveRange
    }
}

data class WoodenBarrier(
    val id: Int,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
)

data class ShelfItem(
    val id: Int,
    val shelfId: Int,
    val relX: Float,      // offset from shelf center
    val relBottomY: Float, // offset above shelf top (0 = resting on shelf, >0 = stacked)
    val kind: TargetKind,
    val color: Color,
    val width: Float = 54f,
    val height: Float = 108f,
    val smashed: Boolean = false,
    val wobble: Float = 0f,
)

data class GlassShard(
    val id: Int,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val angle: Float,
    val spin: Float,
    val size: Float,
    val color: Color,
    val life: Float,
)

data class FlyingBall(
    val x: Float,
    val y: Float,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val active: Boolean = false,
)

data class SmashLevelData(
    val level: Int,
    val balls: Int,
    val shelves: List<ShelfPlatform>,
    val barriers: List<WoodenBarrier>,
    val items: List<ShelfItem>,
)

object BottleSmashWorld {
    const val WORLD_W = 1000f
    const val WORLD_H = 1400f
    const val SLING_X = 500f
    const val SLING_Y = 1140f
    const val BALL_RADIUS = 28f
    const val MAX_PULL = 185f
    const val LAUNCH_POWER = 9.4f
    const val GRAVITY = 1320f

    private val bottlePalette = listOf(GlassEmerald, GlassCobalt, GlassRuby, GlassAmber, GlassViolet)

    private fun bottleColor(i: Int): Color = bottlePalette[i % bottlePalette.size]

    fun duelShelfData(): SmashLevelData {
        val shelves = listOf(
            ShelfPlatform(id = 1, baseX = 500f, y = 430f, width = 560f),
            ShelfPlatform(id = 2, baseX = 500f, y = 690f, width = 620f),
        )
        val items = listOf(
            ShelfItem(1, 1, -180f, 0f, TargetKind.BOTTLE, bottleColor(0)),
            ShelfItem(2, 1, 0f, 0f, TargetKind.BOTTLE, bottleColor(1)),
            ShelfItem(3, 1, 180f, 0f, TargetKind.BOTTLE, bottleColor(2)),
            ShelfItem(4, 2, -200f, 0f, TargetKind.BOTTLE, bottleColor(3)),
            ShelfItem(5, 2, -65f, 0f, TargetKind.BOTTLE, bottleColor(4)),
            ShelfItem(6, 2, 65f, 0f, TargetKind.BOTTLE, bottleColor(0)),
            ShelfItem(7, 2, 200f, 0f, TargetKind.BOTTLE, bottleColor(2)),
        )
        return SmashLevelData(level = 0, balls = 99, shelves = shelves, barriers = emptyList(), items = items)
    }

    fun soloLevel(level: Int): SmashLevelData {
        val l = level.coerceIn(1, 12)
        return when (l) {
            1 -> SmashLevelData(
                level = 1,
                balls = 6,
                shelves = listOf(ShelfPlatform(1, 500f, 560f, 600f)),
                barriers = emptyList(),
                items = listOf(
                    ShelfItem(1, 1, -190f, 0f, TargetKind.BOTTLE, bottleColor(0)),
                    ShelfItem(2, 1, 0f, 0f, TargetKind.BOTTLE, bottleColor(1)),
                    ShelfItem(3, 1, 190f, 0f, TargetKind.BOTTLE, bottleColor(2)),
                ),
            )
            2 -> SmashLevelData(
                level = 2,
                balls = 6,
                shelves = listOf(
                    ShelfPlatform(1, 500f, 400f, 460f),
                    ShelfPlatform(2, 500f, 640f, 540f),
                ),
                barriers = emptyList(),
                items = listOf(
                    ShelfItem(1, 1, -120f, 0f, TargetKind.BOTTLE, bottleColor(3)),
                    ShelfItem(2, 1, 120f, 0f, TargetKind.BOTTLE, bottleColor(4)),
                    ShelfItem(3, 2, -160f, 0f, TargetKind.BOTTLE, bottleColor(0)),
                    ShelfItem(4, 2, 160f, 0f, TargetKind.BOTTLE, bottleColor(2)),
                ),
            )
            3 -> SmashLevelData(
                level = 3,
                balls = 6,
                shelves = listOf(
                    ShelfPlatform(1, 500f, 520f, 640f),
                ),
                barriers = emptyList(),
                items = listOf(
                    ShelfItem(1, 1, -230f, 0f, TargetKind.BOTTLE, bottleColor(0)),
                    ShelfItem(2, 1, -110f, 0f, TargetKind.BOTTLE, bottleColor(1)),
                    ShelfItem(3, 1, 0f, 0f, TargetKind.BOMB, Color.DarkGray, width = 62f, height = 68f),
                    ShelfItem(4, 1, 110f, 0f, TargetKind.BOTTLE, bottleColor(2)),
                    ShelfItem(5, 1, 230f, 0f, TargetKind.BOTTLE, bottleColor(3)),
                ),
            )
            4 -> SmashLevelData(
                level = 4,
                balls = 6,
                shelves = listOf(ShelfPlatform(1, 500f, 580f, 620f)),
                barriers = listOf(WoodenBarrier(1, 500f, 750f, 180f, 30f)),
                items = listOf(
                    ShelfItem(1, 1, -135f, 0f, TargetKind.BOTTLE, bottleColor(0)),
                    ShelfItem(2, 1, 0f, 0f, TargetKind.BOTTLE, bottleColor(1)),
                    ShelfItem(3, 1, 135f, 0f, TargetKind.BOTTLE, bottleColor(2)),
                    ShelfItem(4, 1, -68f, 110f, TargetKind.BOTTLE, bottleColor(3)),
                    ShelfItem(5, 1, 68f, 110f, TargetKind.BOTTLE, bottleColor(4)),
                ),
            )
            5 -> SmashLevelData(
                level = 5,
                balls = 6,
                shelves = listOf(
                    ShelfPlatform(1, 500f, 440f, 460f, moveRange = 135f, moveSpeed = 1.15f),
                    ShelfPlatform(2, 500f, 690f, 520f),
                ),
                barriers = emptyList(),
                items = listOf(
                    ShelfItem(1, 1, -130f, 0f, TargetKind.BOTTLE, bottleColor(1)),
                    ShelfItem(2, 1, 0f, 0f, TargetKind.DANGER_CAN, Color.Red, width = 52f, height = 84f),
                    ShelfItem(3, 1, 130f, 0f, TargetKind.BOTTLE, bottleColor(3)),
                    ShelfItem(4, 2, -160f, 0f, TargetKind.BOTTLE, bottleColor(0)),
                    ShelfItem(5, 2, 160f, 0f, TargetKind.BOTTLE, bottleColor(2)),
                ),
            )
            6 -> SmashLevelData(
                level = 6,
                balls = 6,
                shelves = listOf(
                    ShelfPlatform(1, 500f, 400f, 540f, moveRange = 110f, moveSpeed = 1.3f),
                    ShelfPlatform(2, 500f, 660f, 580f, moveRange = 110f, moveSpeed = 1.3f, phase = 3.14f),
                ),
                barriers = listOf(WoodenBarrier(1, 240f, 530f, 110f, 26f)),
                items = listOf(
                    ShelfItem(1, 1, -160f, 0f, TargetKind.BOTTLE, bottleColor(2)),
                    ShelfItem(2, 1, 0f, 0f, TargetKind.BOTTLE, bottleColor(4)),
                    ShelfItem(3, 1, 160f, 0f, TargetKind.BOMB, Color.DarkGray, width = 62f, height = 68f),
                    ShelfItem(4, 2, -180f, 0f, TargetKind.BOTTLE, bottleColor(0)),
                    ShelfItem(5, 2, 0f, 0f, TargetKind.DANGER_CAN, Color.Red, width = 52f, height = 84f),
                    ShelfItem(6, 2, 180f, 0f, TargetKind.BOTTLE, bottleColor(3)),
                ),
            )
            7 -> SmashLevelData(
                level = 7,
                balls = 5,
                shelves = listOf(
                    ShelfPlatform(1, 500f, 560f, 680f),
                ),
                barriers = listOf(
                    WoodenBarrier(1, 310f, 750f, 130f, 28f),
                    WoodenBarrier(2, 690f, 750f, 130f, 28f),
                ),
                items = listOf(
                    ShelfItem(1, 1, -240f, 0f, TargetKind.BOTTLE, bottleColor(0)),
                    ShelfItem(2, 1, -130f, 0f, TargetKind.BOMB, Color.DarkGray, width = 60f, height = 66f),
                    ShelfItem(3, 1, 0f, 0f, TargetKind.BOTTLE, bottleColor(1)),
                    ShelfItem(4, 1, 0f, 110f, TargetKind.BOTTLE, bottleColor(4)),
                    ShelfItem(5, 1, 130f, 0f, TargetKind.DANGER_CAN, Color.Red, width = 52f, height = 84f),
                    ShelfItem(6, 1, 240f, 0f, TargetKind.BOTTLE, bottleColor(2)),
                ),
            )
            8 -> SmashLevelData(
                level = 8,
                balls = 5,
                shelves = listOf(
                    ShelfPlatform(1, 500f, 380f, 440f, moveRange = 160f, moveSpeed = 1.55f),
                    ShelfPlatform(2, 500f, 630f, 540f, moveRange = 120f, moveSpeed = 1.1f, phase = 1.6f),
                ),
                barriers = emptyList(),
                items = listOf(
                    ShelfItem(1, 1, -140f, 0f, TargetKind.BOTTLE, bottleColor(3)),
                    ShelfItem(2, 1, 0f, 0f, TargetKind.BOTTLE, bottleColor(1)),
                    ShelfItem(3, 1, 140f, 0f, TargetKind.BOTTLE, bottleColor(2)),
                    ShelfItem(4, 2, -180f, 0f, TargetKind.DANGER_CAN, Color.Red, width = 52f, height = 84f),
                    ShelfItem(5, 2, -60f, 0f, TargetKind.BOTTLE, bottleColor(0)),
                    ShelfItem(6, 2, 60f, 0f, TargetKind.BOTTLE, bottleColor(4)),
                    ShelfItem(7, 2, 180f, 0f, TargetKind.BOMB, Color.DarkGray, width = 60f, height = 66f),
                ),
            )
            else -> {
                val speedBoost = 1.35f + (l - 8) * 0.22f
                val balls = (6 - (l - 9).coerceAtLeast(0) / 2).coerceAtLeast(4)
                SmashLevelData(
                    level = l,
                    balls = balls,
                    shelves = listOf(
                        ShelfPlatform(1, 500f, 370f, 500f, moveRange = 150f, moveSpeed = speedBoost),
                        ShelfPlatform(2, 500f, 620f, 580f, moveRange = 130f, moveSpeed = speedBoost * 0.88f, phase = 2.4f),
                    ),
                    barriers = listOf(
                        WoodenBarrier(1, 500f, 800f, 190f, 28f),
                    ),
                    items = listOf(
                        ShelfItem(1, 1, -170f, 0f, TargetKind.BOTTLE, bottleColor(l)),
                        ShelfItem(2, 1, -55f, 0f, TargetKind.BOMB, Color.DarkGray, width = 60f, height = 66f),
                        ShelfItem(3, 1, 60f, 0f, TargetKind.BOTTLE, bottleColor(l + 1)),
                        ShelfItem(4, 1, 175f, 0f, TargetKind.BOTTLE, bottleColor(l + 2)),
                        ShelfItem(5, 2, -200f, 0f, TargetKind.BOTTLE, bottleColor(l + 3)),
                        ShelfItem(6, 2, -80f, 0f, TargetKind.DANGER_CAN, Color.Red, width = 52f, height = 84f),
                        ShelfItem(7, 2, 60f, 0f, TargetKind.BOTTLE, bottleColor(l + 4)),
                        ShelfItem(8, 2, 60f, 110f, TargetKind.BOTTLE, bottleColor(l)),
                        ShelfItem(9, 2, 200f, 0f, TargetKind.BOMB, Color.DarkGray, width = 60f, height = 66f),
                    ),
                )
            }
        }
    }

    fun spawnGlassShards(x: Float, y: Float, color: Color, startId: Int, count: Int = 14): List<GlassShard> {
        return (0 until count).map { i ->
            val angle = Random.nextFloat() * 6.28318f
            val speed = 180f + Random.nextFloat() * 440f
            GlassShard(
                id = startId + i,
                x = x + (Random.nextFloat() - 0.5f) * 24f,
                y = y + (Random.nextFloat() - 0.5f) * 44f,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed - 220f,
                angle = Random.nextFloat() * 360f,
                spin = (Random.nextFloat() - 0.5f) * 600f,
                size = 11f + Random.nextFloat() * 14f,
                color = if (i % 4 == 0) Color.White else color,
                life = 1f,
            )
        }
    }

    fun spawnExplosionShards(x: Float, y: Float, startId: Int): List<GlassShard> {
        val colors = listOf(Color(0xFFFFD60A), Color(0xFFFF6D00), Color(0xFFEF233C), Color(0xFF2B2D42))
        return (0 until 26).map { i ->
            val angle = Random.nextFloat() * 6.28318f
            val speed = 220f + Random.nextFloat() * 560f
            GlassShard(
                id = startId + i,
                x = x,
                y = y,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed - 240f,
                angle = Random.nextFloat() * 360f,
                spin = (Random.nextFloat() - 0.5f) * 700f,
                size = 14f + Random.nextFloat() * 20f,
                color = colors[i % colors.size],
                life = 1f,
            )
        }
    }
}
