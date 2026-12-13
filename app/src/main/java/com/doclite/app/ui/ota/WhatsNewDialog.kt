package com.doclite.app.ui.ota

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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.doclite.app.ota.ReleaseNotesParser
import com.doclite.app.ota.WhatsNewInfo
import com.doclite.app.ui.components.ExpressiveBlueprintGrid
import com.doclite.app.ui.components.ExpressiveHeroTile
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WhatsNewDialog(
    info: WhatsNewInfo,
    onDismiss: () -> Unit
) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val cardScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.92f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "whatsNewScale"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "whatsNewAlpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "whatsNewHeroMotion")
    val floatPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "floatPhase"
    )

    val isDark = isSystemInDarkTheme()
    val heroGradient = if (isDark) {
        listOf(Color(0xFF10223D), Color(0xFF162C52), Color(0xFF1E2246))
    } else {
        listOf(Color(0xFFD6E9FF), Color(0xFFC5DCFF), Color(0xFFE3DBFF))
    }
    val heroTitleColor = if (isDark) Color(0xFFBAD6FF) else Color(0xFF103B7A)
    val heroSubColor = if (isDark) Color(0xFFA2C2F0) else Color(0xFF284F8C)
    val gridLineColor = if (isDark) Color.White.copy(alpha = 0.06f) else Color(0xFF103B7A).copy(alpha = 0.08f)

    val parsed = remember(info.releaseNotes) { ReleaseNotesParser.parse(info.releaseNotes) }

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
                // 1. Material 3 Expressive Sky-Blue/Indigo Blueprint Hero Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(192.dp)
                        .background(Brush.linearGradient(heroGradient))
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                ) {
                    ExpressiveBlueprintGrid(lineColor = gridLineColor)

                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 10.dp)
                            .width(166.dp)
                            .height(172.dp)
                    ) {
                        val dy1 = sin(floatPhase.toDouble()).toFloat() * 4f
                        val dy2 = sin((floatPhase + 1.4f).toDouble()).toFloat() * 4f
                        val dy3 = sin((floatPhase + 2.8f).toDouble()).toFloat() * 4f

                        ExpressiveHeroTile(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = 8.dp, y = (10f + dy1).dp),
                            size = 52.dp,
                            bgColor = Color(0xFF4285F4),
                            shape = CircleShape,
                            icon = Icons.Default.AutoAwesome,
                            iconTint = Color.White,
                            rotation = -6f + sin(floatPhase.toDouble()).toFloat() * 4f,
                            useScallopBadge = true
                        )

                        ExpressiveHeroTile(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-6).dp, y = (4f + dy2).dp),
                            size = 48.dp,
                            bgColor = Color(0xFFF6A7B8),
                            shape = RoundedCornerShape(15.dp),
                            icon = Icons.Default.Build,
                            iconTint = Color(0xFF3E1822),
                            rotation = 8f + cos(floatPhase.toDouble()).toFloat() * 4f,
                            useScallopBadge = false
                        )

                        ExpressiveHeroTile(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .offset(x = 2.dp, y = (4f + dy3).dp),
                            size = 62.dp,
                            bgColor = Color(0xFF5E6AD2),
                            shape = RoundedCornerShape(18.dp),
                            icon = Icons.Default.NewReleases,
                            iconTint = Color.White,
                            rotation = (sin((floatPhase * 0.5f).toDouble()) * 6f).toFloat(),
                            useScallopBadge = true
                        )

                        ExpressiveHeroTile(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .offset(x = 12.dp, y = (-8f + dy2).dp),
                            size = 48.dp,
                            bgColor = Color(0xFFA8E6CF),
                            shape = CircleShape,
                            icon = Icons.Default.Verified,
                            iconTint = Color(0xFF0B462C),
                            rotation = -8f,
                            useScallopBadge = false
                        )

                        ExpressiveHeroTile(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = (-8).dp, y = (-6f + dy1).dp),
                            size = 50.dp,
                            bgColor = Color(0xFFFFCF8B),
                            shape = RoundedCornerShape(16.dp),
                            icon = Icons.Default.HealthAndSafety,
                            iconTint = Color(0xFF3E2700),
                            rotation = 6f,
                            useScallopBadge = true
                        )
                    }

                    // Left-side editorial typography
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
                                    imageVector = Icons.Default.NewReleases,
                                    contentDescription = null,
                                    tint = heroTitleColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "v${info.versionName} • UPDATE",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = heroTitleColor
                                )
                            }
                        }

                        Column {
                            Text(
                                text = "What's\nNew",
                                fontSize = 28.sp,
                                lineHeight = 31.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = heroTitleColor
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "New features & fixes in DocLite.",
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                color = heroSubColor
                            )
                        }
                    }
                }

                // 2. Scrollable Release Notes Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Summary + Mini Stats Card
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
                                text = "Release Overview",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Your offline document viewer just got faster, smarter, and more resilient.",
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.width(92.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf(
                                        Color(0xFF4285F4),
                                        Color(0xFF34A853),
                                        Color(0xFF5E6AD2)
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
                                    text = "${parsed.features.size} New • ${parsed.fixes.size} Fix",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    ReleaseNotesContent(rawNotes = info.releaseNotes)
                }

                // 3. Bottom Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 16.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF103B7A),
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
fun ReleaseNotesContent(
    rawNotes: String,
    modifier: Modifier = Modifier
) {
    val parsed = remember(rawNotes) { ReleaseNotesParser.parse(rawNotes) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (parsed.isEmpty) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = rawNotes.ifBlank { "Bug fixes and performance improvements." },
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            if (parsed.features.isNotEmpty()) {
                ReleaseCategoryCard(
                    title = "New Features",
                    icon = Icons.Default.AutoAwesome,
                    accent = Color(0xFF4285F4),
                    badgeShape = RoundedCornerShape(12.dp),
                    items = parsed.features
                )
            }
            if (parsed.fixes.isNotEmpty()) {
                ReleaseCategoryCard(
                    title = "Bug Fixes & Improvements",
                    icon = Icons.Default.Build,
                    accent = Color(0xFF34A853),
                    badgeShape = CircleShape,
                    items = parsed.fixes
                )
            }
            if (parsed.other.isNotEmpty()) {
                ReleaseCategoryCard(
                    title = if (parsed.features.isEmpty() && parsed.fixes.isEmpty()) "Highlights" else "More Updates",
                    icon = Icons.Default.CheckCircleOutline,
                    accent = Color(0xFF5E6AD2),
                    badgeShape = RoundedCornerShape(12.dp),
                    items = parsed.other
                )
            }
        }
    }
}

@Composable
private fun ReleaseCategoryCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    badgeShape: Shape,
    items: List<String>
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = accent.copy(alpha = 0.09f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExpressiveHeroTile(
                    size = 36.dp,
                    bgColor = accent,
                    shape = badgeShape,
                    icon = icon,
                    iconTint = Color.White,
                    useScallopBadge = true
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${items.size} ${if (items.size == 1) "update" else "updates"}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items.forEach { item ->
                val colonIdx = item.indexOf(':')
                val formatted = if (colonIdx in 1..42) {
                    buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            append(item.substring(0, colonIdx + 1))
                        }
                        append(item.substring(colonIdx + 1))
                    }
                } else {
                    buildAnnotatedString { append(item) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = formatted,
                        fontSize = 12.5.sp,
                        lineHeight = 17.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
