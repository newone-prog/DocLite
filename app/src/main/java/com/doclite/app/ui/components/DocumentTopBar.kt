package com.doclite.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.doclite.app.model.DocumentMetadata
import com.doclite.app.model.DocumentType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentTopBar(
    metadata: DocumentMetadata?,
    onBack: () -> Unit,
    onToggleSearch: () -> Unit,
    onJumpPage: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onOpenWith: () -> Unit,
    onShowInfo: () -> Unit,
    onOpenPdfTools: (() -> Unit)? = null,
    onStartSlideshow: (() -> Unit)? = null,
    onAddSplitDocument: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    TopAppBar(
        modifier = modifier,
        title = {
            if (metadata != null) {
                val (badgeColor, badgeShape, badgeIcon, useScallop, shortLabel) = when (metadata.type) {
                    DocumentType.PDF -> DocBadgeSpec(Color(0xFFE53935), CircleShape, Icons.Default.PictureAsPdf, true, "PDF")
                    DocumentType.WORD -> DocBadgeSpec(Color(0xFF4285F4), RoundedCornerShape(11.dp), Icons.Default.Description, false, "DOC")
                    DocumentType.EXCEL -> DocBadgeSpec(Color(0xFF34A853), CircleShape, Icons.Default.TableChart, true, "XLS")
                    DocumentType.POWERPOINT -> DocBadgeSpec(Color(0xFFFB8C00), RoundedCornerShape(11.dp), Icons.Default.Slideshow, false, "PPT")
                    DocumentType.TEXT -> DocBadgeSpec(Color(0xFF5E6AD2), CircleShape, Icons.AutoMirrored.Filled.Article, false, "TXT")
                    DocumentType.UNKNOWN -> DocBadgeSpec(Color(0xFF5E6AD2), CircleShape, Icons.AutoMirrored.Filled.Article, false, "DOC")
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ExpressiveHeroTile(
                        size = 34.dp,
                        bgColor = badgeColor,
                        shape = badgeShape,
                        icon = badgeIcon,
                        iconTint = Color.White,
                        useScallopBadge = useScallop
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = metadata.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = shortLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            maxLines = 1
                        )
                    }
                }
            } else {
                Text("DocLite", fontWeight = FontWeight.Bold)
            }
        },
        navigationIcon = {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier
                    .padding(start = 6.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { onBack() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        },
        actions = {
            if (onStartSlideshow != null) {
                IconButton(onClick = onStartSlideshow) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Start Slideshow",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            ThemeToggleButton()

            if (metadata?.type != DocumentType.PDF) {
                IconButton(onClick = onToggleSearch) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search"
                    )
                }
            }

            if (metadata?.type == DocumentType.PDF ||
                metadata?.type == DocumentType.EXCEL ||
                metadata?.type == DocumentType.POWERPOINT
            ) {
                IconButton(onClick = onJumpPage) {
                    Icon(
                        imageVector = Icons.Default.SwapVert,
                        contentDescription = "Jump"
                    )
                }
            }

            if (onAddSplitDocument != null) {
                IconButton(onClick = onAddSplitDocument) {
                    Icon(
                        imageVector = Icons.Default.Splitscreen,
                        contentDescription = "Dual Document Mode"
                    )
                }
            }

            // M3 Expressive + Soft Liquid Glass 3-dots overflow menu
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options"
                    )
                }

                MaterialTheme(
                    shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(24.dp))
                ) {
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier
                            .width(236.dp)
                            .liquidGlass(shape = RoundedCornerShape(24.dp), elevation = 14.dp)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
                    ) {
                        if (onOpenPdfTools != null) {
                            DropdownMenuItem(
                                text = {
                                    ExpressiveMenuRow(
                                        icon = Icons.Default.Edit,
                                        badgeColor = Color(0xFF6366F1),
                                        badgeShape = CircleShape,
                                        useScallop = true,
                                        title = "PDF Tools (Beta)",
                                        subtitle = "Organise, merge, split, compress"
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onOpenPdfTools()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                ExpressiveMenuRow(
                                    icon = Icons.Default.Share,
                                    badgeColor = Color(0xFF4285F4),
                                    badgeShape = RoundedCornerShape(12.dp),
                                    useScallop = false,
                                    title = "Share",
                                    subtitle = "Send document file"
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onShare()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                ExpressiveMenuRow(
                                    icon = Icons.Default.Print,
                                    badgeColor = Color(0xFF34A853),
                                    badgeShape = CircleShape,
                                    useScallop = true,
                                    title = "Print",
                                    subtitle = "System print service"
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onPrint()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                ExpressiveMenuRow(
                                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                                    badgeColor = Color(0xFFFB8C00),
                                    badgeShape = RoundedCornerShape(12.dp),
                                    useScallop = false,
                                    title = "Open with...",
                                    subtitle = "Use external app"
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onOpenWith()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                ExpressiveMenuRow(
                                    icon = Icons.Default.Info,
                                    badgeColor = Color(0xFF5E6AD2),
                                    badgeShape = CircleShape,
                                    useScallop = false,
                                    title = "Document Info",
                                    subtitle = "Size, format & details"
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onShowInfo()
                            }
                        )
                    }
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent
        )
    )
}

private data class DocBadgeSpec(
    val color: Color,
    val shape: Shape,
    val icon: ImageVector,
    val useScallop: Boolean,
    val shortLabel: String
)
