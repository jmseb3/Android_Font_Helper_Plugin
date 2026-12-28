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
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import com.intellij.ide.BrowserUtil
import com.wonddak.fonthelper.setting.FontMatchSettingsService
import com.wonddak.fonthelper.setting.FontWebsite

@Composable
internal fun FontWebsitesDialog(
    onDismiss: () -> Unit,
    onImportUrl: (String) -> Unit,
    urlOnly: Boolean = false,
) {
    DialogWindow(
        onCloseRequest = onDismiss,
        title = if (urlOnly) "Download Font from URL" else "Font Websites",
        state = rememberDialogState(size = if (urlOnly) DpSize(480.dp, 240.dp) else DpSize(640.dp, 580.dp)),
    ) {
        FontWebsitesContent(onDismiss, onImportUrl, urlOnly)
    }
}

@Composable
internal fun FontWebsitesContent(
    onDismiss: () -> Unit,
    onImportUrl: (String) -> Unit,
    urlOnly: Boolean,
) {
    val service = remember { FontMatchSettingsService.getInstance() }
    var websites by remember { mutableStateOf(service.customWebsites()) }
    var editing by remember { mutableStateOf(false) }
    var previous by remember { mutableStateOf<FontWebsite?>(null) }
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var directUrl by remember { mutableStateOf("") }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!urlOnly) {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    item { Text("Free Font Websites", style = MaterialTheme.typography.subtitle1) }
                    items(FontWebsite.builtIn) { website -> WebsiteRow(website) }
                    item { Text("Custom Websites", style = MaterialTheme.typography.subtitle1) }
                    items(websites) { website ->
                        WebsiteRow(website) {
                            TextButton(onClick = {
                                previous = website
                                name = website.name
                                url = website.url
                                editing = true
                            }) { Text("Edit") }
                            TextButton(onClick = {
                                service.deleteWebsite(website)
                                websites = service.customWebsites()
                                if (previous == website) editing = false
                            }) { Text("Delete") }
                        }
                    }
                }
                if (editing) {
                    OutlinedTextField(name, { name = it }, label = { Text("Website Name") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(url, { url = it }, label = { Text("Website URL") }, singleLine = true,
                        isError = url.isNotBlank() && !FontWebsite.isValidUrl(url), modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { editing = false }) { Text("Cancel") }
                        Button(
                            enabled = name.isNotBlank() && FontWebsite.isValidUrl(url),
                            onClick = {
                                service.saveWebsite(previous, name, url)
                                websites = service.customWebsites()
                                editing = false
                            },
                        ) { Text("Save") }
                    }
                }
            }
            Text("Enter a direct HTTP(S) link to a TTF, OTF or ZIP file.", style = MaterialTheme.typography.body2)
            OutlinedTextField(
                directUrl, { directUrl = it }, label = { Text("Direct TTF, OTF or ZIP URL") },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                isError = directUrl.isNotBlank() && !FontWebsite.isValidUrl(directUrl),
            )
            if (directUrl.isNotBlank() && !FontWebsite.isValidUrl(directUrl)) {
                Text("Enter a valid HTTP or HTTPS URL.", color = MaterialTheme.colors.error, style = MaterialTheme.typography.caption)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Close") }
                Button(onClick = { onImportUrl(directUrl.trim()) }, enabled = FontWebsite.isValidUrl(directUrl)) {
                    Text("Download")
                }
                if (!urlOnly) Button(onClick = {
                    previous = null
                    name = ""
                    url = ""
                    editing = true
                }) { Text("Add Website") }
            }
        }
    }
}

@Composable
private fun WebsiteRow(website: FontWebsite, actions: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(website.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(website.url, style = MaterialTheme.typography.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        actions()
        TextButton(
            onClick = { BrowserUtil.browse(website.url) },
            enabled = FontWebsite.isValidUrl(website.url),
        ) { Text("Open in Browser") }
    }
}
