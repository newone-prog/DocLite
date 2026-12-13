package com.doclite.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Splitscreen
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.painterResource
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
    onConvertToPdf: (() -> Unit)? = null,
    onStartSlideshow: (() -> Unit)? = null,
    onAddSplitDocument: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    TopAppBar(
        modifier = modifier,
        title = {
            if (metadata != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Document format badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(metadata.type.badgeColor.copy(alpha = 0.15f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = when (metadata.type) {
                                DocumentType.PDF -> "PDF"
                                DocumentType.WORD -> "DOC"
                                DocumentType.EXCEL -> "XLS"
                                DocumentType.POWERPOINT -> "PPT"
                                DocumentType.TEXT -> "TXT"
                                DocumentType.UNKNOWN -> "DOC"
                            },
                            color = metadata.type.badgeColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = metadata.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Text("DocLite")
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back"
                )
            }
        },
        actions = {
            // Slideshow button (when presentation)
            if (onStartSlideshow != null) {
                IconButton(onClick = onStartSlideshow) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Start Slideshow",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Instant Light / Dark Liquid Glass Theme Toggle
            ThemeToggleButton()

            // Search button (for text-based formats: Word, Excel, PowerPoint, Text)
            if (metadata?.type != DocumentType.PDF) {
                IconButton(onClick = onToggleSearch) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search"
                    )
                }
            }

            // Jump to page/sheet/slide (only for paginated/multi-sheet/multi-slide formats)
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

            // Overflow menu for Share, Print, Info, Open With
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options"
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    if (onConvertToPdf != null) {
                        DropdownMenuItem(
                            text = { Text("Convert to PDF") },
                            leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onConvertToPdf()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Share") },
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onShare()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Print") },
                        leadingIcon = { Icon(Icons.Default.Print, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onPrint()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Open with...") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenWith()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Document Info") },
                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onShowInfo()
                        }
                    )
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent
        )
    )
}
