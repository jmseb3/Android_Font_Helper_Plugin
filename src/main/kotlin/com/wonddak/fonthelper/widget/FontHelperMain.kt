package com.wonddak.fonthelper.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Tab
import androidx.compose.material.TabRow
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.wonddak.fonthelper.model.FontData
import com.wonddak.fonthelper.model.ModuleData
import com.wonddak.fonthelper.setting.FontMatchSettingsService
import com.wonddak.fonthelper.theme.WidgetTheme
import com.wonddak.fonthelper.util.FontSlotKey
import com.wonddak.fonthelper.util.DirectFontDownload
import com.wonddak.fonthelper.util.FontUtil
import com.wonddak.fonthelper.util.GoogleFontsUtil
import com.wonddak.fonthelper.util.IdeFileChooserUtil
import com.wonddak.fonthelper.util.GoogleFileSelectionState
import com.wonddak.fonthelper.util.ImportConflictSelectionState
import com.wonddak.fonthelper.util.PackageNameResolver
import com.wonddak.fonthelper.util.applyImportedFonts
import com.wonddak.fonthelper.util.prepareGoogleFontSelectionResult
import com.wonddak.fonthelper.util.prepareZipImportResult
import com.wonddak.fonthelper.util.removeManagedDownloadedPaths
import com.wonddak.fonthelper.util.resolveDownloadedAssignments
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun FontHelperMain(
    project: Project,
    moduleList: List<ModuleData>,
    onRefreshModules: () -> Unit,
) {
    WidgetTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            val scope = rememberCoroutineScope()
            var fontData by rememberSaveable { mutableStateOf(FontData()) }
            var showGoogleFontsDialog by remember { mutableStateOf(false) }
            var showFavoritesDialog by remember { mutableStateOf(false) }
            var showWebsitesDialog by remember { mutableStateOf(false) }
            var showUrlDialog by remember { mutableStateOf(false) }
            var operation by remember { mutableStateOf<String?>(null) }
            var statusMessage by remember { mutableStateOf<String?>(null) }
            var statusError by remember { mutableStateOf(false) }
            var conflictSelectionState by remember { mutableStateOf<ImportConflictSelectionState?>(null) }
            var googleFileSelectionState by remember { mutableStateOf<GoogleFileSelectionState?>(null) }
            var packageNameTouchedByUser by rememberSaveable { mutableStateOf(false) }
            var autoRenameClassFromGoogle by rememberSaveable { mutableStateOf(true) }
            var selectedTab by rememberSaveable { mutableStateOf(MainContentTab.SETUP) }
            val setupScroll = rememberScrollState()
            val fontsScroll = rememberScrollState()

            fun runOperation(label: String, failure: String, action: suspend () -> Unit) {
                if (operation != null) return
                operation = label
                statusMessage = null
                statusError = false
                scope.launch {
                    try {
                        action()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        statusMessage = "$failure: ${e.message ?: "Unknown error"}"
                        statusError = true
                    } finally {
                        operation = null
                    }
                }
            }

            LaunchedEffect(moduleList) {
                val selected = fontData.selectedModule
                val current = moduleList.firstOrNull { selected != null && it.path == selected.path && it.isCMP == selected.isCMP }
                    ?: moduleList.firstOrNull()
                if (current != selected) fontData = fontData.copy(selectedModule = current)
            }
            LaunchedEffect(fontData.selectedModule) {
                val module = fontData.selectedModule ?: return@LaunchedEffect
                if (packageNameTouchedByUser) return@LaunchedEffect
                try {
                    val resolved = PackageNameResolver.resolve(module)
                    if (fontData.selectedModule == module && !packageNameTouchedByUser) {
                        fontData = fontData.copy(packageName = resolved.orEmpty())
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    statusMessage = "Package detection failed: ${e.message ?: "Unknown error"}"
                    statusError = true
                }
            }

            val clearCacheAction: () -> Unit = {
                val cachedAssignments = fontData.totalFontPath.count { GoogleFontsUtil.isManagedDownloadedFile(it.path) }
                val answer = Messages.showYesNoDialog(
                    project,
                    "Clear shared download files (Google Fonts, ZIP extracts, URL downloads and working copies of applied favorites)?\n\n" +
                        "$cachedAssignments assigned font files in this project will be removed from the selection. Other open projects using these files may need to re-import them.\n\n" +
                        "Saved favorites, websites, original local files and generated project files are preserved.",
                    "Clear Download Cache",
                    "Clear Download Cache",
                    "Cancel",
                    Messages.getWarningIcon(),
                )
                if (answer == Messages.YES) {
                    runOperation("Clearing download cache...", "Clear cache failed") {
                        val deleted = GoogleFontsUtil.clearDownloadedCache()
                        fontData = removeManagedDownloadedPaths(fontData)
                        statusMessage = "Download cache cleared. $deleted items deleted; saved favorites preserved."
                    }
                }
            }
            val importZipAction: () -> Unit = {
                IdeFileChooserUtil.chooseSingleZipFile(project) { pickedPath ->
                    runOperation("Importing ZIP...", "ZIP import failed") {
                        val downloaded = GoogleFontsUtil.importFontsFromZip(File(pickedPath))
                        val settings = FontMatchSettingsService.getInstance().state
                        val result = prepareZipImportResult(fontData, downloaded, settings)
                        fontData = result.updatedFontData
                        conflictSelectionState = result.conflictSelectionState
                        statusMessage = result.message
                    }
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(
                        modifier = Modifier.weight(1f).widthIn(max = 920.dp).fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TabRow(
                            selectedTabIndex = selectedTab.ordinal,
                            backgroundColor = MaterialTheme.colors.surface,
                            contentColor = MaterialTheme.colors.primary,
                        ) {
                            MainContentTab.entries.forEach { tab ->
                                Tab(
                                    selected = selectedTab == tab,
                                    onClick = { if (operation == null) selectedTab = tab },
                                    text = { Text(tab.label) },
                                    unselectedContentColor = MaterialTheme.colors.onSurface.copy(alpha = 0.75f),
                                )
                            }
                        }
                        if (moduleList.isNotEmpty()) {
                            when (selectedTab) {
                                MainContentTab.SETUP -> SetupTabContent(
                                    project = project,
                                    moduleList = moduleList,
                                    fontData = fontData,
                                    setupScroll = setupScroll,
                                    onPackageTouched = { if (operation == null) packageNameTouchedByUser = true },
                                    onFontDataChange = { if (operation == null) fontData = it },
                                    onRefreshModules = {
                                        runOperation("Refreshing modules...", "Module refresh failed") {
                                            withFrameNanos { }
                                            onRefreshModules()
                                            statusMessage = "Module list refreshed."
                                        }
                                    },
                                    onAutoDetectPackage = {
                                        val module = fontData.selectedModule
                                        if (module != null) {
                                            runOperation("Detecting package...", "Package detection failed") {
                                                val resolved = PackageNameResolver.resolve(module)
                                                    ?: error("No package detected. Enter one manually.")
                                                if (fontData.selectedModule == module) {
                                                    fontData = fontData.copy(packageName = resolved)
                                                    packageNameTouchedByUser = false
                                                    statusMessage = "Package detected: $resolved"
                                                }
                                            }
                                        }
                                    },
                                )
                                MainContentTab.FONTS -> FontsTabContent(
                                    project = project,
                                    fontData = fontData,
                                    fontsScroll = fontsScroll,
                                    busy = operation != null,
                                    onFontDataChange = { if (operation == null) fontData = it },
                                    onClearCache = clearCacheAction,
                                    onImportZip = importZipAction,
                                    onDropFonts = { files ->
                                        if (operation == null) {
                                            val result = prepareZipImportResult(
                                                fontData, files, FontMatchSettingsService.getInstance().state,
                                                sourceLabel = "Font files", defaultSingleFont = true,
                                            )
                                            fontData = result.updatedFontData
                                            conflictSelectionState = result.conflictSelectionState
                                            statusMessage = result.message
                                            statusError = files.isEmpty()
                                        }
                                    },
                                    onOpenGoogleFonts = { showGoogleFontsDialog = true },
                                    onOpenUrl = { showUrlDialog = true },
                                    onOpenFavorites = { showFavoritesDialog = true },
                                    onOpenWebsites = { showWebsitesDialog = true },
                                    onSaveFavorite = {
                                        val snapshot = fontData
                                        runOperation("Saving favorite...", "Save favorite failed") {
                                            val favorite = withContext(Dispatchers.IO) {
                                                FontMatchSettingsService.getInstance().saveFavorite(snapshot)
                                            }
                                            statusMessage = "\"${favorite.className}\" saved to favorites."
                                        }
                                    },
                                )
                            }
                        } else {
                            NoModuleContent(onRefreshModules = onRefreshModules)
                        }
                    }
                    val generationIssue = if (moduleList.isEmpty()) "Select a module after Gradle sync." else fontData.generationIssue()
                    FontHelperFooter(
                        busy = operation != null,
                        statusMessage = statusMessage,
                        statusError = statusError,
                        generationIssue = generationIssue,
                        canClear = fontData.totalFontPath.isNotEmpty(),
                        onClear = {
                            fontData = fontData.clearAllFont()
                            statusMessage = "Font assignments cleared."
                            statusError = false
                        },
                        onGenerate = {
                            val snapshot = fontData
                            runOperation("Generating font family...", "Generation failed") {
                                withFrameNanos { }
                                val path = withContext(Dispatchers.IO) {
                                    FontUtil.makeFontFamilyFile(project, snapshot)
                                }
                                statusMessage = "Generated ${File(path).name} with ${snapshot.totalFontPath.size} font files."
                            }
                        },
                    )
                }

                if (showFavoritesDialog) {
                    FavoriteFontsDialog(
                        current = fontData,
                        onDismiss = { showFavoritesDialog = false },
                        onApply = { favorite ->
                            showFavoritesDialog = false
                            val snapshot = fontData
                            runOperation("Applying favorite...", "Apply favorite failed") {
                                fontData = withContext(Dispatchers.IO) {
                                    FontMatchSettingsService.getInstance().applyFavorite(snapshot, favorite)
                                }
                                statusMessage = "\"${favorite.className}\" applied from favorites."
                            }
                        },
                    )
                }

                if (showWebsitesDialog || showUrlDialog) {
                    FontWebsitesDialog(
                        urlOnly = showUrlDialog,
                        onDismiss = { showWebsitesDialog = false; showUrlDialog = false },
                        onImportUrl = { url ->
                            showWebsitesDialog = false
                            showUrlDialog = false
                            runOperation("Downloading font URL...", "URL import failed") {
                                val downloaded = DirectFontDownload.importFonts(url)
                                val settings = FontMatchSettingsService.getInstance().state
                                val result = prepareZipImportResult(
                                    fontData, downloaded.files, settings,
                                    sourceLabel = "URL", defaultSingleFont = downloaded.singleFont,
                                )
                                fontData = result.updatedFontData
                                conflictSelectionState = result.conflictSelectionState
                                statusMessage = result.message
                            }
                        },
                    )
                }

                if (showGoogleFontsDialog) {
                    GoogleFontsImportDialog(
                        autoRenameClassName = autoRenameClassFromGoogle,
                        onAutoRenameClassNameChange = { autoRenameClassFromGoogle = it },
                        onDismiss = { showGoogleFontsDialog = false },
                        onImport = { family ->
                            showGoogleFontsDialog = false
                            runOperation("Loading \"$family\" file list...", "Google Fonts import failed") {
                                val settings = FontMatchSettingsService.getInstance().state
                                val refs = GoogleFontsUtil.fetchFamilyFontFileRefs(family)
                                val result = prepareGoogleFontSelectionResult(family, refs, settings)
                                when {
                                    result.selectionState != null -> {
                                        googleFileSelectionState = result.selectionState
                                        statusMessage = result.message
                                    }
                                    result.autoSelectedBySlot.isNotEmpty() -> {
                                        operation = "Downloading \"$family\"..."
                                        val downloadedByUrl = GoogleFontsUtil.downloadFamilyFontRefs(
                                            family = family,
                                            refs = result.autoSelectedBySlot.values.distinctBy { it.url },
                                        )
                                        val assignments = resolveDownloadedAssignments(result.autoSelectedBySlot, downloadedByUrl)
                                        fontData = applyImportedFontsWithOptionalRename(fontData, assignments, autoRenameClassFromGoogle, family)
                                        statusMessage = "\"$family\" imported. ${assignments.size} variants mapped."
                                    }
                                    else -> statusMessage = result.message
                                }
                            }
                        },
                    )
                }
                googleFileSelectionState?.let { state ->
                    GoogleFileSelectionDialog(
                        state = state,
                        onDismiss = { googleFileSelectionState = null },
                        onApply = { selectedBySlot ->
                            googleFileSelectionState = null
                            runOperation("Downloading selected files from \"${state.family}\"...", "Google Fonts download failed") {
                                val allSelections = state.autoSelectedBySlot + selectedBySlot
                                val downloadedByUrl = GoogleFontsUtil.downloadFamilyFontRefs(
                                    family = state.family,
                                    refs = allSelections.values.distinctBy { it.url },
                                )
                                val assignments = resolveDownloadedAssignments(allSelections, downloadedByUrl)
                                fontData = applyImportedFontsWithOptionalRename(fontData, assignments, autoRenameClassFromGoogle, state.family)
                                statusMessage = "\"${state.family}\" imported. ${assignments.size} variants mapped."
                            }
                        },
                    )
                }
                conflictSelectionState?.let { state ->
                    ImportConflictDialog(
                        state = state,
                        onDismiss = {
                            conflictSelectionState = null
                            statusMessage = "Font import canceled."
                            statusError = false
                        },
                        onApply = { selections ->
                            fontData = applyImportedFonts(state.currentFontData, selections)
                            statusMessage = "${state.sourceLabel} conflict selections applied. ${selections.size} slots updated."
                            statusError = false
                            conflictSelectionState = null
                        },
                    )
                }

                operation?.let { label ->
                    Box(
                        modifier = Modifier.fillMaxSize()
                            .background(MaterialTheme.colors.surface.copy(alpha = 0.86f))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator()
                            Text(label, style = MaterialTheme.typography.body2)
                        }
                    }
                }
            }
        }
    }
}

internal enum class MainContentTab(val label: String) {
    SETUP("Setup"),
    FONTS("Fonts"),
}

internal fun String.toSafeClassName(): String {
    val parts = trim()
        .split(Regex("[^A-Za-z0-9]+"))
        .filter { it.isNotBlank() }
    if (parts.isEmpty()) return ""
    val merged = parts.joinToString("") { part ->
        part.lowercase().replaceFirstChar { c -> c.uppercase() }
    }
    return if (merged.firstOrNull()?.isDigit() == true) "Font$merged" else merged
}

private fun applyImportedFontsWithOptionalRename(
    current: FontData,
    assignments: Map<FontSlotKey, File>,
    autoRenameClassName: Boolean,
    familyName: String,
): FontData {
    val updated = applyImportedFonts(current, assignments)
    if (!autoRenameClassName || assignments.isEmpty()) {
        return updated
    }
    return updated.copy(fileName = familyName.toSafeClassName())
}
