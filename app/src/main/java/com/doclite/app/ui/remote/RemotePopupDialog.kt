package com.doclite.app.ui.remote

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.doclite.app.remote.RemoteActionButton
import com.doclite.app.remote.RemotePopupConfig
import com.doclite.app.remote.parseHexColorOrNull
import com.doclite.app.remote.rememberRemoteImage
import com.doclite.app.ui.components.ExpressiveBlueprintGrid
import com.doclite.app.ui.components.ExpressiveHeroTile
import com.doclite.app.ui.components.liquidGlass
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemotePopupDialog(
    popup: RemotePopupConfig,
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var entered by remember { mutableStateOf(false) }
    var itemsVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        entered = true
        delay(120)
        itemsVisible = true
    }

    val cardScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.88f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "remoteScale"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "remoteAlpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "remoteHeroMotion")
    val floatPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "remotePhase"
    )

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val customAccent = remember(popup.accentColorHex) { parseHexColorOrNull(popup.accentColorHex) }
    val accent = customAccent ?: if (isDark) Color(0xFF7C8CFF) else Color(0xFF4355E8)
    val accentMint = if (isDark) Color(0xFF34D399) else Color(0xFF059669)

    val heroGradient = if (isDark) {
        listOf(Color(0xFF14183D), accent.copy(alpha = 0.35f), Color(0xFF103235))
    } else {
        listOf(Color(0xFFDCE6FF), accent.copy(alpha = 0.22f), Color(0xFFD3F8EA))
    }
    val heroTitleColor = if (isDark) Color(0xFFD6E2FF) else Color(0xFF142766)
    val heroSubColor = if (isDark) Color(0xFFAABDF2) else Color(0xFF2D438A)
    val gridLineColor = if (isDark) Color.White.copy(alpha = 0.06f) else heroTitleColor.copy(alpha = 0.08f)

    val allActions = remember(popup) {
        if (popup.actions.isNotEmpty()) popup.actions
        else if (popup.actionUrl.isNotBlank() && popup.actionButtonText.isNotBlank()) {
            listOf(RemoteActionButton(popup.actionButtonText, popup.actionUrl))
        } else emptyList()
    }

    val heroBgImage = rememberRemoteImage(popup.heroImageUrl)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 700.dp)
                .scale(cardScale)
                .alpha(cardAlpha)
                .liquidGlass(shape = RoundedCornerShape(30.dp), elevation = 18.dp),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 8.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // 1. M3 Expressive Blueprint Hero Banner with Remote or Built-in Floating Icons
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(198.dp)
                        .background(Brush.linearGradient(heroGradient))
                        .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                ) {
                    if (heroBgImage != null) {
                        Image(
                            bitmap = heroBgImage,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(0.28f)
                        )
                    }
                    ExpressiveBlueprintGrid(lineColor = gridLineColor)

                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 8.dp)
                            .width(168.dp)
                            .height(178.dp)
                    ) {
                        val dy1 = sin(floatPhase.toDouble()).toFloat() * 4.5f
                        val dy2 = sin((floatPhase + 1.5f).toDouble()).toFloat() * 4.5f
                        val dy3 = sin((floatPhase + 3.0f).toDouble()).toFloat() * 4.5f

                        RemoteOrBuiltInHeroTile(
                            imageUrl = popup.floatingIconUrls.getOrNull(0).orEmpty(),
                            fallbackIcon = resolveRemoteIcon(popup.floatingIcons.getOrNull(0), Icons.Default.AutoAwesome),
                            bgColor = Color(0xFF4F46E5),
                            iconTint = Color.White,
                            size = 52.dp,
                            shape = CircleShape,
                            rotation = -8f + sin(floatPhase.toDouble()).toFloat() * 4f,
                            useScallopBadge = true,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = 6.dp, y = (12f + dy1).dp)
                        )

                        RemoteOrBuiltInHeroTile(
                            imageUrl = popup.floatingIconUrls.getOrNull(1).orEmpty(),
                            fallbackIcon = resolveRemoteIcon(popup.floatingIcons.getOrNull(1), Icons.Default.Bolt),
                            bgColor = Color(0xFFF6A7B8),
                            iconTint = Color(0xFF4A1424),
                            size = 48.dp,
                            shape = RoundedCornerShape(15.dp),
                            rotation = 10f + cos(floatPhase.toDouble()).toFloat() * 4f,
                            useScallopBadge = false,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-6).dp, y = (6f + dy2).dp)
                        )

                        RemoteOrBuiltInHeroTile(
                            imageUrl = popup.floatingIconUrls.getOrNull(2).orEmpty(),
                            fallbackIcon = resolveRemoteIcon(popup.floatingIcons.getOrNull(2), Icons.Default.Campaign),
                            bgColor = accentMint,
                            iconTint = Color.White,
                            size = 64.dp,
                            shape = RoundedCornerShape(20.dp),
                            rotation = (sin((floatPhase * 0.5f).toDouble()) * 6f).toFloat(),
                            useScallopBadge = true,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .offset(x = 2.dp, y = (4f + dy3).dp)
                        )

                        RemoteOrBuiltInHeroTile(
                            imageUrl = popup.floatingIconUrls.getOrNull(3).orEmpty(),
                            fallbackIcon = resolveRemoteIcon(popup.floatingIcons.getOrNull(3), Icons.Default.Verified),
                            bgColor = Color(0xFFA8E6CF),
                            iconTint = Color(0xFF0A472D),
                            size = 48.dp,
                            shape = CircleShape,
                            rotation = -8f,
                            useScallopBadge = false,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .offset(x = 10.dp, y = (-8f + dy2).dp)
                        )

                        RemoteOrBuiltInHeroTile(
                            imageUrl = popup.floatingIconUrls.getOrNull(4).orEmpty(),
                            fallbackIcon = resolveRemoteIcon(popup.floatingIcons.getOrNull(4), Icons.Default.Shield),
                            bgColor = Color(0xFFFFCF8B),
                            iconTint = Color(0xFF3E2700),
                            size = 50.dp,
                            shape = RoundedCornerShape(16.dp),
                            rotation = 7f,
                            useScallopBadge = true,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = (-8).dp, y = (-6f + dy1).dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 22.dp, top = 18.dp, bottom = 18.dp, end = 176.dp)
                            .fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = heroTitleColor.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = resolveRemoteIcon(popup.badgeIcon, Icons.Default.Campaign),
                                    contentDescription = null,
                                    tint = heroTitleColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = popup.badge.ifBlank { "ANNOUNCEMENT" },
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.6.sp,
                                    color = heroTitleColor
                                )
                            }
                        }

                        Column {
                            Text(
                                text = popup.title,
                                fontSize = 27.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-0.5).sp,
                                lineHeight = 30.sp,
                                color = heroTitleColor
                            )
                            if (popup.subtitle.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = popup.subtitle,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    lineHeight = 16.sp,
                                    color = heroSubColor
                                )
                            }
                        }
                    }
                }

                // 2. Scrollable M3 Expressive Content Cards
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (popup.message.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = accent.copy(alpha = if (isDark) 0.14f else 0.08f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = popup.message,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }

                    popup.bulletPoints.forEachIndexed { index, bullet ->
                        val pillColors = listOf(accent, accentMint, Color(0xFFF59E0B))
                        val pillColor = pillColors[index % pillColors.size]
                        AnimatedVisibility(
                            visible = itemsVisible,
                            enter = fadeIn(tween(260, delayMillis = index * 75)) +
                                slideInVertically(tween(280, delayMillis = index * 75)) { it / 3 }
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(
                                    alpha = if (isDark) 0.45f else 0.55f
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    pillColor.copy(alpha = if (isDark) 0.25f else 0.18f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(pillColor.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = pillColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(11.dp))
                                    Text(
                                        text = bullet,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        lineHeight = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Multi-Action Expressive Footer (supports multiple marketplace links)
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp, top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    allActions.forEach { action ->
                        val btnBmp = rememberRemoteImage(action.iconUrl)
                        val btnAccent = parseHexColorOrNull(action.colorHex) ?: accent
                        OutlinedButton(
                            onClick = {
                                try {
                                    uriHandler.openUri(action.url)
                                } catch (_: Throwable) {
                                }
                            },
                            shape = CircleShape,
                            border = BorderStroke(1.2.dp, btnAccent.copy(alpha = 0.5f))
                        ) {
                            if (btnBmp != null) {
                                Image(
                                    bitmap = btnBmp,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    tint = btnAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = action.label,
                                color = btnAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Button(
                        onClick = onDismiss,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = popup.primaryButtonText.ifBlank { "Got it" },
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteOrBuiltInHeroTile(
    imageUrl: String,
    fallbackIcon: ImageVector,
    bgColor: Color,
    iconTint: Color,
    size: Dp,
    shape: Shape,
    rotation: Float,
    useScallopBadge: Boolean,
    modifier: Modifier = Modifier
) {
    val remoteBmp = rememberRemoteImage(imageUrl)
    if (remoteBmp != null) {
        Surface(
            modifier = modifier
                .size(size)
                .rotate(rotation),
            shape = shape,
            color = Color.White.copy(alpha = 0.94f),
            shadowElevation = 6.dp
        ) {
            Image(
                bitmap = remoteBmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
                    .clip(shape)
            )
        }
    } else {
        ExpressiveHeroTile(
            modifier = modifier,
            size = size,
            bgColor = bgColor,
            shape = shape,
            icon = fallbackIcon,
            iconTint = iconTint,
            rotation = rotation,
            useScallopBadge = useScallopBadge
        )
    }
}

private fun resolveRemoteIcon(name: String?, fallback: ImageVector): ImageVector {
    return when (name?.trim()?.lowercase()) {
        "store", "marketplace", "shop" -> Icons.Default.Storefront
        "star", "rate", "rating" -> Icons.Default.Star
        "rocket", "launch" -> Icons.Default.RocketLaunch
        "sparkles", "awesome", "ai" -> Icons.Default.AutoAwesome
        "verified", "check" -> Icons.Default.Verified
        "shield", "privacy", "security" -> Icons.Default.Shield
        "bolt", "fast", "flash" -> Icons.Default.Bolt
        "campaign", "announce", "megaphone" -> Icons.Default.Campaign
        "gift", "reward" -> Icons.Default.CardGiftcard
        "new", "update" -> Icons.Default.NewReleases
        "download", "install" -> Icons.Default.Download
        else -> fallback
    }
}
