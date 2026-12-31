package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.ArcadeCoral
import com.example.ui.theme.ArcadeGold
import com.example.ui.theme.ArcadeInk
import com.example.ui.theme.ArcadeInkMuted
import com.example.ui.theme.ArcadeMint
import com.example.ui.theme.ArcadeSky
import kotlinx.coroutines.delay

/**
 * Balanced thin bottom banner strip (max 44.dp height), clearly labeled as a test preview hook.
 */
@Composable
fun AdBannerStrip(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .height(40.dp)
            .testTag("ad_banner_strip"),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF0F5FC),
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFFD9E6F5), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(ArcadeGold)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
                Text(
                    text = "AD",
                    style = MaterialTheme.typography.labelSmall,
                    color = ArcadeInk,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Campaign,
                contentDescription = null,
                tint = ArcadeInkMuted,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.ad_banner_label),
                style = MaterialTheme.typography.labelMedium,
                color = ArcadeInkMuted,
                maxLines = 1,
            )
        }
    }
}

/**
 * Interstitial preview modal triggered strictly once every 5 completed matches/levels.
 */
@Composable
fun InterstitialAdModal(
    matchesCompleted: Int,
    onDismiss: () -> Unit,
) {
    var secondsLeft by remember { mutableIntStateOf(3) }
    val progress by animateFloatAsState(
        targetValue = (3 - secondsLeft) / 3f,
        animationSpec = tween(durationMillis = 800, easing = LinearEasing),
        label = "interstitial_progress",
    )

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        }
    }

    Dialog(
        onDismissRequest = { if (secondsLeft == 0) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("interstitial_ad_modal"),
            shape = RoundedCornerShape(28.dp),
            color = Color.White,
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(ArcadeSky, ArcadeMint)),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(34.dp),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Interstitial Preview",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ArcadeInk,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Shown every 5 completed matches (#$matchesCompleted). Active gameplay is never interrupted.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ArcadeInkMuted,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(18.dp))
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = ArcadeSky,
                    trackColor = Color(0xFFE3EEF9),
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onDismiss,
                    enabled = secondsLeft == 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("interstitial_close_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ArcadeCoral),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (secondsLeft > 0) "Close in ${secondsLeft}s" else "Continue Playing",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

/**
 * Optional Rewarded Video test preview modal triggered from Game Over screens.
 */
@Composable
fun RewardedAdModal(
    rewardLabel: String,
    onRewardEarned: () -> Unit,
    onCancel: () -> Unit,
) {
    var secondsLeft by remember { mutableIntStateOf(3) }
    val progress by animateFloatAsState(
        targetValue = (3 - secondsLeft) / 3f,
        animationSpec = tween(durationMillis = 850, easing = LinearEasing),
        label = "rewarded_progress",
    )

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        }
    }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rewarded_ad_modal"),
            shape = RoundedCornerShape(28.dp),
            color = Color.White,
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(ArcadeGold, ArcadeCoral)),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircle,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(36.dp),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Rewarded Video Preview",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ArcadeInk,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (secondsLeft > 0) {
                        "Playing short preview... reward unlocks in ${secondsLeft}s"
                    } else {
                        "Reward ready: $rewardLabel"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = ArcadeInkMuted,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(18.dp))
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = ArcadeMint,
                    trackColor = Color(0xFFE3EEF9),
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onRewardEarned,
                    enabled = secondsLeft == 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("rewarded_claim_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ArcadeMint),
                ) {
                    Text(
                        text = if (secondsLeft > 0) "Watching..." else "Claim $rewardLabel",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
