package com.example.game.fruitrush

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.BotDifficulty
import com.example.game.HapticManager
import com.example.game.PlayMode
import com.example.game.SoundManager
import com.example.ui.theme.ArcadeCoral
import com.example.ui.theme.ArcadeDanger
import com.example.ui.theme.ArcadeGold
import com.example.ui.theme.ArcadeInk
import com.example.ui.theme.ArcadeInkMuted
import com.example.ui.theme.ArcadeMint
import com.example.ui.theme.ArcadeSky
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class RushOutcome {
    PLAYING,
    P1_WIN,
    P2_WIN,
    SOLO_WIN,
    SOLO_LOSE,
}

@Composable
fun FruitRushScreen(
    mode: PlayMode,
    difficulty: BotDifficulty,
    level: Int,
    maxLevels: Int,
    soundManager: SoundManager,
    hapticManager: HapticManager,
    onMatchFinished: (won: Boolean, score: Int, stars: Int) -> Unit,
    onNextLevel: (Int) -> Unit,
    onRequestRewardedTime: (onReward: () -> Unit) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onExit)

    val scope = rememberCoroutineScope()
    val soloConfig = remember(level) { FruitRushGenerator.soloConfig(level) }

    var roundKey by remember { mutableIntStateOf(0) }
    var outcome by remember(roundKey) { mutableStateOf(RushOutcome.PLAYING) }
    var wave by remember(roundKey) { mutableIntStateOf(1) }
    val totalWaves = if (mode == PlayMode.SOLO_LEVELS && soloConfig.multiWave) 2 else 1

    // Player 1 board (also used in Solo)
    var p1Target by remember(roundKey) { mutableStateOf(FruitKind.BANANA) }
    var p1Tiles by remember(roundKey) { mutableStateOf<List<FruitTile>>(emptyList()) }
    var p1StunUntil by remember(roundKey) { mutableLongStateOf(0L) }
    var p1Combo by remember(roundKey) { mutableIntStateOf(0) }
    var p1Score by remember(roundKey) { mutableIntStateOf(0) }

    // Player 2 / AI board
    var p2Target by remember(roundKey) { mutableStateOf(FruitKind.BANANA) }
    var p2Tiles by remember(roundKey) { mutableStateOf<List<FruitTile>>(emptyList()) }
    var p2StunUntil by remember(roundKey) { mutableLongStateOf(0L) }

    // Solo timer & hearts
    var timeLeft by remember(roundKey) { mutableFloatStateOf(soloConfig.timeSeconds.toFloat()) }
    var hearts by remember(roundKey) { mutableIntStateOf(3) }
    var rewardUsed by remember(roundKey) { mutableStateOf(false) }
    var resultRecorded by remember(roundKey) { mutableStateOf(false) }
    var earnedStars by remember(roundKey) { mutableIntStateOf(0) }

    // Juice: screen shake + confetti particles + popups
    val shakeOffset = remember { Animatable(0f) }
    var particles by remember { mutableStateOf<List<SplashParticle>>(emptyList()) }
    var popupText by remember { mutableStateOf<String?>(null) }
    var popupKey by remember { mutableIntStateOf(0) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    fun loadBoardWave(nextWave: Int) {
        if (mode == PlayMode.SOLO_LEVELS) {
            val (t, board) = FruitRushGenerator.generateBoard(
                rows = soloConfig.rows,
                cols = soloConfig.cols,
                targetCount = soloConfig.targetCount,
                bombCount = soloConfig.bombCount,
                rottenCount = soloConfig.rottenCount,
                distinctFruits = soloConfig.distinctFruits,
                idOffset = roundKey * 1000 + nextWave * 100,
            )
            p1Target = t
            p1Tiles = board
        } else {
            // Same target & layout style for fair 1v1 / VS AI race!
            val (t, board1) = FruitRushGenerator.generateBoard(
                rows = 3,
                cols = 4,
                targetCount = 5,
                bombCount = 0,
                rottenCount = 0,
                distinctFruits = 5,
                idOffset = roundKey * 1000 + 10,
            )
            val (_, board2) = FruitRushGenerator.generateBoard(
                rows = 3,
                cols = 4,
                targetCount = 5,
                bombCount = 0,
                rottenCount = 0,
                distinctFruits = 5,
                forcedTarget = t,
                idOffset = roundKey * 1000 + 200,
            )
            p1Target = t
            p1Tiles = board1
            p2Target = t
            p2Tiles = board2
        }
    }

    LaunchedEffect(roundKey) {
        loadBoardWave(1)
    }

    // Clock ticker for stun timers, solo countdown, and particles
    LaunchedEffect(outcome) {
        var lastNanos = 0L
        while (true) {
            val frameNanos = withFrameNanos { it }
            if (lastNanos == 0L) {
                lastNanos = frameNanos
                continue
            }
            val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceAtMost(0.05f)
            lastNanos = frameNanos
            nowMs = System.currentTimeMillis()

            if (mode == PlayMode.SOLO_LEVELS && outcome == RushOutcome.PLAYING) {
                timeLeft = (timeLeft - dt).coerceAtLeast(0f)
                if (timeLeft <= 0f) {
                    outcome = RushOutcome.SOLO_LOSE
                    soundManager.playLoseTone()
                    hapticManager.error()
                    if (!resultRecorded) {
                        resultRecorded = true
                        onMatchFinished(false, p1Score, 0)
                    }
                }
            }

            if (particles.isNotEmpty()) {
                particles = particles.mapNotNull { p ->
                    val newLife = p.life - dt * 0.9f
                    if (newLife <= 0f) null else p.copy(
                        x = p.x + p.vx * dt,
                        y = p.y + p.vy * dt,
                        vy = p.vy + 680f * dt,
                        life = newLife,
                    )
                }
            }
        }
    }

    fun triggerShake(intensity: Float = 14f) {
        scope.launch {
            shakeOffset.snapTo(intensity)
            shakeOffset.animateTo(-intensity * 0.7f, spring(stiffness = 1400f))
            shakeOffset.animateTo(intensity * 0.4f, spring(stiffness = 1400f))
            shakeOffset.animateTo(0f, spring(stiffness = 900f))
        }
    }

    fun handleTapTile(isP1: Boolean, tileId: Int) {
        if (outcome != RushOutcome.PLAYING) return
        val currentNow = System.currentTimeMillis()
        if (isP1 && currentNow < p1StunUntil) return
        if (!isP1 && currentNow < p2StunUntil) return

        val tiles = if (isP1) p1Tiles else p2Tiles
        val target = if (isP1) p1Target else p2Target
        val tile = tiles.find { it.id == tileId } ?: return
        if (tile.picked) return

        if (tile.kind == target) {
            soundManager.playFruitPop(if (isP1) p1Combo else 0)
            hapticManager.pop()
            val updated = tiles.map { if (it.id == tileId) it.copy(picked = true) else it }
            if (isP1) {
                p1Tiles = updated
                p1Combo += 1
                val pts = 100 + (p1Combo - 1) * 20
                p1Score += pts
                popupText = if (p1Combo >= 2) "+$pts x$p1Combo" else "+1"
                popupKey += 1
            } else {
                p2Tiles = updated
            }

            val remaining = updated.count { it.kind == target && !it.picked }
            if (remaining == 0) {
                if (mode == PlayMode.SOLO_LEVELS) {
                    if (wave < totalWaves) {
                        wave += 1
                        loadBoardWave(wave)
                        soundManager.playWinFanfare()
                    } else {
                        val timeBonus = (timeLeft * 50f).roundToInt()
                        val finalScore = p1Score + timeBonus
                        p1Score = finalScore
                        val ratio = timeLeft / soloConfig.timeSeconds.toFloat()
                        earnedStars = when {
                            hearts == 3 && ratio >= 0.35f -> 3
                            hearts >= 2 -> 2
                            else -> 1
                        }
                        outcome = RushOutcome.SOLO_WIN
                        soundManager.playWinFanfare()
                        hapticManager.win()
                        particles = FruitRushGenerator.spawnConfetti(540f, 920f, 44, startId = popupKey * 100)
                        if (!resultRecorded) {
                            resultRecorded = true
                            onMatchFinished(true, finalScore, earnedStars)
                        }
                    }
                } else {
                    outcome = if (isP1) RushOutcome.P1_WIN else RushOutcome.P2_WIN
                    soundManager.playWinFanfare()
                    hapticManager.win()
                    particles = FruitRushGenerator.spawnConfetti(
                        originX = 540f,
                        originY = if (isP1) 1280f else 480f,
                        count = 40,
                        startId = popupKey * 100,
                    )
                    if (!resultRecorded) {
                        resultRecorded = true
                        onMatchFinished(isP1, p1Score, 0)
                    }
                }
            }
        } else if (mode == PlayMode.SOLO_LEVELS && (tile.kind == FruitKind.BOMB || tile.kind == FruitKind.ROTTEN)) {
            soundManager.playExplosion()
            hapticManager.explosion()
            triggerShake(26f)
            p1Combo = 0
            hearts = (hearts - 1).coerceAtLeast(0)
            p1Tiles = p1Tiles.map {
                if (it.id == tileId) it.copy(picked = true, wrongFlashUntil = currentNow + 600L) else it
            }
            if (hearts == 0) {
                outcome = RushOutcome.SOLO_LOSE
                soundManager.playLoseTone()
                if (!resultRecorded) {
                    resultRecorded = true
                    onMatchFinished(false, p1Score, 0)
                }
            }
        } else {
            soundManager.playWrongBuzzer()
            hapticManager.error()
            triggerShake(14f)
            val stunEnd = currentNow + 750L
            val updated = tiles.map {
                if (it.id == tileId) it.copy(wrongFlashUntil = stunEnd) else it
            }
            if (isP1) {
                p1Combo = 0
                p1StunUntil = stunEnd
                p1Tiles = updated
            } else {
                p2StunUntil = stunEnd
                p2Tiles = updated
            }
        }
    }

    // Smart AI Bot loop for VS_BOT mode
    LaunchedEffect(mode, difficulty, roundKey, outcome) {
        if (mode != PlayMode.VS_BOT || outcome != RushOutcome.PLAYING) return@LaunchedEffect
        delay(850L)
        while (outcome == RushOutcome.PLAYING) {
            val waitMs = when (difficulty) {
                BotDifficulty.EASY -> Random.nextLong(1150L, 1650L)
                BotDifficulty.MEDIUM -> Random.nextLong(700L, 1050L)
                BotDifficulty.HARD -> Random.nextLong(420L, 660L)
            }
            delay(waitMs)
            if (outcome != RushOutcome.PLAYING) break
            if (System.currentTimeMillis() < p2StunUntil) continue

            val mistakeChance = when (difficulty) {
                BotDifficulty.EASY -> 0.18f
                BotDifficulty.MEDIUM -> 0.08f
                BotDifficulty.HARD -> 0.02f
            }
            val unpickedTargets = p2Tiles.filter { it.kind == p2Target && !it.picked }
            val unpickedWrong = p2Tiles.filter { it.kind != p2Target && !it.picked }
            val pickWrong = Random.nextFloat() < mistakeChance && unpickedWrong.isNotEmpty()
            val chosen = if (pickWrong) unpickedWrong.random() else unpickedTargets.randomOrNull()
            if (chosen != null) {
                handleTapTile(isP1 = false, tileId = chosen.id)
            }
        }
    }

    val p1Remaining = p1Tiles.count { it.kind == p1Target && !it.picked }
    val p2Remaining = p2Tiles.count { it.kind == p2Target && !it.picked }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFFE6FFF7), Color(0xFFF3FAFF))),
            )
            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
    ) {
        if (mode == PlayMode.SOLO_LEVELS) {
            SoloFruitRushLayout(
                level = level,
                wave = wave,
                totalWaves = totalWaves,
                target = p1Target,
                remaining = p1Remaining,
                tiles = p1Tiles,
                cols = soloConfig.cols,
                timeLeft = timeLeft,
                maxTime = soloConfig.timeSeconds.toFloat(),
                hearts = hearts,
                score = p1Score,
                stunned = nowMs < p1StunUntil,
                nowMs = nowMs,
                popupText = popupText,
                popupKey = popupKey,
                onTapTile = { handleTapTile(true, it) },
                onBack = onExit,
            )
        } else {
            // 1v1 Split-Screen or VS AI Bot
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                // Top Player (P2 rotated 180° in 1v1, or AI Bot right-side-up)
                PlayerRushPanel(
                    label = if (mode == PlayMode.SPLIT_1V1) "PLAYER 2" else "${difficulty.label.uppercase()} BOT",
                    target = p2Target,
                    remaining = p2Remaining,
                    totalTarget = 5,
                    tiles = p2Tiles,
                    cols = 4,
                    stunned = nowMs < p2StunUntil,
                    nowMs = nowMs,
                    accent = ArcadeSky,
                    interactive = mode == PlayMode.SPLIT_1V1,
                    onTapTile = { handleTapTile(false, it) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .graphicsLayer {
                            if (mode == PlayMode.SPLIT_1V1) rotationZ = 180f
                        },
                )

                // Thin center divider bar with Exit button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFBBD6EB), thickness = 2.dp)
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 4.dp,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    ) {
                        IconButton(
                            onClick = onExit,
                            modifier = Modifier.testTag("rush_exit_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = ArcadeInk,
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFBBD6EB), thickness = 2.dp)
                }

                // Bottom Player (P1)
                PlayerRushPanel(
                    label = "PLAYER 1",
                    target = p1Target,
                    remaining = p1Remaining,
                    totalTarget = 5,
                    tiles = p1Tiles,
                    cols = 4,
                    stunned = nowMs < p1StunUntil,
                    nowMs = nowMs,
                    accent = ArcadeCoral,
                    interactive = true,
                    onTapTile = { handleTapTile(true, it) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }
        }

        // Confetti overlay canvas
        if (particles.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                particles.forEach { p ->
                    drawCircle(
                        color = p.color.copy(alpha = p.life.coerceIn(0f, 1f)),
                        radius = p.radius,
                        center = Offset(p.x, p.y),
                    )
                }
            }
        }

        // Game Over / Win Overlay
        if (outcome != RushOutcome.PLAYING) {
            val isWin = outcome == RushOutcome.SOLO_WIN || outcome == RushOutcome.P1_WIN
            val headline = when (outcome) {
                RushOutcome.P1_WIN -> if (mode == PlayMode.SPLIT_1V1) "Player 1 Wins!" else "You Beat the Bot!"
                RushOutcome.P2_WIN -> if (mode == PlayMode.SPLIT_1V1) "Player 2 Wins!" else "${difficulty.label} Bot Wins!"
                RushOutcome.SOLO_WIN -> "Level $level Cleared!"
                RushOutcome.SOLO_LOSE -> if (hearts == 0) "Boom! Out of Hearts" else "Time's Up!"
                RushOutcome.PLAYING -> ""
            }
            RushResultOverlay(
                headline = headline,
                isWin = isWin,
                score = p1Score,
                stars = if (outcome == RushOutcome.SOLO_WIN) earnedStars else 0,
                showNextLevel = outcome == RushOutcome.SOLO_WIN && level < maxLevels,
                showRewardButton = outcome == RushOutcome.SOLO_LOSE && !rewardUsed,
                onNextLevel = { onNextLevel(level + 1) },
                onRetry = {
                    rewardUsed = false
                    roundKey += 1
                    wave = 1
                    hearts = 3
                    p1Score = 0
                    p1Combo = 0
                    timeLeft = soloConfig.timeSeconds.toFloat()
                    outcome = RushOutcome.PLAYING
                    resultRecorded = false
                },
                onWatchReward = {
                    onRequestRewardedTime {
                        rewardUsed = true
                        hearts = maxOf(hearts, 1)
                        timeLeft = maxOf(timeLeft, 8f)
                        outcome = RushOutcome.PLAYING
                    }
                },
                onExit = onExit,
            )
        }
    }
}

