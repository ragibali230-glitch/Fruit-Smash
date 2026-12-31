package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.BotDifficulty
import com.example.game.GameId
import com.example.game.GameProgress
import com.example.game.PlayMode
import com.example.ui.theme.ArcadeCanvasBottom
import com.example.ui.theme.ArcadeCanvasTop
import com.example.ui.theme.ArcadeCoral
import com.example.ui.theme.ArcadeGold
import com.example.ui.theme.ArcadeInk
import com.example.ui.theme.ArcadeInkMuted
import com.example.ui.theme.ArcadeMint
import com.example.ui.theme.ArcadeSky

@Composable
fun ModeSelectScreen(
    game: GameId,
    progress: GameProgress,
    onBack: () -> Unit,
    onStartMode: (PlayMode, BotDifficulty, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    var showBotDifficulties by remember { mutableStateOf(false) }
    var selectedDifficulty by remember { mutableStateOf(BotDifficulty.MEDIUM) }
    var showLevelGrid by remember { mutableStateOf(false) }

    val isFruit = game == GameId.FRUIT_RUSH
    val bannerRes = if (isFruit) {
        R.drawable.img_fruit_rush_banner_1798680768045
    } else {
        R.drawable.img_bottle_smash_banner_1798680767942
    }
    val accent = if (isFruit) ArcadeMint else ArcadeCoral
    val previewPainter = if (LocalInspectionMode.current) painterResource(bannerRes) else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(ArcadeCanvasTop, ArcadeCanvasBottom)),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = 4.dp,
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("mode_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = ArcadeInk,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = game.title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = ArcadeInk,
                    )
                    Text(
                        text = "Choose your play mode",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ArcadeInkMuted,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = ArcadeGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${progress.highScore}",
                            style = MaterialTheme.typography.labelLarge,
                            color = ArcadeInk,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Compact hero strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(2.dp, Color.White, RoundedCornerShape(24.dp)),
            ) {
                AsyncImage(
                    model = bannerRes,
                    contentDescription = game.title,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Mode 1: 1v1 Split-Screen
            ModeActionCard(
                title = PlayMode.SPLIT_1V1.label,
                subtitle = if (isFruit) {
                    "P1 bottom, P2 top rotated 180° — simultaneous race!"
                } else {
                    "Face-to-face turns rotated 180° with live score bar!"
                },
                icon = Icons.Rounded.Groups,
                gradient = listOf(ArcadeCoral, Color(0xFFFF885B)),
                onClick = { onStartMode(PlayMode.SPLIT_1V1, selectedDifficulty, 1) },
                testTag = "mode_1v1_card",
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Mode 2: VS AI Bot (expands difficulty selector)
            ModeActionCard(
                title = PlayMode.VS_BOT.label,
                subtitle = "Selected: ${selectedDifficulty.label} AI — tap to pick difficulty",
                icon = Icons.Rounded.SmartToy,
                gradient = listOf(ArcadeSky, Color(0xFF47C1FF)),
                onClick = {
                    showBotDifficulties = !showBotDifficulties
                    if (showBotDifficulties) showLevelGrid = false
                },
                testTag = "mode_ai_card",
            )

            AnimatedVisibility(visible = showBotDifficulties) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    shadowElevation = 4.dp,
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Bot Difficulty",
                            style = MaterialTheme.typography.labelLarge,
                            color = ArcadeInk,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BotDifficulty.entries.forEach { diff ->
                                val active = diff == selectedDifficulty
                                val diffColor = Color(diff.accentHex)
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { selectedDifficulty = diff }
                                        .testTag("diff_${diff.name.lowercase()}"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (active) diffColor else Color(0xFFF2F6FC),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = diff.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (active) Color.White else ArcadeInk,
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { onStartMode(PlayMode.VS_BOT, selectedDifficulty, 1) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("start_vs_bot_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ArcadeSky),
                        ) {
                            Text(
                                text = "Start vs ${selectedDifficulty.label} Bot",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Mode 3: Solo Levels (expands level picker grid)
            ModeActionCard(
                title = PlayMode.SOLO_LEVELS.label,
                subtitle = "Unlocked Level ${progress.highestLevel} of ${game.maxLevels}",
                icon = Icons.Rounded.Stars,
                gradient = listOf(ArcadeMint, Color(0xFF34DFAA)),
                onClick = {
                    showLevelGrid = !showLevelGrid
                    if (showLevelGrid) showBotDifficulties = false
                },
                testTag = "mode_solo_card",
            )

            AnimatedVisibility(visible = showLevelGrid) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.White,
                    shadowElevation = 4.dp,
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Select Level",
                            style = MaterialTheme.typography.labelLarge,
                            color = ArcadeInk,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        val levels = (1..game.maxLevels).chunked(4)
                        levels.forEach { rowLevels ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowLevels.forEach { lvl ->
                                    val unlocked = lvl <= progress.highestLevel
                                    val stars = progress.starsByLevel[lvl] ?: 0
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable(enabled = unlocked) {
                                                onStartMode(PlayMode.SOLO_LEVELS, selectedDifficulty, lvl)
                                            }
                                            .testTag("level_tile_$lvl"),
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (unlocked) {
                                            if (stars > 0) accent.copy(alpha = 0.14f) else Color(0xFFF3F8FF)
                                        } else {
                                            Color(0xFFECEFF4)
                                        },
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .border(
                                                    width = if (lvl == progress.highestLevel) 2.dp else 1.dp,
                                                    color = if (lvl == progress.highestLevel) accent else Color.Transparent,
                                                    shape = RoundedCornerShape(16.dp),
                                                ),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            if (unlocked) {
                                                Text(
                                                    text = "$lvl",
                                                    style = MaterialTheme.typography.headlineMedium,
                                                    color = ArcadeInk,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                                    repeat(3) { i ->
                                                        Icon(
                                                            imageVector = Icons.Rounded.Star,
                                                            contentDescription = null,
                                                            tint = if (i < stars) ArcadeGold else Color(0xFFD0DCEB),
                                                            modifier = Modifier.size(12.dp),
                                                        )
                                                    }
                                                }
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.Lock,
                                                    contentDescription = "Locked",
                                                    tint = Color(0xFF9AA8BD),
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun ModeActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradient: List<Color>,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(24.dp), ambientColor = gradient.first().copy(alpha = 0.25f))
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White)
            .border(1.5.dp, Color.White, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(16.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(gradient)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = ArcadeInk,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = ArcadeInkMuted,
            )
        }
    }
}
