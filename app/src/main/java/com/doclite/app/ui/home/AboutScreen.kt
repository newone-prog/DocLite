package com.doclite.app.ui.home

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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.doclite.app.BuildConfig
import com.doclite.app.R
import com.doclite.app.ui.components.ExpressiveBlueprintGrid
import com.doclite.app.ui.components.ExpressiveHeroTile
import com.doclite.app.ui.components.liquidGlass
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AboutDocLiteScreen(
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var entered by remember { mutableStateOf(false) }
    var sectionsVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        entered = true
        delay(100)
        sectionsVisible = true
    }

    val pageScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.96f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "aboutScale"
    )
    val pageAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "aboutAlpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "aboutMotion")
    val floatPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aboutPhase"
    )

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val bgBrush = if (isDark) {
        Brush.verticalGradient(
            listOf(Color(0xFF0A0614), Color(0xFF140D26), Color(0xFF080A12))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color(0xFFF3F6FF), Color(0xFFEDF2FF), Color(0xFFF2FBF7))
        )
    }

    val heroGradient = if (isDark) {
        listOf(Color(0xFF18143D), Color(0xFF1E2952), Color(0xFF0F322E))
    } else {
        listOf(Color(0xFFDCE6FF), Color(0xFFCDE2FF), Color(0xFFD1FAE5))
    }
    val heroInk = if (isDark) Color(0xFFDCE6FF) else Color(0xFF132663)
    val accentBlue = if (isDark) Color(0xFF818CF8) else Color(0xFF4355E8)
    val accentMint = if (isDark) Color(0xFF34D399) else Color(0xFF059669)
    val cardBg = if (isDark) Color(0xFF15192B).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.90f)
    val borderSubtle = if (isDark) Color.White.copy(alpha = 0.09f) else Color(0xFF1E293B).copy(alpha = 0.08f)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .scale(pageScale)
                .alpha(pageAlpha)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            onClick = onDismiss,
                            shape = CircleShape,
                            color = if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, borderSubtle),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "About DocLite",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.3).sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = accentBlue.copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, accentBlue.copy(alpha = 0.28f))
                    ) {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentBlue,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. M3 Expressive Hero Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(216.dp)
                            .clip(RoundedCornerShape(30.dp))
                            .background(Brush.linearGradient(heroGradient))
                    ) {
                        ExpressiveBlueprintGrid(lineColor = heroInk.copy(alpha = 0.08f))

                        // Right-side animated format tiles
                        val dy1 = sin(floatPhase.toDouble()).toFloat() * 4.5f
                        val dy2 = sin((floatPhase + 1.6f).toDouble()).toFloat() * 4.5f
                        val dy3 = sin((floatPhase + 3.1f).toDouble()).toFloat() * 4.5f

                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 10.dp)
                                .width(156.dp)
                                .height(180.dp)
                        ) {
                            ExpressiveHeroTile(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .offset(x = 8.dp, y = (16f + dy1).dp),
                                size = 54.dp,
                                bgColor = Color(0xFFEF4444),
                                shape = CircleShape,
                                icon = Icons.Default.PictureAsPdf,
                                iconTint = Color.White,
                                rotation = -8f,
                                useScallopBadge = true
                            )
                            ExpressiveHeroTile(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-8).dp, y = (10f + dy2).dp),
                                size = 50.dp,
                                bgColor = Color(0xFF2563EB),
                                shape = RoundedCornerShape(16.dp),
                                icon = Icons.Default.Description,
                                iconTint = Color.White,
                                rotation = 9f,
                                useScallopBadge = false
                            )
                            ExpressiveHeroTile(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .offset(x = 10.dp, y = (-14f + dy3).dp),
                                size = 52.dp,
                                bgColor = Color(0xFF10B981),
                                shape = RoundedCornerShape(16.dp),
                                icon = Icons.Default.TableChart,
                                iconTint = Color.White,
                                rotation = 6f,
                                useScallopBadge = true
                            )
                            ExpressiveHeroTile(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = (-10).dp, y = (-12f + dy1).dp),
                                size = 50.dp,
                                bgColor = Color(0xFFF59E0B),
                                shape = CircleShape,
                                icon = Icons.Default.Slideshow,
                                iconTint = Color.White,
                                rotation = -7f,
                                useScallopBadge = false
                            )
                        }

                        // Left-side branding
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 22.dp, top = 20.dp, bottom = 20.dp, end = 166.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = heroInk.copy(alpha = 0.13f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = heroInk,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "ZERO RAM • OFFLINE",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.6.sp,
                                        color = heroInk
                                    )
                                }
                            }

                            Column {
                                Text(
                                    text = "DocLite",
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = (-0.8).sp,
                                    color = heroInk
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Ultra-fast, private document viewer built for Android.",
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = heroInk.copy(alpha = 0.80f)
                                )
                            }
                        }
                    }

                    // 2. Parent Company Card — White Margin (Hypertext)
                    AnimatedVisibility(
                        visible = sectionsVisible,
                        enter = fadeIn(tween(280)) + slideInVertically(tween(300)) { it / 4 }
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(shape = RoundedCornerShape(24.dp), elevation = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        try {
                                            uriHandler.openUri("https://white-margin.vercel.app/")
                                        } catch (_: Throwable) {
                                        }
                                    }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ScallopedMiniBadge(
                                    color = accentBlue,
                                    icon = Icons.Default.Apartment,
                                    rotation = sin(floatPhase.toDouble()).toFloat() * 5f
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "PARENT COMPANY",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.8.sp,
                                        color = accentBlue
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = buildAnnotatedString {
                                            append("DocLite is crafted by ")
                                            withStyle(
                                                SpanStyle(
                                                    color = accentBlue,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    textDecoration = TextDecoration.Underline
                                                )
                                            ) {
                                                append("White Margin")
                                            }
                                        },
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Tap to explore White Margin products",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "Open White Margin",
                                    tint = accentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // 3. Official Marketplace Builds (Real Store Icons + Hypertext Links)
                    AnimatedVisibility(
                        visible = sectionsVisible,
                        enter = fadeIn(tween(300, delayMillis = 90)) + slideInVertically(tween(320, delayMillis = 90)) { it / 4 }
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(shape = RoundedCornerShape(24.dp), elevation = 6.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Storefront,
                                        contentDescription = null,
                                        tint = accentMint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Official Marketplace Builds",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MarketplaceLinkTile(
                                        name = "PhonePe Appstore",
                                        subtitle = "Indus Store",
                                        iconRes = R.drawable.ic_store_phonepe,
                                        accent = Color(0xFF5F259F),
                                        isDark = isDark,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            try {
                                                uriHandler.openUri("https://www.indusappstore.com/")
                                            } catch (_: Throwable) {
                                            }
                                        }
                                    )
                                    MarketplaceLinkTile(
                                        name = "Uptodown",
                                        subtitle = "Global Store",
                                        iconRes = R.drawable.ic_store_uptodown,
                                        accent = Color(0xFF00A88F),
                                        isDark = isDark,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            try {
                                                uriHandler.openUri("https://doclite.en.uptodown.com/android")
                                            } catch (_: Throwable) {
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 4. Architecture & Privacy Highlights
                    AnimatedVisibility(
                        visible = sectionsVisible,
                        enter = fadeIn(tween(320, delayMillis = 160)) + slideInVertically(tween(340, delayMillis = 160)) { it / 4 }
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(shape = RoundedCornerShape(24.dp), elevation = 6.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Architecture & Privacy",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                AboutFeatureRow(
                                    icon = Icons.Default.Lock,
                                    tint = accentMint,
                                    title = "Offline-First Core",
                                    subtitle = "All documents open and render locally on your device"
                                )
                                AboutFeatureRow(
                                    icon = Icons.Default.Bolt,
                                    tint = accentBlue,
                                    title = "Ultra-Low RAM & Storage",
                                    subtitle = "Streaming parsers with zero bloated 40 MB libraries"
                                )
                                AboutFeatureRow(
                                    icon = Icons.Default.Verified,
                                    tint = Color(0xFFF59E0B),
                                    title = "Zero Ads & Zero Trackers",
                                    subtitle = "No account login, no analytics SDKs, no clutter"
                                )

                                // Privacy Policy hypertext link
                                Surface(
                                    onClick = {
                                        try {
                                            uriHandler.openUri("https://newone-prog.github.io/DocLite/privacy")
                                        } catch (_: Throwable) {
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = accentMint.copy(alpha = if (isDark) 0.14f else 0.10f),
                                    border = BorderStroke(1.dp, accentMint.copy(alpha = 0.28f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.PrivacyTip,
                                                contentDescription = null,
                                                tint = accentMint,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Read Privacy Policy",
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                textDecoration = TextDecoration.Underline,
                                                color = accentMint
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = null,
                                            tint = accentMint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5. Low-Transparency Footer Signature
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 22.dp)
                            .alpha(0.46f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Made with ❤️ in India",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Made by Devansh Mehrotra",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MarketplaceLinkTile(
    name: String,
    subtitle: String,
    iconRes: Int,
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = accent.copy(alpha = if (isDark) 0.14f else 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    textDecoration = TextDecoration.Underline,
                    color = if (isDark) Color.White else accent,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun AboutFeatureRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(tint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ScallopedMiniBadge(
    color: Color,
    icon: ImageVector,
    rotation: Float
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .rotate(rotation),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val baseR = size.minDimension * 0.43f
            val amp = size.minDimension * 0.06f
            val path = Path()
            val steps = 72
            for (i in 0..steps) {
                val theta = (i.toFloat() / steps) * (2f * PI.toFloat())
                val r = baseR + amp * cos(10f * theta)
                val x = cx + r * cos(theta)
                val y = cy + r * sin(theta)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, color = color.copy(alpha = 0.18f))
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(22.dp)
        )
    }
}
