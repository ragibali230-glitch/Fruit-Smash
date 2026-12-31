package com.example.game.bottlesmash

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.BotDifficulty
import com.example.game.HapticManager
import com.example.game.PlayMode
import com.example.game.SoundManager
import com.example.game.fruitrush.RushResultOverlay
import com.example.ui.theme.ArcadeCoral
import com.example.ui.theme.ArcadeGold
import com.example.ui.theme.ArcadeInk
import com.example.ui.theme.ArcadeMint
import com.example.ui.theme.ArcadeSky
import com.example.ui.theme.GrassDeep
import com.example.ui.theme.GrassTop
import com.example.ui.theme.SkyHorizonBottom
import com.example.ui.theme.SkyHorizonMid
import com.example.ui.theme.SkyHorizonTop
import com.example.ui.theme.WoodDark
import com.example.ui.theme.WoodLight
import com.example.ui.theme.WoodMid
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

private enum class SmashOutcome {
    PLAYING,
    SOLO_WIN,
    SOLO_LOSE_BALLS,
    SOLO_LOSE_BOMB,
    P1_WIN,
    P2_WIN,
}

@Composable
fun BottleSmashScreen(
    mode: PlayMode,
    difficulty: BotDifficulty,
    level: Int,
    maxLevels: Int,
    soundManager: SoundManager,
    hapticManager: HapticManager,
    onMatchFinished: (won: Boolean, score: Int, stars: Int) -> Unit,
    onNextLevel: (Int) -> Unit,
    onRequestExtraBall: (onReward: () -> Unit) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onExit)

    val scope = rememberCoroutineScope()
    var roundKey by remember { mutableIntStateOf(0) }
    val baseLevel = remember(mode, level, roundKey) {
        if (mode == PlayMode.SOLO_LEVELS) BottleSmashWorld.soloLevel(level)
        else BottleSmashWorld.duelShelfData()
    }

    var outcome by remember(roundKey) { mutableStateOf(SmashOutcome.PLAYING) }
    var isP1Turn by remember(roundKey) { mutableStateOf(true) }
    var p1Items by remember(roundKey) { mutableStateOf(baseLevel.items) }
    var p2Items by remember(roundKey) { mutableStateOf(baseLevel.items.map { it.copy() }) }
    var ballsLeft by remember(roundKey) { mutableIntStateOf(baseLevel.balls) }
    var p1Score by remember(roundKey) { mutableIntStateOf(0) }
    var p2Score by remember(roundKey) { mutableIntStateOf(0) }
    var rewardUsed by remember(roundKey) { mutableStateOf(false) }
    var resultRecorded by remember(roundKey) { mutableStateOf(false) }
    var earnedStars by remember(roundKey) { mutableIntStateOf(0) }

    // World clock & visual fx
    var worldTime by remember(roundKey) { mutableFloatStateOf(0f) }
    var ball by remember(roundKey) { mutableStateOf(FlyingBall(BottleSmashWorld.SLING_X, BottleSmashWorld.SLING_Y)) }
    var isDragging by remember(roundKey) { mutableStateOf(false) }
    var dragPos by remember(roundKey) { mutableStateOf(Offset(BottleSmashWorld.SLING_X, BottleSmashWorld.SLING_Y)) }
    var shards by remember(roundKey) { mutableStateOf<List<GlassShard>>(emptyList()) }
    var shardSeq by remember { mutableIntStateOf(1) }
    var explosionFlash by remember(roundKey) { mutableFloatStateOf(0f) }
    val shakeAnim = remember { Animatable(0f) }

    // Active viewport mapping stored for pointer input conversions
    var viewportScale by remember { mutableFloatStateOf(1f) }
    var viewportOffsetX by remember { mutableFloatStateOf(0f) }
    var viewportOffsetY by remember { mutableFloatStateOf(0f) }

    fun triggerShake(power: Float) {
        scope.launch {
            shakeAnim.snapTo(power)
            shakeAnim.animateTo(-power * 0.6f, spring(stiffness = 1200f))
            shakeAnim.animateTo(power * 0.35f, spring(stiffness = 1100f))
            shakeAnim.animateTo(0f, spring(stiffness = 800f))
        }
    }

    fun launchVelocityFromPull(pullPos: Offset): Offset {
        val dx = BottleSmashWorld.SLING_X - pullPos.x
        val dy = BottleSmashWorld.SLING_Y - pullPos.y
        return Offset(dx * BottleSmashWorld.LAUNCH_POWER, dy * BottleSmashWorld.LAUNCH_POWER)
    }

    fun finishShot() {
        ball = FlyingBall(BottleSmashWorld.SLING_X, BottleSmashWorld.SLING_Y, active = false)
        dragPos = Offset(BottleSmashWorld.SLING_X, BottleSmashWorld.SLING_Y)
        isDragging = false

        if (outcome != SmashOutcome.PLAYING) return

        val p1Remaining = p1Items.count { it.kind == TargetKind.BOTTLE && !it.smashed }
        val p2Remaining = p2Items.count { it.kind == TargetKind.BOTTLE && !it.smashed }

        if (mode == PlayMode.SOLO_LEVELS) {
            if (p1Remaining == 0) {
                val bonus = ballsLeft * 250
                p1Score += bonus
                earnedStars = when {
                    ballsLeft >= 3 -> 3
                    ballsLeft >= 1 -> 2
                    else -> 1
                }
                outcome = SmashOutcome.SOLO_WIN
                soundManager.playWinFanfare()
                hapticManager.win()
                if (!resultRecorded) {
                    resultRecorded = true
                    onMatchFinished(true, p1Score, earnedStars)
                }
            } else if (ballsLeft <= 0) {
                outcome = SmashOutcome.SOLO_LOSE_BALLS
                soundManager.playLoseTone()
                hapticManager.error()
                if (!resultRecorded) {
                    resultRecorded = true
                    onMatchFinished(false, p1Score, 0)
                }
            }
        } else {
            if (p1Remaining == 0) {
                outcome = SmashOutcome.P1_WIN
                soundManager.playWinFanfare()
                hapticManager.win()
                if (!resultRecorded) {
                    resultRecorded = true
                    onMatchFinished(true, p1Score, 0)
                }
            } else if (p2Remaining == 0) {
                outcome = SmashOutcome.P2_WIN
                soundManager.playLoseTone()
                hapticManager.error()
                if (!resultRecorded) {
                    resultRecorded = true
                    onMatchFinished(false, p1Score, 0)
                }
            } else {
                isP1Turn = !isP1Turn
            }
        }
    }

    // Main 60fps physics loop
    LaunchedEffect(roundKey) {
        var lastNanos = 0L
        while (true) {
            val frameNanos = withFrameNanos { it }
            if (lastNanos == 0L) {
                lastNanos = frameNanos
                continue
            }
            val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceAtMost(0.035f)
            lastNanos = frameNanos
            worldTime += dt

            if (explosionFlash > 0f) {
                explosionFlash = (explosionFlash - dt * 2.4f).coerceAtLeast(0f)
            }

            // Update glass shard particles
            if (shards.isNotEmpty()) {
                shards = shards.mapNotNull { s ->
                    val nl = s.life - dt * 0.95f
                    if (nl <= 0f) null else s.copy(
                        x = s.x + s.vx * dt,
                        y = s.y + s.vy * dt,
                        vy = s.vy + 980f * dt,
                        angle = s.angle + s.spin * dt,
                        life = nl,
                    )
                }
            }

            // Decay wobble on active items
            if (isP1Turn) {
                if (p1Items.any { it.wobble != 0f }) {
                    p1Items = p1Items.map {
                        if (abs(it.wobble) < 0.02f) it.copy(wobble = 0f)
                        else it.copy(wobble = it.wobble * 0.85f)
                    }
                }
            } else {
                if (p2Items.any { it.wobble != 0f }) {
                    p2Items = p2Items.map {
                        if (abs(it.wobble) < 0.02f) it.copy(wobble = 0f)
                        else it.copy(wobble = it.wobble * 0.85f)
                    }
                }
            }

            // Ball physics step
            if (ball.active && outcome == SmashOutcome.PLAYING) {
                val nx = ball.x + ball.vx * dt
                var ny = ball.y + ball.vy * dt
                var nvx = ball.vx
                var nvy = ball.vy + BottleSmashWorld.GRAVITY * dt

                // Wall bounce gently
                if (nx < BottleSmashWorld.BALL_RADIUS) {
                    nvx = abs(nvx) * 0.65f
                } else if (nx > BottleSmashWorld.WORLD_W - BottleSmashWorld.BALL_RADIUS) {
                    nvx = -abs(nvx) * 0.65f
                }

                // Wooden barrier collisions
                for (bar in baseLevel.barriers) {
                    val left = bar.x - bar.width / 2f - BottleSmashWorld.BALL_RADIUS
                    val right = bar.x + bar.width / 2f + BottleSmashWorld.BALL_RADIUS
                    val top = bar.y - bar.height / 2f - BottleSmashWorld.BALL_RADIUS
                    val bottom = bar.y + bar.height / 2f + BottleSmashWorld.BALL_RADIUS
                    if (nx in left..right && ny in top..bottom) {
                        nvy = -nvy * 0.6f
                        nvx *= 0.88f
                        ny = if (ball.vy > 0f) top - 2f else bottom + 2f
                        soundManager.playBottleClink()
                        hapticManager.tap()
                        triggerShake(6f)
                    }
                }

                // Shelf platform edge bounce (subtle)
                val shelfMap = baseLevel.shelves.associateBy { it.id }

                // Check item collisions
                val activeList = if (isP1Turn) p1Items else p2Items
                var hitHazard = false
                var modified = false
                val updated = activeList.map { item ->
                    if (item.smashed) return@map item
                    val shelf = shelfMap[item.shelfId] ?: return@map item
                    val cx = shelf.currentX(worldTime) + item.relX
                    val bottomY = shelf.y - shelf.height / 2f - item.relBottomY
                    val cy = bottomY - item.height / 2f
                    val halfW = item.width / 2f + BottleSmashWorld.BALL_RADIUS * 0.86f
                    val halfH = item.height / 2f + BottleSmashWorld.BALL_RADIUS * 0.82f

                    if (abs(nx - cx) <= halfW && abs(ny - cy) <= halfH) {
                        modified = true
                        if (item.kind == TargetKind.BOTTLE) {
                            soundManager.playGlassShatter()
                            hapticManager.shatter()
                            triggerShake(12f)
                            shards = shards + BottleSmashWorld.spawnGlassShards(cx, cy, item.color, shardSeq)
                            shardSeq += 20
                            if (isP1Turn) p1Score += 150 else p2Score += 150
                            item.copy(smashed = true)
                        } else {
                            // Hit Bomb or Red Danger Can!
                            hitHazard = true
                            soundManager.playExplosion()
                            hapticManager.explosion()
                            triggerShake(32f)
                            explosionFlash = 1f
                            shards = shards + BottleSmashWorld.spawnExplosionShards(cx, cy, shardSeq)
                            shardSeq += 30
                            item.copy(smashed = true)
                        }
                    } else {
                        item
                    }
                }

                if (modified) {
                    if (isP1Turn) {
                        p1Items = updated.map { if (!it.smashed) it.copy(wobble = 0.22f) else it }
                    } else {
                        p2Items = updated.map { if (!it.smashed) it.copy(wobble = 0.22f) else it }
                    }
                    // Slow ball slightly after smashing glass
                    nvx *= 0.84f
                    nvy *= 0.88f
                }

                ball = FlyingBall(nx.coerceIn(BottleSmashWorld.BALL_RADIUS, BottleSmashWorld.WORLD_W - BottleSmashWorld.BALL_RADIUS), ny, nvx, nvy, active = true)

                if (hitHazard && mode == PlayMode.SOLO_LEVELS) {
                    ball = FlyingBall(BottleSmashWorld.SLING_X, BottleSmashWorld.SLING_Y, active = false)
                    outcome = SmashOutcome.SOLO_LOSE_BOMB
                    soundManager.playLoseTone()
                    if (!resultRecorded) {
                        resultRecorded = true
                        onMatchFinished(false, p1Score, 0)
                    }
                } else {
                    val allGone = updated.none { it.kind == TargetKind.BOTTLE && !it.smashed }
                    if (allGone || ny > BottleSmashWorld.WORLD_H + 140f || ny < -360f || (abs(nvx) < 12f && abs(nvy) < 12f)) {
                        finishShot()
                    }
                }
            }
        }
    }

    // VS AI Bot turn automation (smoothly pulls back slingshot & shoots!)
    LaunchedEffect(mode, difficulty, isP1Turn, outcome, roundKey) {
        if (mode != PlayMode.VS_BOT || isP1Turn || outcome != SmashOutcome.PLAYING) return@LaunchedEffect
        delay(650L)
        if (outcome != SmashOutcome.PLAYING || ball.active) return@LaunchedEffect
        val remaining = p2Items.filter { it.kind == TargetKind.BOTTLE && !it.smashed }
        val target = remaining.randomOrNull() ?: return@LaunchedEffect
        val shelf = baseLevel.shelves.first { it.id == target.shelfId }
        val tx = shelf.currentX(worldTime) + target.relX
        val ty = shelf.y - shelf.height / 2f - target.relBottomY - target.height * 0.5f

        // Solve rough launch velocity for flight time T
        val flightT = 0.66f
        val scatter = when (difficulty) {
            BotDifficulty.EASY -> 160f
            BotDifficulty.MEDIUM -> 80f
            BotDifficulty.HARD -> 24f
        }
        val aimX = tx + (Random.nextFloat() - 0.5f) * scatter
        val vx = (aimX - BottleSmashWorld.SLING_X) / flightT
        val vy = (ty - BottleSmashWorld.SLING_Y - 0.5f * BottleSmashWorld.GRAVITY * flightT * flightT) / flightT
        var pullX = BottleSmashWorld.SLING_X - vx / BottleSmashWorld.LAUNCH_POWER
        var pullY = BottleSmashWorld.SLING_Y - vy / BottleSmashWorld.LAUNCH_POWER
        val pullDx = pullX - BottleSmashWorld.SLING_X
        val pullDy = pullY - BottleSmashWorld.SLING_Y
        val dist = hypot(pullDx, pullDy)
        if (dist > BottleSmashWorld.MAX_PULL) {
            pullX = BottleSmashWorld.SLING_X + pullDx / dist * BottleSmashWorld.MAX_PULL
            pullY = BottleSmashWorld.SLING_Y + pullDy / dist * BottleSmashWorld.MAX_PULL
        }

        // Animate pull back for 450ms
        isDragging = true
        val steps = 12
        for (i in 1..steps) {
            val f = i.toFloat() / steps
            dragPos = Offset(
                BottleSmashWorld.SLING_X + (pullX - BottleSmashWorld.SLING_X) * f,
                BottleSmashWorld.SLING_Y + (pullY - BottleSmashWorld.SLING_Y) * f,
            )
            delay(36L)
        }
        val v = launchVelocityFromPull(dragPos)
        isDragging = false
        soundManager.playLaunchWhoosh()
        ball = FlyingBall(BottleSmashWorld.SLING_X, BottleSmashWorld.SLING_Y, v.x, v.y, active = true)
    }

    val p1Left = p1Items.count { it.kind == TargetKind.BOTTLE && !it.smashed }
    val p2Left = p2Items.count { it.kind == TargetKind.BOTTLE && !it.smashed }
    val activeItems = if (isP1Turn) p1Items else p2Items
    val canDrag = outcome == SmashOutcome.PLAYING && !ball.active && (mode != PlayMode.VS_BOT || isP1Turn)
    val rotateBoard = mode == PlayMode.SPLIT_1V1 && !isP1Turn && outcome == SmashOutcome.PLAYING

    Box(
        modifier = modifier
            .fillMaxSize()
            .offset { IntOffset(shakeAnim.value.roundToInt(), 0) },
    ) {
        // Full-bleed Canvas world (rotates 180° for Player 2 turn in 1v1!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = if (rotateBoard) 180f else 0f
                }
                .pointerInput(canDrag, rotateBoard, viewportScale, viewportOffsetX, viewportOffsetY) {
                    if (!canDrag) return@pointerInput
                    detectDragGestures(
                        onDragStart = { startPx ->
                            val wx = (startPx.x - viewportOffsetX) / viewportScale
                            val wy = (startPx.y - viewportOffsetY) / viewportScale
                            if (hypot(wx - BottleSmashWorld.SLING_X, wy - BottleSmashWorld.SLING_Y) < 220f) {
                                isDragging = true
                                dragPos = Offset(wx, wy)
                                soundManager.playSlingStretch()
                            }
                        },
                        onDrag = { change, _ ->
                            if (!isDragging) return@detectDragGestures
                            change.consume()
                            val wx = (change.position.x - viewportOffsetX) / viewportScale
                            val wy = (change.position.y - viewportOffsetY) / viewportScale
                            var dx = wx - BottleSmashWorld.SLING_X
                            var dy = (wy - BottleSmashWorld.SLING_Y).coerceAtLeast(18f)
                            val dist = sqrt(dx * dx + dy * dy)
                            if (dist > BottleSmashWorld.MAX_PULL) {
                                dx = dx / dist * BottleSmashWorld.MAX_PULL
                                dy = dy / dist * BottleSmashWorld.MAX_PULL
                            }
                            dragPos = Offset(BottleSmashWorld.SLING_X + dx, BottleSmashWorld.SLING_Y + dy)
                        },
                        onDragEnd = {
                            if (!isDragging) return@detectDragGestures
                            val dist = hypot(
                                dragPos.x - BottleSmashWorld.SLING_X,
                                dragPos.y - BottleSmashWorld.SLING_Y,
                            )
                            if (dist > 28f) {
                                val v = launchVelocityFromPull(dragPos)
                                soundManager.playLaunchWhoosh()
                                hapticManager.tap()
                                if (mode == PlayMode.SOLO_LEVELS) {
                                    ballsLeft = (ballsLeft - 1).coerceAtLeast(0)
                                }
                                ball = FlyingBall(
                                    x = BottleSmashWorld.SLING_X,
                                    y = BottleSmashWorld.SLING_Y,
                                    vx = v.x,
                                    vy = v.y,
                                    active = true,
                                )
                            }
                            isDragging = false
                            dragPos = Offset(BottleSmashWorld.SLING_X, BottleSmashWorld.SLING_Y)
                        },
                        onDragCancel = {
                            isDragging = false
                            dragPos = Offset(BottleSmashWorld.SLING_X, BottleSmashWorld.SLING_Y)
                        },
                    )
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize().testTag("bottle_smash_canvas")) {
                val scale = minOf(size.width / BottleSmashWorld.WORLD_W, size.height / BottleSmashWorld.WORLD_H)
                val ox = (size.width - BottleSmashWorld.WORLD_W * scale) / 2f
                val oy = (size.height - BottleSmashWorld.WORLD_H * scale) / 2f
                viewportScale = scale
                viewportOffsetX = ox
                viewportOffsetY = oy

                // Full sunlit sky background
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(SkyHorizonTop, SkyHorizonMid, SkyHorizonBottom),
                    ),
                )

                fun wx(x: Float) = ox + x * scale
                fun wy(y: Float) = oy + y * scale
                fun ws(v: Float) = v * scale

                // Fluffy drifting clouds
                val cloudDrift = (worldTime * 18f) % 1200f
                drawCloud(wx(cloudDrift - 120f), wy(210f), ws(72f))
                drawCloud(wx((cloudDrift + 520f) % 1200f - 100f), wy(150f), ws(56f))
                drawCloud(wx((cloudDrift + 840f) % 1200f - 100f), wy(290f), ws(60f))

                // Rolling green hills at bottom
                val hills = Path().apply {
                    moveTo(0f, size.height)
                    lineTo(0f, wy(1080f))
                    quadraticTo(size.width * 0.28f, wy(980f), size.width * 0.56f, wy(1080f))
                    quadraticTo(size.width * 0.80f, wy(1150f), size.width, wy(1040f))
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(hills, brush = Brush.verticalGradient(listOf(GrassTop, GrassDeep), startY = wy(1020f), endY = size.height))

                // Wooden barriers
                baseLevel.barriers.forEach { bar ->
                    drawWoodenBeam(
                        cx = wx(bar.x),
                        cy = wy(bar.y),
                        w = ws(bar.width),
                        h = ws(bar.height),
                    )
                }

                // Shelves & items
                val shelfPosMap = mutableMapOf<Int, Float>()
                baseLevel.shelves.forEach { shelf ->
                    val sx = shelf.currentX(worldTime)
                    shelfPosMap[shelf.id] = sx
                    drawWoodenBeam(
                        cx = wx(sx),
                        cy = wy(shelf.y),
                        w = ws(shelf.width),
                        h = ws(shelf.height),
                    )
                }

                activeItems.forEach { item ->
                    if (item.smashed) return@forEach
                    val sx = shelfPosMap[item.shelfId] ?: return@forEach
                    val shelf = baseLevel.shelves.first { it.id == item.shelfId }
                    val ix = wx(sx + item.relX)
                    val bottomY = wy(shelf.y - shelf.height / 2f - item.relBottomY)
                    val iw = ws(item.width)
                    val ih = ws(item.height)
                    val deg = item.wobble * 18f * kotlin.math.sin(worldTime * 30f)

                    rotate(degrees = deg, pivot = Offset(ix, bottomY)) {
                        when (item.kind) {
                            TargetKind.BOTTLE -> drawGlossyBottle(ix, bottomY, iw, ih, item.color)
                            TargetKind.BOMB -> drawWorldBomb(ix, bottomY, iw, ih)
                            TargetKind.DANGER_CAN -> drawDangerCan(ix, bottomY, iw, ih)
                        }
                    }
                }

                // Back slingshot fork + elastic band
                val sx = wx(BottleSmashWorld.SLING_X)
                val sy = wy(BottleSmashWorld.SLING_Y)
                val ballDrawX = if (ball.active) wx(ball.x) else if (isDragging) wx(dragPos.x) else sx
                val ballDrawY = if (ball.active) wy(ball.y) else if (isDragging) wy(dragPos.y) else sy

                // Dotted aiming trajectory preview while pulling back!
                if (isDragging && hypot(dragPos.x - BottleSmashWorld.SLING_X, dragPos.y - BottleSmashWorld.SLING_Y) > 28f) {
                    val v = launchVelocityFromPull(dragPos)
                    for (i in 1..15) {
                        val t = i * 0.055f
                        val px = BottleSmashWorld.SLING_X + v.x * t
                        val py = BottleSmashWorld.SLING_Y + v.y * t + 0.5f * BottleSmashWorld.GRAVITY * t * t
                        if (py > BottleSmashWorld.WORLD_H || px < 0f || px > BottleSmashWorld.WORLD_W) break
                        val alpha = (1f - i / 17f).coerceIn(0.15f, 0.95f)
                        drawCircle(
                            color = Color.White.copy(alpha = alpha),
                            radius = ws(10f - i * 0.35f).coerceAtLeast(3f),
                            center = Offset(wx(px), wy(py)),
                        )
                    }
                }

                // Slingshot fork posts
                drawSlingshotWood(sx, sy, ws(1f))

                // Elastic bands attached to ball when not launched
                if (!ball.active) {
                    drawLine(Color(0xFF4A2C14), Offset(sx - ws(56f), sy - ws(12f)), Offset(ballDrawX, ballDrawY), strokeWidth = ws(12f), cap = StrokeCap.Round)
                    drawLine(Color(0xFF6B3F1D), Offset(sx + ws(56f), sy - ws(12f)), Offset(ballDrawX, ballDrawY), strokeWidth = ws(12f), cap = StrokeCap.Round)
                }

                // Heavy glossy metallic ball
                drawSteelBall(ballDrawX, ballDrawY, ws(BottleSmashWorld.BALL_RADIUS))

                // Hint text circle when idle
                if (!ball.active && !isDragging && canDrag) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.28f + 0.14f * kotlin.math.sin(worldTime * 4f)),
                        radius = ws(56f),
                        center = Offset(sx, sy),
                        style = Stroke(width = ws(4f)),
                    )
                }

                // Glass shards & explosion particles
                shards.forEach { s ->
                    rotate(degrees = s.angle, pivot = Offset(wx(s.x), wy(s.y))) {
                        val sz = ws(s.size)
                        val tri = Path().apply {
                            moveTo(wx(s.x), wy(s.y) - sz * 0.6f)
                            lineTo(wx(s.x) - sz * 0.55f, wy(s.y) + sz * 0.5f)
                            lineTo(wx(s.x) + sz * 0.55f, wy(s.y) + sz * 0.4f)
                            close()
                        }
                        drawPath(tri, color = s.color.copy(alpha = s.life.coerceIn(0f, 1f)))
                    }
                }

                if (explosionFlash > 0f) {
                    drawRect(Color(0xFFFF8800).copy(alpha = explosionFlash * 0.55f))
                }
            }
        }

        // Top floating HUD (always upright!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(shape = CircleShape, color = Color(0xEBFFFFFF), shadowElevation = 4.dp) {
                IconButton(onClick = onExit, modifier = Modifier.testTag("smash_exit_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = ArcadeInk,
                    )
                }
            }

            if (mode == PlayMode.SOLO_LEVELS) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xEBFFFFFF),
                    shadowElevation = 4.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Lv $level",
                            style = MaterialTheme.typography.titleLarge,
                            color = ArcadeInk,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        // Balls left dots
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(maxOf(ballsLeft, 0)) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.radialGradient(
                                                listOf(Color.White, Color(0xFF7B8794), Color(0xFF2F3640)),
                                            ),
                                        )
                                        .border(1.dp, Color(0xFF2F3640), CircleShape),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "$p1Left left",
                            style = MaterialTheme.typography.labelLarge,
                            color = ArcadeCoral,
                        )
                    }
                }
            } else {
                // Live 1v1 / VS Bot scoreboard pill
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xEBFFFFFF),
                    shadowElevation = 4.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "P1: $p1Left",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isP1Turn) ArcadeCoral else Color(0xFF8C9BB0),
                        )
                        Text(
                            text = if (isP1Turn) "P1 TURN" else if (mode == PlayMode.SPLIT_1V1) "P2 TURN" else "BOT TURN",
                            style = MaterialTheme.typography.labelMedium,
                            color = ArcadeInk,
                        )
                        Text(
                            text = (if (mode == PlayMode.SPLIT_1V1) "P2: " else "BOT: ") + "$p2Left",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (!isP1Turn) ArcadeSky else Color(0xFF8C9BB0),
                        )
                    }
                }
            }

            Surface(shape = CircleShape, color = Color(0xEBFFFFFF), shadowElevation = 4.dp) {
                IconButton(
                    onClick = {
                        roundKey += 1
                        p1Score = 0
                        p2Score = 0
                        ballsLeft = baseLevel.balls
                        isP1Turn = true
                        outcome = SmashOutcome.PLAYING
                        resultRecorded = false
                        rewardUsed = false
                    },
                    modifier = Modifier.testTag("smash_restart_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Restart",
                        tint = ArcadeInk,
                    )
                }
            }
        }

        // Bottom subtle drag instruction
        if (canDrag && !isDragging && !ball.active) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xB3162238))
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "Pull back & release to smash! Avoid bombs!",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                )
            }
        }

        // Game Over / Win overlay
        if (outcome != SmashOutcome.PLAYING) {
            val isWin = outcome == SmashOutcome.SOLO_WIN || outcome == SmashOutcome.P1_WIN
            val headline = when (outcome) {
                SmashOutcome.SOLO_WIN -> "Level $level Smashed!"
                SmashOutcome.SOLO_LOSE_BALLS -> "Out of Balls!"
                SmashOutcome.SOLO_LOSE_BOMB -> "Boom! Hit a Hazard!"
                SmashOutcome.P1_WIN -> if (mode == PlayMode.SPLIT_1V1) "Player 1 Wins!" else "You Smashed the Bot!"
                SmashOutcome.P2_WIN -> if (mode == PlayMode.SPLIT_1V1) "Player 2 Wins!" else "${difficulty.label} Bot Wins!"
                SmashOutcome.PLAYING -> ""
            }
            RushResultOverlay(
                headline = headline,
                isWin = isWin,
                score = p1Score,
                stars = if (outcome == SmashOutcome.SOLO_WIN) earnedStars else 0,
                showNextLevel = outcome == SmashOutcome.SOLO_WIN && level < maxLevels,
                showRewardButton = outcome == SmashOutcome.SOLO_LOSE_BALLS && !rewardUsed,
                rewardLabel = "Watch Video (+1 Extra Ball)",
                onNextLevel = { onNextLevel(level + 1) },
                onRetry = {
                    rewardUsed = false
                    roundKey += 1
                    p1Score = 0
                    p2Score = 0
                    ballsLeft = baseLevel.balls
                    isP1Turn = true
                    outcome = SmashOutcome.PLAYING
                    resultRecorded = false
                },
                onWatchReward = {
                    onRequestExtraBall {
                        rewardUsed = true
                        ballsLeft = 1
                        outcome = SmashOutcome.PLAYING
                    }
                },
                onExit = onExit,
            )
        }
    }
}

