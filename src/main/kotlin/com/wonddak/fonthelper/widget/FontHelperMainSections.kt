package com.wonddak.fonthelper.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Button
import androidx.compose.material.Checkbox
import androidx.compose.material.Icon
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.ScrollState
import com.intellij.openapi.project.Project
import com.wonddak.fonthelper.model.FontData
import com.wonddak.fonthelper.model.ModuleData
import java.io.File

@Composable
internal fun SetupTabContent(
    project: Project,
    moduleList: List<ModuleData>,
    fontData: FontData,
    setupScroll: ScrollState,
    onPackageTouched: () -> Unit,
    onFontDataChange: (FontData) -> Unit,
    onRefreshModules: () -> Unit,
    onAutoDetectPackage: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(setupScroll),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            elevation = 1.dp,
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(text = "Project Settings", style = MaterialTheme.typography.subtitle1)
                ModuleSpinner(
                    moduleList = moduleList,
                    selectedModule = fontData.selectedModule,
                    labelAction = {
                        TextButton(onClick = onRefreshModules) { Text("Refresh") }
                    },
                    updateModule = { module -> onFontDataChange(fontData.copy(selectedModule = module)) },
                )
                InputRow(
                    title = "Font Class Name",
                    text = fontData.fileName,
                    onValueChange = { onFontDataChange(fontData.copy(fileName = it)) },
                )
                InputRow(
                    title = "Package Name",
                    text = fontData.packageName,
                    onValueChange = {
                        onPackageTouched()
                        onFontDataChange(fontData.copy(packageName = it))
                    },
                    labelAction = {
                        TextButton(onClick = onAutoDetectPackage) { Text("Auto Detect") }
                    },
                )

                if (fontData.selectedModule?.isCMP == false) {
                    LabelContent("Use Kotlin Path") {
                        Checkbox(
                            checked = fontData.useKotlinPath,
                            onCheckedChange = { onFontDataChange(fontData.copy(useKotlinPath = it)) },
                        )
                    }
                }
                LabelContent("Class Path Preview") {
                    val classPath = fontData.previewClassPath()
                    val previewPath = remember(project.basePath, classPath) {
                        projectRelativePath(project.basePath, classPath)
                    }
                    Text(
                        text = previewPath,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = MaterialTheme.colors.onSurface.copy(alpha = 0.06f),
                                shape = MaterialTheme.shapes.small,
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.caption,
                    )
                }
            }
        }
    }
}

@Composable
internal fun FontsTabContent(
    project: Project,
    fontData: FontData,
    fontsScroll: ScrollState,
    busy: Boolean,
    onFontDataChange: (FontData) -> Unit,
    onClearCache: () -> Unit,
    onImportZip: () -> Unit,
    onDropFonts: (List<File>) -> Unit,
    onOpenGoogleFonts: () -> Unit,
    onOpenUrl: () -> Unit,
    onSaveFavorite: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenWebsites: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(fontsScroll),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            elevation = 1.dp,
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FontImportActions(
                    enabled = !busy,
                    canSave = fontData.fileName.isNotBlank() && fontData.totalFontPath.isNotEmpty(),
                    onImportZip = onImportZip,
                    onOpenGoogleFonts = onOpenGoogleFonts,
                    onOpenUrl = onOpenUrl,
                    onOpenWebsites = onOpenWebsites,
                    onOpenFavorites = onOpenFavorites,
                    onSaveFavorite = onSaveFavorite,
                    onClearCache = onClearCache,
                )
                DragDropFiles(
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    onImport = onDropFonts,
                )
                FontTable(
                    project = project,
                    normalFontList = fontData.normalFontPath,
                    italicFontList = fontData.italicFontPath,
                    updateNormalFontList = { index, path ->
                        onFontDataChange(
                            fontData.updateNormalFont(
                                index,
                                path
                            )
                        )
                    },
                    updateItalicFontList = { index, path ->
                        onFontDataChange(
                            fontData.updateItalicFont(
                                index,
                                path
                            )
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun FontImportActions(
    enabled: Boolean,
    canSave: Boolean,
    onImportZip: () -> Unit,
    onOpenGoogleFonts: () -> Unit,
    onOpenUrl: () -> Unit,
    onOpenWebsites: () -> Unit,
    onOpenFavorites: () -> Unit,
    onSaveFavorite: () -> Unit,
    onClearCache: () -> Unit,
) {
    var addMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val narrow = maxWidth < 250.dp
        val addButton: @Composable (Modifier) -> Unit = { modifier ->
            Box(modifier) {
                Button(onClick = { addMenu = true }, enabled = enabled) {
                    Text("Add Fonts ▾")
                }
                DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                    DropdownMenuItem(onClick = { addMenu = false; onImportZip() }) {
                        Text("Import ZIP", color = MaterialTheme.colors.onSurface)
                    }
                    DropdownMenuItem(onClick = { addMenu = false; onOpenGoogleFonts() }) {
                        Text("Google Fonts (Beta)", color = MaterialTheme.colors.onSurface)
                    }
                    DropdownMenuItem(onClick = { addMenu = false; onOpenUrl() }) {
                        Text("Download from URL", color = MaterialTheme.colors.onSurface)
                    }
                    DropdownMenuItem(onClick = { addMenu = false; onOpenWebsites() }) {
                        Text("Browse Font Websites", color = MaterialTheme.colors.onSurface)
                    }
                }
            }
        }
        val moreButton: @Composable () -> Unit = {
            Box {
                IconButton(onClick = { moreMenu = true }, enabled = enabled) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More font actions")
                }
                DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                    DropdownMenuItem(enabled = canSave, onClick = { moreMenu = false; onSaveFavorite() }) {
                        Text("Save Favorite")
                    }
                    DropdownMenuItem(onClick = { moreMenu = false; onClearCache() }) { Text("Clear Download Cache") }
                }
            }
        }
        if (narrow) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                addButton(Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = onOpenFavorites, enabled = enabled, modifier = Modifier.weight(1f)) { Text("Favorites") }
                    moreButton()
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                addButton(Modifier)
                Button(onClick = onOpenFavorites, enabled = enabled) { Text("Favorites") }
                moreButton()
            }
        }
    }
}

internal fun projectRelativePath(projectBase: String?, path: String): String {
    if (projectBase.isNullOrBlank() || !File(path).isAbsolute) return path
    return try {
        val root = File(projectBase).canonicalFile.toPath()
        val target = File(path).canonicalFile.toPath()
        if (target.startsWith(root)) "./" + root.relativize(target).joinToString("/") else path
    } catch (_: java.io.IOException) {
        path
    }
}

@Composable
internal fun NoModuleContent(
    onRefreshModules: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        elevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "No module found. If build/sync just finished, click refresh.",
                style = MaterialTheme.typography.body2,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onRefreshModules) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Text(" Refresh")
                }
            }
        }
    }
}
