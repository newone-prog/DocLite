package com.doclite.app.ui.ota

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doclite.app.ota.OtaDownloadState
import com.doclite.app.ota.OtaNotificationHelper
import com.doclite.app.ui.components.ExpressiveBlueprintGrid
import com.doclite.app.ui.components.ExpressiveHeroTile
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun OtaUpdateFullScreen(
    otaState: OtaDownloadState,
    onStartDownload: () -> Unit,
    onInstall: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val infiniteTransition = rememberInfiniteTransition(label = "m3ExpressiveOta")

    val morphPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "morphPhase"
    )

    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    val slowFloatPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slowFloatPhase"
    )

    val scallopRotate by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scallopRotate"
    )

    val release = when (otaState) {
        is OtaDownloadState.UpdateAvailable -> otaState.release
        is OtaDownloadState.Downloading -> otaState.release
        is OtaDownloadState.ReadyToInstall -> otaState.release
        is OtaDownloadState.Error -> otaState.release
        OtaDownloadState.Idle -> null
    }

    val isDark = isSystemInDarkTheme()
    val fullBgGradient = when {
        otaState is OtaDownloadState.Error -> if (isDark) {
            listOf(Color(0xFF2B1218), Color(0xFF1F121D), Color(0xFF12131A))
        } else {
            listOf(Color(0xFFFFDFDD), Color(0xFFFFECEA), Color(0xFFFDF4F6))
        }
        otaState is OtaDownloadState.ReadyToInstall -> if (isDark) {
            listOf(Color(0xFF0B241D), Color(0xFF0E2B26), Color(0xFF0D1821))
        } else {
            listOf(Color(0xFFD5FAE0), Color(0xFFC4F5D8), Color(0xFFE4F7FF))
        }
        else -> if (isDark) {
            listOf(Color(0xFF0E2138), Color(0xFF122840), Color(0xFF131A2D))
        } else {
            listOf(Color(0xFFD5EBFF), Color(0xFFC9F6E2), Color(0xFFE5DEFF))
        }
    }

    val primaryInk = when {
        otaState is OtaDownloadState.Error -> if (isDark) Color(0xFFFFB4AB) else Color(0xFF8C1D18)
        otaState is OtaDownloadState.ReadyToInstall -> if (isDark) Color(0xFFB7F7CE) else Color(0xFF0B5D3B)
        else -> if (isDark) Color(0xFFC2DCFF) else Color(0xFF103B7A)
    }
    val secondaryInk = primaryInk.copy(alpha = 0.78f)
    val gridColor = if (isDark) Color.White.copy(alpha = 0.055f) else primaryInk.copy(alpha = 0.075f)

    val accentBlue = Color(0xFF4285F4)
    val accentGreen = Color(0xFF2E9E5B)
    val accentRed = Color(0xFFDC362E)
    val centerBg = when (otaState) {
        is OtaDownloadState.ReadyToInstall -> accentGreen
        is OtaDownloadState.Error -> accentRed
        else -> accentBlue
    }
    val centerIcon = when (otaState) {
        is OtaDownloadState.ReadyToInstall -> Icons.Default.CheckCircle
        is OtaDownloadState.Error -> Icons.Default.ErrorOutline
        is OtaDownloadState.Downloading -> Icons.Default.CloudDownload
        else -> Icons.Default.Download
    }

    val statusTitle = when (otaState) {
        is OtaDownloadState.UpdateAvailable -> "Update Available"
        is OtaDownloadState.Downloading -> "Downloading Update"
        is OtaDownloadState.ReadyToInstall -> "Ready to Install"
        is OtaDownloadState.Error -> "Download Paused"
        OtaDownloadState.Idle -> "Up to Date"
    }
    val statusSubtitle = when (otaState) {
        is OtaDownloadState.UpdateAvailable -> "A new signed DocLite release is ready."
        is OtaDownloadState.Downloading -> "Streaming signed APK package..."
        is OtaDownloadState.ReadyToInstall -> "Verification complete. Tap below to install."
        is OtaDownloadState.Error -> otaState.message
        OtaDownloadState.Idle -> "You're running the latest DocLite build."
    }

    // Unified single-canvas Material 3 Expressive screen
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(fullBgGradient))
    ) {
        // Full-page architectural blueprint grid
        ExpressiveBlueprintGrid(lineColor = gridColor)

        // Large ambient expressive radial glow behind centerpiece
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = 120.dp)
                .size(340.dp)
                .scale(0.94f + (morphPhase * 0.12f))
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            centerBg.copy(alpha = if (isDark) 0.24f else 0.18f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = primaryInk
                        )
                    }
                    Text(
                        text = "DocLite OTA",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = primaryInk
                    )
                }

                if (release != null) {
                    Surface(
                        shape = CircleShape,
                        color = primaryInk.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = "v${release.versionName} • SIGNED",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryInk,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.55f))

            // Material 3 Expressive Morphing Showcase Cluster (no old Google dots)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(272.dp),
                contentAlignment = Alignment.Center
            ) {
                val dy1 = sin(slowFloatPhase.toDouble()).toFloat() * 7f
                val dy2 = sin((slowFloatPhase + 1.4f).toDouble()).toFloat() * 7f
                val dy3 = sin((slowFloatPhase + 2.8f).toDouble()).toFloat() * 7f

                // Outer rotating Material 3 Expressive 10-lobe scalloped silhouette
                Canvas(modifier = Modifier.size(228.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val baseR = size.minDimension * 0.42f
                    val amp = size.minDimension * (0.04f + morphPhase * 0.025f)
                    val path = Path()
                    val steps = 120
                    for (i in 0..steps) {
                        val theta = (i.toFloat() / steps) * (2f * PI.toFloat())
                        val r = baseR + amp * cos(10f * theta)
                        val x = cx + r * cos(theta)
                        val y = cy + r * sin(theta)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    rotate(scallopRotate) {
                        drawPath(
                            path = path,
                            color = primaryInk.copy(alpha = if (isDark) 0.12f else 0.09f),
                            style = Fill
                        )
                        drawPath(
                            path = path,
                            color = primaryInk.copy(alpha = 0.22f),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }

                // Floating expressive shape tiles arranged in orbital balance
                ExpressiveHeroTile(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = 18.dp, y = (16f + dy1).dp),
                    size = 60.dp,
                    bgColor = Color(0xFF5E6AD2),
                    shape = CircleShape,
                    icon = Icons.Default.NewReleases,
                    iconTint = Color.White,
                    rotation = -8f + sin(slowFloatPhase.toDouble()).toFloat() * 5f,
                    useScallopBadge = true
                )

                ExpressiveHeroTile(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-18).dp, y = (12f + dy2).dp),
                    size = 56.dp,
                    bgColor = Color(0xFFF6A7B8),
                    shape = RoundedCornerShape(18.dp),
                    icon = Icons.Default.AutoAwesome,
                    iconTint = Color(0xFF3E1822),
                    rotation = 9f + cos(slowFloatPhase.toDouble()).toFloat() * 5f,
                    useScallopBadge = false
                )

                ExpressiveHeroTile(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = 6.dp, y = (8f + dy3).dp),
                    size = 46.dp,
                    bgColor = Color(0xFFA7DDFC),
                    shape = RoundedCornerShape(14.dp),
                    icon = Icons.Default.Verified,
                    iconTint = Color(0xFF0A324B),
                    rotation = -12f,
                    useScallopBadge = false
                )

                ExpressiveHeroTile(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset(x = (-6).dp, y = (-6f + dy1).dp),
                    size = 46.dp,
                    bgColor = Color(0xFFC5B4FF),
                    shape = CircleShape,
                    icon = Icons.Default.Science,
                    iconTint = Color(0xFF28185C),
                    rotation = 12f,
                    useScallopBadge = false
                )

                ExpressiveHeroTile(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = 24.dp, y = (-12f + dy2).dp),
                    size = 54.dp,
                    bgColor = Color(0xFFFFCF8B),
                    shape = CircleShape,
                    icon = Icons.Default.Build,
                    iconTint = Color(0xFF3E2700),
                    rotation = -6f,
                    useScallopBadge = false
                )

                ExpressiveHeroTile(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = (-22).dp, y = (-12f + dy3).dp),
                    size = 58.dp,
                    bgColor = Color(0xFFA8E6CF),
                    shape = RoundedCornerShape(18.dp),
                    icon = Icons.Default.HealthAndSafety,
                    iconTint = Color(0xFF0B462C),
                    rotation = 7f,
                    useScallopBadge = true
                )

                // Central Hero Status Tile
                val centerPulse = if (otaState is OtaDownloadState.Downloading || otaState is OtaDownloadState.UpdateAvailable) {
                    0.95f + (morphPhase * 0.10f)
                } else 1f

                ExpressiveHeroTile(
                    modifier = Modifier
                        .scale(centerPulse)
                        .offset(y = if (otaState is OtaDownloadState.Downloading) (dy2 * 0.45f).dp else 0.dp),
                    size = 104.dp,
                    bgColor = centerBg,
                    shape = RoundedCornerShape(30.dp),
                    icon = centerIcon,
                    iconTint = Color.White,
                    rotation = if (otaState is OtaDownloadState.Downloading) sin(wavePhase.toDouble()).toFloat() * 3f else 0f,
                    useScallopBadge = true
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Expressive Display Typography
            Text(
                text = if (release != null) "DocLite v${release.versionName}" else statusTitle,
                fontSize = 32.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.ExtraBold,
                color = primaryInk
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = statusSubtitle,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = if (otaState is OtaDownloadState.Error) accentRed else secondaryInk
            )

            Spacer(modifier = Modifier.weight(0.55f))

            // M3 Expressive Wavy Download Progress Card
            val totalBytes = when (otaState) {
                is OtaDownloadState.Downloading -> otaState.totalBytes
                is OtaDownloadState.UpdateAvailable -> otaState.release.apkSizeBytes
                is OtaDownloadState.ReadyToInstall -> otaState.release.apkSizeBytes
                else -> 0L
            }
            val downloadedBytes = when (otaState) {
                is OtaDownloadState.Downloading -> otaState.downloadedBytes
                is OtaDownloadState.ReadyToInstall -> totalBytes
                else -> 0L
            }
            val percent = when (otaState) {
                is OtaDownloadState.Downloading -> otaState.progressPercent
                is OtaDownloadState.ReadyToInstall -> 100
                else -> 0
            }

            val animatedProgress by animateFloatAsState(
                targetValue = (percent / 100f).coerceIn(0f, 1f),
                animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
                label = "progressAnim"
            )

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = primaryInk
                        )
                        Surface(
                            shape = CircleShape,
                            color = centerBg.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "$percent%",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = centerBg,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 3.dp)
                            )
                        }
                    }

                    ExpressiveWavyProgressBar(
                        progress = animatedProgress,
                        wavePhase = wavePhase,
                        isAnimatingWave = otaState is OtaDownloadState.Downloading,
                        activeColorStart = if (otaState is OtaDownloadState.ReadyToInstall) accentGreen else accentBlue,
                        activeColorEnd = accentGreen,
                        trackColor = primaryInk.copy(alpha = 0.14f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val sizeText = if (totalBytes > 0L) {
                            "${OtaNotificationHelper.formatBytes(downloadedBytes)} / ${OtaNotificationHelper.formatBytes(totalBytes)}"
                        } else {
                            OtaNotificationHelper.formatBytes(downloadedBytes)
                        }
                        Text(
                            text = sizeText,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = secondaryInk
                        )
                        Text(
                            text = if (otaState is OtaDownloadState.ReadyToInstall) "Verified" else "Zero-RAM OTA",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = secondaryInk
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // M3 Expressive Trust Pill Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                ExpressiveFeatureChip(
                    icon = Icons.Default.Lock,
                    label = "Local Install",
                    ink = primaryInk
                )
                ExpressiveFeatureChip(
                    icon = Icons.Default.Verified,
                    label = "Signed APK",
                    ink = primaryInk
                )
                ExpressiveFeatureChip(
                    icon = Icons.Default.AutoAwesome,
                    label = "Auto Cleanup",
                    ink = primaryInk
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Full-Width Pill-Shaped M3 Expressive Action Button
            when (otaState) {
                is OtaDownloadState.UpdateAvailable, is OtaDownloadState.Error -> {
                    Button(
                        onClick = onStartDownload,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = accentBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (otaState is OtaDownloadState.Error) "Retry Download" else "Download Update",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp
                        )
                    }
                }
                is OtaDownloadState.ReadyToInstall -> {
                    Button(
                        onClick = onInstall,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = accentGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) {
                        Icon(Icons.Default.InstallMobile, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "Install Update",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp
                        )
                    }
                }
                else -> {}
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ExpressiveFeatureChip(
    icon: ImageVector,
    label: String,
    ink: Color
) {
    Surface(
        shape = CircleShape,
        color = ink.copy(alpha = 0.09f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = ink
            )
        }
    }
}

/**
 * Material 3 Expressive Wavy Linear Progress Bar with animated sine-wave active track
 * and signature M3 Expressive end stop-indicator dot.
 */
@Composable
private fun ExpressiveWavyProgressBar(
    progress: Float,
    wavePhase: Float,
    isAnimatingWave: Boolean,
    activeColorStart: Color,
    activeColorEnd: Color,
    trackColor: Color
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
    ) {
        val midY = size.height / 2f
        val strokeW = 5.5.dp.toPx()
        val pad = strokeW / 2f
        val usableW = (size.width - strokeW).coerceAtLeast(1f)
        val activeEndX = pad + usableW * progress.coerceIn(0f, 1f)

        val inactiveStartX = if (progress > 0.01f) (activeEndX + 8.dp.toPx()).coerceAtMost(size.width - pad) else pad
        if (inactiveStartX < size.width - pad) {
            drawLine(
                color = trackColor,
                start = Offset(inactiveStartX, midY),
                end = Offset(size.width - pad, midY),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }

        if (progress < 0.99f) {
            drawCircle(
                color = activeColorStart.copy(alpha = 0.75f),
                radius = 3.2.dp.toPx(),
                center = Offset(size.width - pad, midY)
            )
        }

        if (progress > 0.005f) {
            val amp = if (isAnimatingWave && progress < 0.99f) 4.2.dp.toPx() else 0f
            val wavelength = 24.dp.toPx()
            val path = Path()
            val steps = ((activeEndX - pad) / 2.5f).toInt().coerceAtLeast(12)
            for (i in 0..steps) {
                val frac = i.toFloat() / steps
                val x = pad + (activeEndX - pad) * frac
                val angle = ((x - pad) / wavelength) * (2f * PI.toFloat()) - wavePhase
                val y = midY + amp * sin(angle)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                brush = Brush.horizontalGradient(
                    colors = listOf(activeColorStart, activeColorEnd),
                    startX = pad,
                    endX = size.width - pad
                ),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
        }
    }
}
