package com.doclite.app.ui.remote

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.doclite.app.remote.RemotePopupConfig
import com.doclite.app.ui.components.ExpressiveBlueprintGrid
import com.doclite.app.ui.components.ExpressiveHeroTile
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun RemotePopupDialog(
    popup: RemotePopupConfig,
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val cardScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.92f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "remoteScale"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "remoteAlpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "remoteHeroMotion")
    val floatPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "remotePhase"
    )

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val heroGradient = if (isDark) {
        listOf(Color(0xFF1A1940), Color(0xFF1E293B), Color(0xFF12322F))
    } else {
        listOf(Color(0xFFE0E7FF), Color(0xFFDBEAFE), Color(0xFFD1FAE5))
    }
    val heroInk = if (isDark) Color(0xFFC7D2FE) else Color(0xFF1E1B4B)
    val accent = if (isDark) Color(0xFF818CF8) else Color(0xFF4F46E5)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .scale(cardScale)
                .alpha(cardAlpha),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .background(Brush.linearGradient(heroGradient))
                        .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                ) {
                    ExpressiveBlueprintGrid(lineColor = heroInk.copy(alpha = 0.08f))

                    val dy = sin(floatPhase.toDouble()).toFloat() * 4f
                    ExpressiveHeroTile(
                        icon = Icons.Default.AutoAwesome,
                        bgColor = Color(0xFF6366F1),
                        iconTint = Color.White,
                        size = 50.dp,
                        shape = RoundedCornerShape(16.dp),
                        rotation = -8f,
                        useScallopBadge = true,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = (22 + dy).dp, end = 24.dp)
                    )

                    ExpressiveHeroTile(
                        icon = Icons.Default.Campaign,
                        bgColor = Color(0xFF10B981),
                        iconTint = Color.White,
                        size = 58.dp,
                        shape = CircleShape,
                        rotation = 6f,
                        useScallopBadge = false,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(bottom = (20 - dy).dp, end = 52.dp)
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = accent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = popup.badge.ifBlank { "ANNOUNCEMENT" },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = heroInk,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        Column(modifier = Modifier.fillMaxWidth(0.72f)) {
                            Text(
                                text = popup.title,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = 28.sp,
                                color = heroInk
                            )
                            if (popup.subtitle.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = popup.subtitle,
                                    fontSize = 13.sp,
                                    color = heroInk.copy(alpha = 0.78f)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (popup.message.isNotBlank()) {
                        Text(
                            text = popup.message,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    popup.bulletPoints.forEach { bullet ->
                        Row(verticalAlignment = Alignment.Top) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 7.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = bullet,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 18.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (popup.actionUrl.isNotBlank() && popup.actionButtonText.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                try {
                                    uriHandler.openUri(popup.actionUrl)
                                } catch (_: Throwable) {
                                }
                                onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(popup.actionButtonText)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent)
                    ) {
                        Text(popup.primaryButtonText.ifBlank { "Got it" })
                    }
                }
            }
        }
    }
}
