package com.wonddak.fonthelper.widget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.Button
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import com.wonddak.fonthelper.model.FontData
import com.wonddak.fonthelper.setting.FavoriteFont
import com.wonddak.fonthelper.setting.FontMatchSettingsService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun FavoriteFontsDialog(
    current: FontData,
    onDismiss: () -> Unit,
    onApply: (FavoriteFont) -> Unit,
) {
    val service = remember { FontMatchSettingsService.getInstance() }
    var favorites by remember { mutableStateOf(service.favorites()) }
    var pendingFavorite by remember { mutableStateOf<FavoriteFont?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    DialogWindow(
        onCloseRequest = { if (!busy) onDismiss() },
        title = "Favorite Fonts",
        state = rememberDialogState(size = DpSize(640.dp, 460.dp)),
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (error != null) Text(error.orEmpty(), color = MaterialTheme.colors.error)
                if (favorites.isEmpty()) Text("No favorite fonts saved.")
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(favorites, key = { it.id }) { favorite ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(favorite.className, style = MaterialTheme.typography.subtitle1)
                                Text(
                                    favorite.files.joinToString(", ") { it.fileName },
                                    style = MaterialTheme.typography.caption,
                                )
                            }
                            TextButton(enabled = !busy && pendingFavorite == null, onClick = {
                                scope.launch {
                                    busy = true
                                    error = null
                                    try {
                                        withContext(Dispatchers.IO) { service.deleteFavorite(favorite) }
                                        favorites = service.favorites()
                                    } catch (e: Exception) {
                                        error = e.message ?: "Failed to delete favorite."
                                    } finally {
                                        busy = false
                                    }
                                }
                            }) { Text("Delete") }
                            Button(enabled = !busy && pendingFavorite == null, onClick = {
                                if (current.fileName.isNotBlank() || current.totalFontPath.isNotEmpty()) {
                                    pendingFavorite = favorite
                                } else {
                                    onApply(favorite)
                                }
                            }) { Text("Apply") }
                        }
                    }
                }
                pendingFavorite?.let { favorite ->
                    Text("Apply \"${favorite.className}\"? This replaces the current class name and ${current.totalFontPath.size} assigned font files.")
                    Text("Your selected module and package settings are kept.", style = MaterialTheme.typography.caption)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { pendingFavorite = null }) { Text("Cancel") }
                        Button(onClick = { onApply(favorite) }) { Text("Replace") }
                    }
                }
                TextButton(onClick = onDismiss, enabled = !busy, modifier = Modifier.align(Alignment.End)) {
                    Text("Close")
                }
            }
        }
    }
}
