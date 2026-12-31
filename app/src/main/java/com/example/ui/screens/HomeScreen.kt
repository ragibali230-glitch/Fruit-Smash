package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.AppState
import com.example.game.GameId
import com.example.game.GameProgress
import com.example.ui.theme.ArcadeCanvasBottom
import com.example.ui.theme.ArcadeCanvasTop
import com.example.ui.theme.ArcadeCoral
import com.example.ui.theme.ArcadeGold
import com.example.ui.theme.ArcadeInk
import com.example.ui.theme.ArcadeInkMuted
import com.example.ui.theme.ArcadeMint
import com.example.ui.theme.ArcadeSky

@Composable
fun HomeScreen(
    appState: AppState,
    onSelectGame: (GameId) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ArcadeCanvasTop, Color(0xFFF3F8FF), ArcadeCanvasBottom),
                ),
            ),
    ) {
        // Playful ambient sunlit bokeh backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color(0x28FFB703),
                radius = size.minDimension * 0.36f,
                center = Offset(size.width * 0.92f, size.height * 0.08f),
            )
            drawCircle(
                color = Color(0x2000C48C),
                radius = size.minDimension * 0.30f,
                center = Offset(size.width * 0.08f, size.height * 0.34f),
            )
            drawCircle(
                color = Color(0x1EFF5A36),
                radius = size.minDimension * 0.38f,
                center = Offset(size.width * 0.88f, size.height * 0.72f),
            )
            drawCircle(
                color = Color(0x220095FF),
                radius = size.minDimension * 0.24f,
                center = Offset(size.width * 0.14f, size.height * 0.88f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            // Top header bar: Title + compact Settings icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(listOf(ArcadeCoral, ArcadeGold)),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displayMedium,
                            color = ArcadeInk,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Pick a game  •  3 modes inside",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ArcadeInkMuted,
                        modifier = Modifier.padding(start = 48.dp),
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color(0xD9FFFFFF),
                    shadowElevation = 4.dp,
                    modifier = Modifier.border(1.dp, Color.White, CircleShape),
                ) {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            tint = ArcadeInk,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Game Card 1: Fruit Rush
            GameHeroCard(
                title = stringResource(R.string.game_fruit_rush),
                tagline = stringResource(R.string.fruit_rush_tagline),
                imageRes = R.drawable.img_fruit_rush_banner_1798680768045,
                imageContentDesc = stringResource(R.string.cd_fruit_rush_banner),
                accentColor = ArcadeMint,
                scrimColor = Color(0xCC065F46),
                progress = appState.fruitRush,
                onClick = { onSelectGame(GameId.FRUIT_RUSH) },
                testTag = "card_fruit_rush",
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Game Card 2: Bottle Smash
            GameHeroCard(
                title = stringResource(R.string.game_bottle_smash),
                tagline = stringResource(R.string.bottle_smash_tagline),
                imageRes = R.drawable.img_bottle_smash_banner_1798680767942,
                imageContentDesc = stringResource(R.string.cd_bottle_smash_banner),
                accentColor = ArcadeCoral,
                scrimColor = Color(0xCC0C4A6E),
                progress = appState.bottleSmash,
                onClick = { onSelectGame(GameId.BOTTLE_SMASH) },
                testTag = "card_bottle_smash",
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Compact mode preview pills row (non-cluttered)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickInfoChip(
                    label = "1v1 Split",
                    color = ArcadeCoral,
                    modifier = Modifier.weight(1f),
                )
                QuickInfoChip(
                    label = "VS AI Bot",
                    color = ArcadeSky,
                    modifier = Modifier.weight(1f),
                )
                QuickInfoChip(
                    label = "Solo Lvls",
                    color = ArcadeMint,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun GameHeroCard(
    title: String,
    tagline: String,
    imageRes: Int,
    imageContentDesc: String,
    accentColor: Color,
    scrimColor: Color,
    progress: GameProgress,
    onClick: () -> Unit,
    testTag: String,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "card_scale",
    )
    val previewPainter = if (LocalInspectionMode.current) painterResource(imageRes) else null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .aspectRatio(16f / 10f)
            .shadow(14.dp, RoundedCornerShape(30.dp), ambientColor = accentColor.copy(alpha = 0.35f), spotColor = accentColor.copy(alpha = 0.35f))
            .clip(RoundedCornerShape(30.dp))
            .border(2.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(30.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White),
                onClick = onClick,
            )
            .testTag(testTag),
    ) {
        AsyncImage(
            model = imageRes,
            contentDescription = imageContentDesc,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        // Left gradient scrim for crisp readable text
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to scrimColor.copy(alpha = 0.92f),
                        0.52f to scrimColor.copy(alpha = 0.56f),
                        0.82f to Color.Transparent,
                    ),
                ),
        )

        // Subtle top glossy highlight edge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.32f), Color.Transparent),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.66f)
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Level & best score badges
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatGlassPill(
                    text = "Lv ${progress.highestLevel}",
                    icon = Icons.Rounded.EmojiEvents,
                    iconTint = ArcadeGold,
                )
                if (progress.highScore > 0) {
                    StatGlassPill(
                        text = "${progress.highScore}",
                        icon = null,
                        iconTint = Color.White,
                    )
                }
            }

            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.displayMedium,
                    color = Color.White,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = tagline,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.92f),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    shadowElevation = 4.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "PLAY",
                            style = MaterialTheme.typography.labelLarge,
                            color = ArcadeInk,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatGlassPill(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    iconTint: Color,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.24f))
            .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
        )
    }
}

@Composable
private fun QuickInfoChip(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xD6FFFFFF))
            .border(1.dp, Color.White, RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = ArcadeInk,
            maxLines = 1,
        )
    }
}
