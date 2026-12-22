package com.doclite.app.ui.ota

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Merge
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Output
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

enum class ToolRedirectTarget {
    IMAGE_TO_PDF,
    PDF_TOOL,
    DOCX_TOOL,
    EXCEL_TOOL
}

@Composable
fun WhatsNewDialog(
    info: WhatsNewInfo,
    onDismiss: () -> Unit,
    onTryTool: (ToolRedirectTarget) -> Unit = {}
) {
    var showToolkitGuide by remember { mutableStateOf(false) }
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

                    // Interactive Toolkit Guide Card -> opens inner popup explaining every tool
                    Surface(
                        onClick = { showToolkitGuide = true },
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF6366F1).copy(alpha = if (isDark) 0.16f else 0.10f),
                        border = BorderStroke(1.dp, Color(0xFF6366F1).copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ExpressiveHeroTile(
                                size = 40.dp,
                                bgColor = Color(0xFF6366F1),
                                shape = CircleShape,
                                icon = Icons.Default.DashboardCustomize,
                                iconTint = Color.White,
                                useScallopBadge = true
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Toolkit Guide & Try It Now",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tap to see how every PDF, Docx, Excel & Image tool works",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Open Toolkit Guide",
                                tint = Color(0xFF6366F1)
                            )
                        }
                    }

                    ReleaseNotesContent(rawNotes = info.releaseNotes)
                }

                // 3. Bottom Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 16.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showToolkitGuide = true },
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Default.DashboardCustomize, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Toolkit Guide", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                    }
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

    if (showToolkitGuide) {
        ToolkitGuideDialog(
            onDismiss = { showToolkitGuide = false },
            onTryTool = { target ->
                showToolkitGuide = false
                onDismiss()
                onTryTool(target)
            }
        )
    }
}

private data class ToolkitGuideItem(
    val title: String,
    val usage: String,
    val icon: ImageVector,
    val accent: Color,
    val target: ToolRedirectTarget
)

@Composable
private fun ToolkitGuideDialog(
    onDismiss: () -> Unit,
    onTryTool: (ToolRedirectTarget) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val groups = remember {
        listOf(
            "Home Screen" to listOf(
                ToolkitGuideItem("Image to PDF", "Select multiple photos from your phone and combine them into one PDF.", Icons.Default.Collections, Color(0xFF0EA5E9), ToolRedirectTarget.IMAGE_TO_PDF)
            ),
            "PDF Toolkit (Beta)" to listOf(
                ToolkitGuideItem("Smart PDF Organiser", "Visually reorder, rotate, duplicate, delete, or insert pages with undo/redo.", Icons.Default.DashboardCustomize, Color(0xFF6366F1), ToolRedirectTarget.PDF_TOOL),
                ToolkitGuideItem("Fill & Sign", "Place text, dates, handwritten or imported signatures, ✓ and ✕ onto PDFs.", Icons.Default.Draw, Color(0xFF2563EB), ToolRedirectTarget.PDF_TOOL),
                ToolkitGuideItem("Compress PDF", "Shrink PDF file size using 50 KB–1 MB presets or a custom KB target.", Icons.Default.Compress, Color(0xFF10B981), ToolRedirectTarget.PDF_TOOL),
                ToolkitGuideItem("Merge & Split PDFs", "Combine multiple PDFs into one or split a PDF every N pages into a folder.", Icons.Default.Merge, Color(0xFF3B82F6), ToolRedirectTarget.PDF_TOOL),
                ToolkitGuideItem("Extract Pages & PDF to Image", "Save selected page ranges as a new PDF or export pages as JPG/PNG images.", Icons.Default.Output, Color(0xFF8B5CF6), ToolRedirectTarget.PDF_TOOL),
                ToolkitGuideItem("Watermark PDF", "Stamp custom diagonal or horizontal text with chosen opacity and color.", Icons.Default.PictureAsPdf, Color(0xFFEC4899), ToolRedirectTarget.PDF_TOOL),
                ToolkitGuideItem("Extract Text & Images", "Copy or save selectable PDF text (.txt) and extract embedded JPG images.", Icons.Default.TextFields, Color(0xFF14B8A6), ToolRedirectTarget.PDF_TOOL)
            ),
            "DOCX & TXT Tools" to listOf(
                ToolkitGuideItem("Reader Mode", "Comfortable eye-friendly reading view via the bottom-right 3-dot soft glass menu.", Icons.Default.AutoStories, Color(0xFF10B981), ToolRedirectTarget.DOCX_TOOL),
                ToolkitGuideItem("Convert to PDF & Fill & Sign", "Convert Word/Text documents to PDF or sign them directly from the 3-dot menu.", Icons.Default.Description, Color(0xFFE53935), ToolRedirectTarget.DOCX_TOOL),
                ToolkitGuideItem("Extract Text & Media", "Export clean plain text (.txt) or save all embedded images from Word files.", Icons.Default.PhotoLibrary, Color(0xFFF97316), ToolRedirectTarget.DOCX_TOOL),
                ToolkitGuideItem("Dual Document", "Open two documents side-by-side for easy comparison.", Icons.Default.Splitscreen, Color(0xFF8B5CF6), ToolRedirectTarget.DOCX_TOOL)
            ),
            "Excel Quick Intelligence" to listOf(
                ToolkitGuideItem("Sheet Analytics", "Tap any cell range to view Sum, Average, Median, Min/Max, % Change, StdDev & Duplicates.", Icons.Default.Analytics, Color(0xFF10B981), ToolRedirectTarget.EXCEL_TOOL),
                ToolkitGuideItem("Freeze, Sort, Filter & CSV", "Freeze Row 1/Col A, sort A→Z/Z→A, filter numbers, inspect formulas & export CSV.", Icons.Default.TableChart, Color(0xFF3B82F6), ToolRedirectTarget.EXCEL_TOOL)
            )
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 10.dp,
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                if (isDark) listOf(Color(0xFF17133B), Color(0xFF1E2952))
                                else listOf(Color(0xFFDCE6FF), Color(0xFFD1FAE5))
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Column {
                        Text(
                            text = "TOOLKIT GUIDE • BETA",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) Color(0xFFBAC8FF) else Color(0xFF1E3A8A)
                        )
                        Text(
                            text = "Every Tool Explained",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) Color(0xFFE0E7FF) else Color(0xFF0F172A)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    groups.forEach { (groupTitle, items) ->
                        Text(
                            text = groupTitle,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        items.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = item.accent.copy(alpha = if (isDark) 0.13f else 0.08f),
                                border = BorderStroke(1.dp, item.accent.copy(alpha = 0.24f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ExpressiveHeroTile(
                                        size = 34.dp,
                                        bgColor = item.accent,
                                        shape = RoundedCornerShape(11.dp),
                                        icon = item.icon,
                                        iconTint = Color.White,
                                        useScallopBadge = false
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        Text(
                                            item.usage,
                                            fontSize = 11.5.sp,
                                            lineHeight = 15.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        onClick = { onTryTool(item.target) },
                                        shape = CircleShape,
                                        color = item.accent
                                    ) {
                                        Text(
                                            text = "Try It Now",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Back") }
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