private fun DrawScope.drawCloud(cx: Float, cy: Float, r: Float) {
    val c = Color.White.copy(alpha = 0.85f)
    drawCircle(c, radius = r * 0.52f, center = Offset(cx - r * 0.5f, cy + r * 0.1f))
    drawCircle(c, radius = r * 0.68f, center = Offset(cx, cy))
    drawCircle(c, radius = r * 0.48f, center = Offset(cx + r * 0.54f, cy + r * 0.12f))
}

private fun DrawScope.drawWoodenBeam(cx: Float, cy: Float, w: Float, h: Float) {
    // Drop shadow
    drawRoundRect(
        color = Color(0x33000000),
        topLeft = Offset(cx - w / 2f + 4f, cy - h / 2f + 8f),
        size = Size(w, h),
        cornerRadius = CornerRadius(h * 0.3f),
    )
    // Main plank
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(WoodLight, WoodMid, WoodDark),
            startY = cy - h / 2f,
            endY = cy + h / 2f,
        ),
        topLeft = Offset(cx - w / 2f, cy - h / 2f),
        size = Size(w, h),
        cornerRadius = CornerRadius(h * 0.3f),
    )
    // Top specular edge
    drawLine(
        color = Color.White.copy(alpha = 0.42f),
        start = Offset(cx - w * 0.45f, cy - h * 0.32f),
        end = Offset(cx + w * 0.45f, cy - h * 0.32f),
        strokeWidth = h * 0.14f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawGlossyBottle(cx: Float, bottomY: Float, w: Float, h: Float, tint: Color) {
    val path = Path().apply {
        moveTo(cx - w * 0.44f, bottomY)
        lineTo(cx - w * 0.44f, bottomY - h * 0.52f)
        cubicTo(cx - w * 0.44f, bottomY - h * 0.68f, cx - w * 0.20f, bottomY - h * 0.72f, cx - w * 0.20f, bottomY - h * 0.90f)
        lineTo(cx - w * 0.22f, bottomY - h)
        lineTo(cx + w * 0.22f, bottomY - h)
        lineTo(cx + w * 0.20f, bottomY - h * 0.90f)
        cubicTo(cx + w * 0.20f, bottomY - h * 0.72f, cx + w * 0.44f, bottomY - h * 0.68f, cx + w * 0.44f, bottomY - h * 0.52f)
        lineTo(cx + w * 0.44f, bottomY)
        close()
    }
    drawPath(
        path = path,
        brush = Brush.horizontalGradient(
            listOf(tint.copy(alpha = 0.95f), tint.copy(alpha = 0.72f), tint.copy(alpha = 0.96f)),
            startX = cx - w * 0.44f,
            endX = cx + w * 0.44f,
        ),
    )
    drawPath(path = path, color = Color.White.copy(alpha = 0.65f), style = Stroke(width = w * 0.05f))
    // Specular streak
    drawRoundRect(
        color = Color.White.copy(alpha = 0.62f),
        topLeft = Offset(cx - w * 0.30f, bottomY - h * 0.50f),
        size = Size(w * 0.12f, h * 0.38f),
        cornerRadius = CornerRadius(w * 0.06f),
    )
    // Bottle cap lip
    drawRoundRect(
        color = Color(0xFFFFD166),
        topLeft = Offset(cx - w * 0.24f, bottomY - h - h * 0.04f),
        size = Size(w * 0.48f, h * 0.08f),
        cornerRadius = CornerRadius(w * 0.04f),
    )
}

private fun DrawScope.drawWorldBomb(cx: Float, bottomY: Float, w: Float, h: Float) {
    val r = w * 0.50f
    val center = Offset(cx, bottomY - r)
    drawLine(Color(0xFF8D5524), Offset(cx, bottomY - h * 0.78f), Offset(cx + w * 0.26f, bottomY - h * 1.05f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
    drawCircle(Color(0xFFFFB703), radius = w * 0.14f, center = Offset(cx + w * 0.28f, bottomY - h * 1.06f))
    drawCircle(Color(0xFFEF233C), radius = w * 0.08f, center = Offset(cx + w * 0.28f, bottomY - h * 1.06f))
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF6C757D), Color(0xFF212529), Color(0xFF0A0C10)),
            center = Offset(cx - r * 0.3f, center.y - r * 0.35f),
            radius = r * 1.5f,
        ),
        radius = r,
        center = center,
    )
    drawCircle(Color(0xFFEF233C), radius = r * 0.24f, center = center, style = Stroke(width = w * 0.07f))
    drawOval(
        color = Color.White.copy(alpha = 0.42f),
        topLeft = Offset(cx - r * 0.55f, center.y - r * 0.58f),
        size = Size(r * 0.4f, r * 0.28f),
    )
}

