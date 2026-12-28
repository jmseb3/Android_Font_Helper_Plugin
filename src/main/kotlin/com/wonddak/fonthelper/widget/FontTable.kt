package com.wonddak.fonthelper.widget

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.*
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Surface
import androidx.compose.material.Tab
import androidx.compose.material.TabRow
import androidx.compose.material.Text
import androidx.compose.material.TextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragData
import androidx.compose.ui.draganddrop.dragData
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.intellij.openapi.project.Project
import com.wonddak.fonthelper.model.FontType
import com.wonddak.fonthelper.theme.icon.Folder
import com.wonddak.fonthelper.theme.icon.FontHelperIcons
import com.wonddak.fonthelper.util.FontUtil
import com.wonddak.fonthelper.util.IdeFileChooserUtil

@Composable
fun FontTable(
    project: Project,
    normalFontList: List<FontType.Normal?>,
    italicFontList: List<FontType.Italic?>,
    updateNormalFontList: (Int, String) -> Unit,
    updateItalicFontList: (Int, String) -> Unit,
) {
    val normalCount = normalFontList.count { it != null }
    val italicCount = italicFontList.count { it != null }
    var showItalic by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "${normalCount + italicCount} / ${normalFontList.size + italicFontList.size} files added",
            style = MaterialTheme.typography.body2,
        )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 640.dp) {
                WideFontTable(
                    project, normalFontList, italicFontList, normalCount, italicCount,
                    updateNormalFontList, updateItalicFontList,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TabRow(
                        selectedTabIndex = if (showItalic) 1 else 0,
                        backgroundColor = MaterialTheme.colors.surface,
                        contentColor = MaterialTheme.colors.onSurface,
                    ) {
                        Tab(
                            selected = !showItalic,
                            onClick = { showItalic = false },
                            text = { Text("Normal ($normalCount)") },
                        )
                        Tab(
                            selected = showItalic,
                            onClick = { showItalic = true },
                            text = { Text("Italic ($italicCount)", fontStyle = FontStyle.Italic) },
                        )
                    }
                    key(showItalic) {
                        val fonts = if (showItalic) italicFontList else normalFontList
                        val updateFont = if (showItalic) updateItalicFontList else updateNormalFontList
                        fonts.forEachIndexed { index, font ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = FontUtil.getWeightTextByIndex(index),
                                    style = MaterialTheme.typography.body2,
                                    fontWeight = FontWeight((index + 1) * 100),
                                )
                                FontBox(project, Modifier.fillMaxWidth(), font?.path.orEmpty()) {
                                    updateFont(index, it)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WideFontTable(
    project: Project,
    normalFontList: List<FontType.Normal?>,
    italicFontList: List<FontType.Italic?>,
    normalCount: Int,
    italicCount: Int,
    updateNormalFontList: (Int, String) -> Unit,
    updateItalicFontList: (Int, String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val gap = 12.dp
        val labelWidth = 92.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(labelWidth))
            Text(
                text = "${FontUtil.NORMAL} ($normalCount)",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                fontStyle = FontStyle.Normal,
                style = MaterialTheme.typography.subtitle2
            )
            Text(
                text = "${FontUtil.ITALIC} ($italicCount)",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                fontStyle = FontStyle.Italic,
                style = MaterialTheme.typography.subtitle2
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            repeat(9) { index ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = FontUtil.getWeightTextByIndex(index),
                        modifier = Modifier.width(labelWidth),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight((index + 1) * 100),
                        style = MaterialTheme.typography.body2
                    )
                    FontBox(
                        project = project,
                        modifier = Modifier.weight(1f),
                        path = normalFontList[index]?.path ?: "",
                        onNewPath = { updateNormalFontList(index, it) }
                    )
                    FontBox(
                        project = project,
                        modifier = Modifier.weight(1f),
                        path = italicFontList[index]?.path ?: "",
                        onNewPath = { updateItalicFontList(index, it) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
private fun FontBox(
    project: Project,
    modifier: Modifier,
    path: String,
    onNewPath: (path: String) -> Unit
) {
    val latestOnNewPath by rememberUpdatedState(onNewPath)
    val callback = remember(path) {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                // Parse received data
                val data = event.dragData()
                if (data is DragData.FilesList) {
                    val newPath = collectDroppedFontFiles(data.readFiles()).firstOrNull()?.path ?: return false
                    if (!isSameFontFile(path, newPath)) {
                        latestOnNewPath(newPath)
                    }
                    return true
                }
                return false
            }
        }
    }

    TooltipArea(
        modifier = modifier,
        tooltip = {
            Surface(shape = MaterialTheme.shapes.small, elevation = 4.dp) {
                Text(
                    text = path.ifEmpty { "Choose or drop a TTF or OTF file" },
                    modifier = Modifier.widthIn(max = 480.dp).padding(8.dp),
                    style = MaterialTheme.typography.body2,
                )
            }
        },
    ) {
        TextField(
            value = path.substringAfterLast('/').substringAfterLast('\\'),
            onValueChange = {},
            readOnly = true,
            modifier = Modifier.fillMaxWidth()
                .dragAndDropTarget(
                    shouldStartDragAndDrop = { event ->
                        return@dragAndDropTarget true
                    }, target = callback
                ),
            singleLine = true,
            trailingIcon = {
                if (path.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            onNewPath("")
                        }
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = "Remove font file")
                    }
                } else {
                    IconButton(
                        onClick = {
                            IdeFileChooserUtil.chooseSingleFontFile(
                                project = project,
                            ) { newPath ->
                                if (!isSameFontFile(path, newPath)) {
                                    latestOnNewPath(newPath)
                                }
                            }
                        }
                    ) {
                        Icon(FontHelperIcons.Folder, contentDescription = "Choose font file")
                    }
                }
            }
        )
    }
}

private fun isSameFontFile(currentPath: String, newPath: String): Boolean {
    if (newPath.isBlank()) return true
    if (currentPath == newPath) return true
    return false
}
