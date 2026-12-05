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
import androidx.compose.ui.graphics.Path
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val GoogleBlue = Color(0xFF4285F4)
private val GoogleRed = Color(0xFFEA4335)
private val GoogleYellow = Color(0xFFFBBC05)
private val GoogleGreen = Color(0xFF34A853)

@Composable
fun OtaUpdateFullScreen(
    otaState: OtaDownloadState,
    onStartDownload: () -> Unit,
    onInstall: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val infiniteTransition = rememberInfiniteTransition(label = "googleOtaLoop")

    // 1. Google Material 3 Expressive scalloped petal rotation
    val petalRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "petalRotation"
    )

    // 2. Expressive breathing morph amplitude (0f..1f)
    val morphPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "morphPhase"
    )

    // 3. Google-style variable-sweep orbital spinner
    val spinnerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinnerAngle"
    )

    val sweepDelta by infiniteTransition.animateFloat(
        initialValue = 18f,
        targetValue = 78f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sweepDelta"
    )

    // 4. Staggered Google 4-dot wave phase (0..2*PI)
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    // 5. Progress bar shimmer sweep
    val shimmerFraction by infiniteTransition.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerFraction"
    )

    val primaryColor = MaterialTheme.colorScheme.primary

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

            // Google-Inspired Looping Animation Centerpiece
            Box(
                modifier = Modifier.size(210.dp),
                contentAlignment = Alignment.Center
            ) {
                // Soft breathing aura
                Box(
                    modifier = Modifier
                        .size(185.dp)
                        .scale(0.92f + (morphPhase * 0.14f))
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    GoogleBlue.copy(alpha = 0.22f),
                                    GoogleGreen.copy(alpha = 0.08f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Material 3 Expressive 8-lobe scalloped morphing badge ring
                Canvas(modifier = Modifier.size(192.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val baseR = size.minDimension * 0.42f
                    val lobeAmp = size.minDimension * (0.025f + morphPhase * 0.03f)
                    val path = Path()
                    val steps = 120
                    for (i in 0..steps) {
                        val theta = (i.toFloat() / steps) * (2f * PI.toFloat())
                        val r = baseR + lobeAmp * cos(8f * theta)
                        val x = cx + r * cos(theta)
                        val y = cy + r * sin(theta)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    rotate(petalRotation) {
                        drawPath(
                            path = path,
                            color = GoogleBlue.copy(alpha = 0.25f),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }

                // Google 4-color variable-sweep orbital arcs
                Canvas(modifier = Modifier.size(164.dp)) {
                    val strokeW = 4.5.dp.toPx()
                    val pad = strokeW / 2f
                    val arcSize = Size(size.width - strokeW, size.height - strokeW)
                    val googleColors = listOf(GoogleBlue, GoogleRed, GoogleYellow, GoogleGreen)
                    rotate(spinnerAngle) {
                        googleColors.forEachIndexed { idx, col ->
                            drawArc(
                                color = col,
                                startAngle = idx * 90f,
                                sweepAngle = sweepDelta,
                                useCenter = false,
                                topLeft = Offset(pad, pad),
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                    }
                }

                // Inner Liquid Glass Icon Circle with gentle float
                val floatY = sin(wavePhase.toDouble()).toFloat() * 5f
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
                        is OtaDownloadState.ReadyToInstall -> GoogleGreen
                        is OtaDownloadState.Error -> GoogleRed
                        else -> GoogleBlue
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = "Update Status",
                        tint = iconTint,
                        modifier = Modifier
                            .size(52.dp)
                            .offset(y = if (otaState is OtaDownloadState.Downloading || otaState is OtaDownloadState.UpdateAvailable) floatY.dp else 0.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Google-style 4-Dot Phased Bounce Wave
            if (otaState is OtaDownloadState.Downloading || otaState is OtaDownloadState.UpdateAvailable) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(22.dp)
                ) {
                    val dotColors = listOf(GoogleBlue, GoogleRed, GoogleYellow, GoogleGreen)
                    dotColors.forEachIndexed { idx, color ->
                        val dy = sin((wavePhase + idx * 0.85f).toDouble()).toFloat() * 5f
                        Box(
                            modifier = Modifier
                                .offset(y = dy.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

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

            Spacer(modifier = Modifier.height(26.dp))

            // Smooth Animated Downloading Progress Bar with Google-style Shimmer + Size & Percentage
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

            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(GoogleBlue, GoogleGreen)
                                )
                            )
                    ) {
                        if (otaState is OtaDownloadState.Downloading && animatedProgress > 0.02f) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val x = size.width * shimmerFraction
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.45f),
                                            Color.Transparent
                                        ),
                                        startX = x - 60f,
                                        endX = x + 60f
                                    )
                                )
                            }
                        }
                    }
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
                        color = GoogleBlue
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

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
                        colors = ButtonDefaults.buttonColors(containerColor = GoogleGreen),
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