private fun DrawScope.drawDangerCan(cx: Float, bottomY: Float, w: Float, h: Float) {
    val top = bottomY - h
    drawRoundRect(
        brush = Brush.horizontalGradient(
            listOf(Color(0xFFB5172E), Color(0xFFFF4D6D), Color(0xFFA4133C)),
            startX = cx - w / 2f,
            endX = cx + w / 2f,
        ),
        topLeft = Offset(cx - w / 2f, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(w * 0.14f),
    )
    // Yellow hazard band
    drawRect(
        color = ArcadeGold,
        topLeft = Offset(cx - w / 2f, top + h * 0.36f),
        size = Size(w, h * 0.26f),
    )
    // Danger X
    val midY = top + h * 0.49f
    drawLine(ArcadeInk, Offset(cx - w * 0.18f, midY - w * 0.18f), Offset(cx + w * 0.18f, midY + w * 0.18f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
    drawLine(ArcadeInk, Offset(cx + w * 0.18f, midY - w * 0.18f), Offset(cx - w * 0.18f, midY + w * 0.18f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
    // Silver rims
    drawRoundRect(Color(0xFFE5EAF0), Offset(cx - w * 0.52f, top), Size(w * 1.04f, h * 0.10f), CornerRadius(w * 0.05f))
    drawRoundRect(Color(0xFFCED6E0), Offset(cx - w * 0.52f, bottomY - h * 0.08f), Size(w * 1.04f, h * 0.08f), CornerRadius(w * 0.04f))
}

private fun DrawScope.drawSlingshotWood(sx: Float, sy: Float, s: Float) {
    // Trunk
    drawLine(WoodDark, Offset(sx, sy + 185f * s), Offset(sx, sy + 56f * s), strokeWidth = 30f * s, cap = StrokeCap.Round)
    // Left arm
    drawLine(WoodMid, Offset(sx, sy + 64f * s), Offset(sx - 56f * s, sy - 14f * s), strokeWidth = 24f * s, cap = StrokeCap.Round)
    // Right arm
    drawLine(WoodMid, Offset(sx, sy + 64f * s), Offset(sx + 56f * s, sy - 14f * s), strokeWidth = 24f * s, cap = StrokeCap.Round)
    // Highlights
    drawLine(WoodLight, Offset(sx - 4f * s, sy + 56f * s), Offset(sx - 56f * s, sy - 14f * s), strokeWidth = 8f * s, cap = StrokeCap.Round)
    drawLine(WoodLight, Offset(sx + 4f * s, sy + 56f * s), Offset(sx + 56f * s, sy - 14f * s), strokeWidth = 8f * s, cap = StrokeCap.Round)
}

private fun DrawScope.drawSteelBall(cx: Float, cy: Float, r: Float) {
    drawCircle(Color(0x33000000), radius = r, center = Offset(cx + r * 0.15f, cy + r * 0.22f))
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White, Color(0xFFBCCCDC), Color(0xFF486581), Color(0xFF1E293B)),
            center = Offset(cx - r * 0.32f, cy - r * 0.34f),
            radius = r * 1.45f,
        ),
        radius = r,
        center = Offset(cx, cy),
    )
    drawCircle(Color.White.copy(alpha = 0.8f), radius = r * 0.26f, center = Offset(cx - r * 0.32f, cy - r * 0.34f))
}
