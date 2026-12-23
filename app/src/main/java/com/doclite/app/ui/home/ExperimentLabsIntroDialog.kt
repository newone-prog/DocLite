package com.doclite.app.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.ViewAgenda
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.doclite.app.ui.components.ExpressiveBlueprintGrid
import com.doclite.app.ui.components.ExpressiveHeroTile
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ExperimentLabsIntroDialog(
    onDismiss: () -> Unit,
    onManageLabs: () -> Unit
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val cardScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.92f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "cardScale"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "cardAlpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "labsHeroMotion")
    val floatPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "floatPhase"
    )
    val slowRotate by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slowRotate"
    )

    val isDark = isSystemInDarkTheme()
    val heroGradient = if (isDark) {
        listOf(Color(0xFF0E2921), Color(0xFF12372C), Color(0xFF14313D))
    } else {
        listOf(Color(0xFFD8FBE1), Color(0xFFC5F6D6), Color(0xFFD5F0FF))
    }
    val heroTitleColor = if (isDark) Color(0xFFB7F7CE) else Color(0xFF0B5D3B)
    val heroSubColor = if (isDark) Color(0xFFA7D9BD) else Color(0xFF1F6649)
    val gridLineColor = if (isDark) Color.White.copy(alpha = 0.06f) else Color(0xFF0B5D3B).copy(alpha = 0.08f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 680.dp)
                .scale(cardScale)
                .alpha(cardAlpha),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 18.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // 1. Material 3 Expressive Hero Header (inspired by Adaptive Icons showcase)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                        .background(Brush.linearGradient(heroGradient))
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                ) {
                    // Subtle architectural blueprint grid
                    ExpressiveBlueprintGrid(lineColor = gridLineColor)

                    // Right-side floating M3 Expressive shape tiles
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 10.dp)
                            .width(166.dp)
                            .height(176.dp)
                    ) {
                        val dy1 = sin(floatPhase.toDouble()).toFloat() * 4f
                        val dy2 = sin((floatPhase + 1.4f).toDouble()).toFloat() * 4f
                        val dy3 = sin((floatPhase + 2.8f).toDouble()).toFloat() * 4f

                        ExpressiveHeroTile(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = 6.dp, y = (10f + dy1).dp),
                            size = 54.dp,
                            bgColor = Color(0xFF4F8DF5),
                            shape = CircleShape,
                            icon = Icons.Default.ViewAgenda,
                            iconTint = Color.White,
                            rotation = -6f + sin(floatPhase.toDouble()).toFloat() * 4f,
                            useScallopBadge = true
                        )

                        ExpressiveHeroTile(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-6).dp, y = (4f + dy2).dp),
                            size = 50.dp,
                            bgColor = Color(0xFFF6A7B8),
                            shape = RoundedCornerShape(16.dp),
                            icon = Icons.Default.AutoAwesome,
                            iconTint = Color(0xFF3E1822),
                            rotation = 8f + cos(floatPhase.toDouble()).toFloat() * 4f,
                            useScallopBadge = false
                        )

                        ExpressiveHeroTile(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .offset(x = 2.dp, y = (6f + dy3).dp),
                            size = 62.dp,
                            bgColor = Color(0xFF34A853),
                            shape = RoundedCornerShape(18.dp),
                            icon = Icons.Default.Science,
                            iconTint = Color.White,
                            rotation = (sin((floatPhase * 0.5f).toDouble()) * 6f).toFloat(),
                            useScallopBadge = true
                        )

                        ExpressiveHeroTile(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .offset(x = 12.dp, y = (-8f + dy2).dp),
                            size = 48.dp,
                            bgColor = Color(0xFFFFCF8B),
                            shape = CircleShape,
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            iconTint = Color(0xFF3E2700),
                            rotation = -8f,
                            useScallopBadge = false
                        )

                        ExpressiveHeroTile(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = (-8).dp, y = (-6f + dy1).dp),
                            size = 52.dp,
                            bgColor = Color(0xFFA7DDFC),
                            shape = RoundedCornerShape(16.dp),
                            icon = Icons.Default.HealthAndSafety,
                            iconTint = Color(0xFF0A324B),
                            rotation = 5f + (slowRotate * 0.02f % 8f),
                            useScallopBadge = true
                        )
                    }

                    // Left-side editorial hero typography
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 20.dp, top = 16.dp, bottom = 16.dp, end = 174.dp)
                            .fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = heroTitleColor.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Science,
                                    contentDescription = null,
                                    tint = heroTitleColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                val introCtx = androidx.compose.ui.platform.LocalContext.current
                                Text(
                                    text = "v${com.doclite.app.ota.AppVersionHelper.getVersionName(introCtx)} • LABS",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = heroTitleColor
                                )
                            }
                        }

                        Column {
                            Text(
                                text = "Experiment\nLabs",
                                fontSize = 27.sp,
                                lineHeight = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = heroTitleColor
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Next-gen offline tools, ready to explore.",
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                color = heroSubColor
                            )
                        }
                    }
                }

                // 2. Scrollable Editorial Overview + How-To-Use Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Overview + Mini Dynamic Palette/Preview Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Overview",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "All 3 experimental features run 100% locally with zero internet access and minimal RAM.",
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Mini Material You style swatch/preview card
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.width(86.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf(
                                        Color(0xFF4F8DF5),
                                        Color(0xFF34A853),
                                        Color(0xFFFBBC05),
                                        Color(0xFFF6A7B8)
                                    ).forEach { dot ->
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(dot)
                                        )
                                    }
                                }
                                Text(
                                    text = "3 Active",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

                    Text(
                        text = "How To Use",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    LabStepCard(
                        stepNumber = "1",
                        icon = Icons.Default.ViewAgenda,
                        badgeBg = Color(0xFF4F8DF5),
                        badgeShape = RoundedCornerShape(12.dp),
                        title = "Dual Document Split-Screen",
                        summary = "Compare two documents side-by-side or stacked.",
                        howToUse = "Open any file and tap the Split-Screen icon in the top bar to load a second document."
                    )

                    LabStepCard(
                        stepNumber = "2",
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        badgeBg = Color(0xFF34A853),
                        badgeShape = CircleShape,
                        title = "Adaptive Reading Mode",
                        summary = "Distraction-free Word reader with custom typography.",
                        howToUse = "Open a .docx file and tap Reader (bottom-right) to pick Light, Sepia, or Dark themes and font size."
                    )

                    LabStepCard(
                        stepNumber = "3",
                        icon = Icons.Default.HealthAndSafety,
                        badgeBg = Color(0xFFFBBC05),
                        badgeShape = RoundedCornerShape(12.dp),
                        title = "Smart Document Recovery",
                        summary = "Repairs damaged ZIP/XML archives & rescues content.",
                        howToUse = "Open any corrupted or misnamed .docx, .xlsx, .pptx, or .pdf — recovery runs automatically."
                    )

                    Text(
                        text = "Tip: Toggle these anytime in Menu (⋮) → Experiment Labs.",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // 3. Bottom Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 16.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onManageLabs,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text("Manage Labs")
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0B5D3B),
                            contentColor = Color.White
                        )
                    ) {
                        Text("Got it", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LabStepCard(
    stepNumber: String,
    icon: ImageVector,
    badgeBg: Color,
    badgeShape: Shape,
    title: String,
    summary: String,
    howToUse: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(badgeShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$stepNumber.",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = badgeBg
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = summary,
                    fontSize = 12.5.sp,
                    lineHeight = 16.5.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = howToUse,
                    fontSize = 11.5.sp,
                    lineHeight = 15.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