@Composable
private fun SoloFruitRushLayout(
    level: Int,
    wave: Int,
    totalWaves: Int,
    target: FruitKind,
    remaining: Int,
    tiles: List<FruitTile>,
    cols: Int,
    timeLeft: Float,
    maxTime: Float,
    hearts: Int,
    score: Int,
    stunned: Boolean,
    nowMs: Long,
    popupText: String?,
    popupKey: Int,
    onTapTile: (Int) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        // Header: Back, Level badge, Hearts, Score
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = CircleShape, color = Color.White, shadowElevation = 4.dp) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("rush_solo_back")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = ArcadeInk,
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Level $level" + if (totalWaves > 1) " • Wave $wave/$totalWaves" else "",
                    style = MaterialTheme.typography.titleLarge,
                    color = ArcadeInk,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(3) { idx ->
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = if (idx < hearts) ArcadeDanger else Color(0xFFD5DFEB),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                shadowElevation = 2.dp,
            ) {
                Text(
                    text = "$score",
                    style = MaterialTheme.typography.titleLarge,
                    color = ArcadeMint,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Timer Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = null,
                tint = if (timeLeft < 5f) ArcadeDanger else ArcadeInkMuted,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            LinearProgressIndicator(
                progress = { (timeLeft / maxTime).coerceIn(0f, 1f) },
                modifier = Modifier
                    .weight(1f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(6.dp)),
                color = if (timeLeft < 5f) ArcadeDanger else ArcadeMint,
                trackColor = Color(0xFFDDECF0),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${timeLeft.roundToInt()}s",
                style = MaterialTheme.typography.labelLarge,
                color = if (timeLeft < 5f) ArcadeDanger else ArcadeInk,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Target Callout Banner
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = Color.White,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(2.dp, if (stunned) ArcadeDanger else ArcadeMint, RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = if (stunned) "STUNNED!" else "PICK ONLY",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (stunned) ArcadeDanger else ArcadeInk,
                )
                Spacer(modifier = Modifier.width(10.dp))
                FruitIconCanvas(kind = target, modifier = Modifier.size(40.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = target.displayName,
                    style = MaterialTheme.typography.titleLarge,
                    color = ArcadeCoral,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(ArcadeMint.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "$remaining left",
                        style = MaterialTheme.typography.labelLarge,
                        color = ArcadeMint,
                    )
                }
            }
        }

        if (popupText != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.runtime.key(popupKey) {
                    val scale by animateFloatAsState(1f, spring(dampingRatio = 0.5f), label = "pop")
                    Text(
                        text = popupText,
                        style = MaterialTheme.typography.labelLarge,
                        color = ArcadeCoral,
                        modifier = Modifier.scale(scale),
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Fruit Grid
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            FruitGrid(
                tiles = tiles,
                cols = cols,
                nowMs = nowMs,
                interactive = true,
                onTapTile = onTapTile,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun PlayerRushPanel(
    label: String,
    target: FruitKind,
    remaining: Int,
    totalTarget: Int,
    tiles: List<FruitTile>,
    cols: Int,
    stunned: Boolean,
    nowMs: Long,
    accent: Color,
    interactive: Boolean,
    onTapTile: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = if (stunned) Color(0xFFFFECEE) else Color(0xEBFFFFFF),
        shadowElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = 2.dp,
                    color = if (stunned) ArcadeDanger else accent.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(24.dp),
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (stunned) "STUN!" else "PICK",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (stunned) ArcadeDanger else ArcadeInk,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    FruitIconCanvas(kind = target, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "$remaining/$totalTarget",
                        style = MaterialTheme.typography.labelLarge,
                        color = ArcadeInk,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                FruitGrid(
                    tiles = tiles,
                    cols = cols,
                    nowMs = nowMs,
                    interactive = interactive,
                    onTapTile = onTapTile,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun FruitGrid(
    tiles: List<FruitTile>,
    cols: Int,
    nowMs: Long,
    interactive: Boolean,
    onTapTile: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tiles.chunked(cols).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { tile ->
                    val scale by animateFloatAsState(
                        targetValue = if (tile.picked) 0.15f else 1f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 450f),
                        label = "fruit_scale",
                    )
                    val flashRed = nowMs < tile.wrongFlashUntil
                    val isHazard = tile.kind == FruitKind.BOMB || tile.kind == FruitKind.ROTTEN
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                when {
                                    flashRed -> Color(0xFFFFCDD2)
                                    tile.picked -> Color(0x33D7E6F5)
                                    isHazard -> Color(0xFFFFF3E0)
                                    else -> Color(0xFFF6FAFF)
                                },
                            )
                            .border(
                                width = if (flashRed) 2.dp else 1.dp,
                                color = when {
                                    flashRed -> ArcadeDanger
                                    tile.picked -> Color.Transparent
                                    isHazard -> Color(0xFFFFB4A2)
                                    else -> Color(0xFFDDE9F7)
                                },
                                shape = RoundedCornerShape(18.dp),
                            )
                            .clickable(
                                enabled = interactive && !tile.picked,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = androidx.compose.material3.ripple(color = tile.kind.splashColor),
                                onClick = { onTapTile(tile.id) },
                            )
                            .padding(6.dp)
                            .testTag("fruit_tile_${tile.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        FruitIconCanvas(
                            kind = tile.kind,
                            modifier = Modifier
                                .fillMaxSize()
                                .scale(scale)
                                .alpha(if (tile.picked) 0f else 1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RushResultOverlay(
    headline: String,
    isWin: Boolean,
    score: Int,
    stars: Int,
    showNextLevel: Boolean,
    showRewardButton: Boolean,
    rewardLabel: String = "Watch Video (+8s Time)",
    onNextLevel: () -> Unit,
    onRetry: () -> Unit,
    onWatchReward: () -> Unit,
    onExit: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x990D1B2A)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth()
                .testTag("game_result_overlay"),
            shape = RoundedCornerShape(30.dp),
            color = Color.White,
            shadowElevation = 16.dp,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.headlineLarge,
                    color = if (isWin) ArcadeMint else ArcadeDanger,
                    textAlign = TextAlign.Center,
                )
                if (stars > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(3) { i ->
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = if (i < stars) ArcadeGold else Color(0xFFD5E1EE),
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                }
                if (score > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Score: $score",
                        style = MaterialTheme.typography.titleLarge,
                        color = ArcadeInk,
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))

                if (showNextLevel) {
                    Button(
                        onClick = onNextLevel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("result_next_level_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ArcadeMint),
                    ) {
                        Text("Next Level", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                if (showRewardButton) {
                    Button(
                        onClick = onWatchReward,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("result_reward_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ArcadeGold),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayCircle,
                            contentDescription = null,
                            tint = ArcadeInk,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = rewardLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = ArcadeInk,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Button(
                    onClick = onRetry,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("result_retry_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ArcadeCoral),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play Again", style = MaterialTheme.typography.labelLarge)
                }

                Spacer(modifier = Modifier.height(6.dp))
                TextButton(
                    onClick = onExit,
                    modifier = Modifier.testTag("result_exit_button"),
                ) {
                    Text("Back to Modes", color = ArcadeInkMuted, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
