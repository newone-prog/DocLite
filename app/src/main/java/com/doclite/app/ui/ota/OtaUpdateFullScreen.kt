package com.doclite.app.ui.ota

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.InstallMobile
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doclite.app.ota.OtaDownloadState
import com.doclite.app.ota.OtaNotificationHelper
import com.doclite.app.ui.components.liquidGlass

@Composable
fun OtaUpdateFullScreen(
    otaState: OtaDownloadState,
    onStartDownload: () -> Unit,
    onInstall: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val infiniteTransition = rememberInfiniteTransition(label = "otaLoop")

    // 1. Rotating orbital ring
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )

    // 2. Pulsing outer halo
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    // 3. Bobbing download icon
    val bobOffsetY by infiniteTransition.animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bobOffsetY"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = "DocLite OTA Update",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Looping Animation Centerpiece
            Box(
                modifier = Modifier.size(190.dp),
                contentAlignment = Alignment.Center
            ) {
                // Pulsing halo
                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    primaryColor.copy(alpha = 0.28f),
                                    primaryColor.copy(alpha = 0.0f)
                                )
                            )
                        )
                )

                // Rotating orbital arcs
                Canvas(modifier = Modifier.size(170.dp)) {
                    val strokeW = 5.dp.toPx()
                    val pad = strokeW / 2f
                    val arcSize = Size(size.width - strokeW, size.height - strokeW)
                    rotate(orbitAngle) {
                        drawArc(
                            color = primaryColor,
                            startAngle = 0f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = secondaryColor.copy(alpha = 0.6f),
                            startAngle = 180f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }
                }

                // Inner Liquid Glass Icon Circle with looping bobbing icon
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .clip(CircleShape)
                        .liquidGlass(shape = CircleShape, elevation = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val icon = when (otaState) {
                        is OtaDownloadState.ReadyToInstall -> Icons.Default.CheckCircle
                        is OtaDownloadState.Error -> Icons.Default.ErrorOutline
                        is OtaDownloadState.Downloading -> Icons.Default.CloudDownload
                        else -> Icons.Default.Download
                    }
                    val iconTint = when (otaState) {
                        is OtaDownloadState.ReadyToInstall -> Color(0xFF10B981)
                        is OtaDownloadState.Error -> MaterialTheme.colorScheme.error
                        else -> primaryColor
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = "Update Status",
                        tint = iconTint,
                        modifier = Modifier
                            .size(54.dp)
                            .offset(y = if (otaState is OtaDownloadState.Downloading || otaState is OtaDownloadState.UpdateAvailable) bobOffsetY.dp else 0.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            val release = when (otaState) {
                is OtaDownloadState.UpdateAvailable -> otaState.release
                is OtaDownloadState.Downloading -> otaState.release
                is OtaDownloadState.ReadyToInstall -> otaState.release
                is OtaDownloadState.Error -> otaState.release
                OtaDownloadState.Idle -> null
            }

            Text(
                text = if (release != null) "DocLite v${release.versionName}" else "Checking for Updates",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            val statusSubtitle = when (otaState) {
                is OtaDownloadState.UpdateAvailable -> "New OTA release is available to download."
                is OtaDownloadState.Downloading -> "Downloading update package..."
                is OtaDownloadState.ReadyToInstall -> "Download complete! Ready to install."
                is OtaDownloadState.Error -> otaState.message
                OtaDownloadState.Idle -> "You are on the latest version."
            }

            Text(
                text = statusSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = if (otaState is OtaDownloadState.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                textAlign = TextAlign.Center
            )

            if (release != null && release.releaseNotes.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(shape = RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = release.releaseNotes.take(240),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Downloading Progress Bar with Size & Percentage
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

            Column(modifier = Modifier.fillMaxWidth()) {
                // Sleek custom progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    val fraction = (percent / 100f).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(primaryColor, secondaryColor)
                                )
                            )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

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
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$percent%",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Primary Action Button
            when (otaState) {
                is OtaDownloadState.UpdateAvailable, is OtaDownloadState.Error -> {
                    Button(
                        onClick = onStartDownload,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (otaState is OtaDownloadState.Error) "Retry Download" else "Download Update",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    }
                }
                is OtaDownloadState.ReadyToInstall -> {
                    Button(
                        onClick = onInstall,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Icon(Icons.Default.InstallMobile, contentDescription = null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "Install Update",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    }
                }
                else -> {}
            }

            Spacer(modifier = Modifier.weight(1f))
        }
    }
}
