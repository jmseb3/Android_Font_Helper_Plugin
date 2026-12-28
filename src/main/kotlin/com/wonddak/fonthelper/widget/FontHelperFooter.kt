package com.wonddak.fonthelper.widget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Button
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun FontHelperFooter(
    busy: Boolean,
    statusMessage: String?,
    statusError: Boolean,
    generationIssue: String?,
    canClear: Boolean,
    onClear: () -> Unit,
    onGenerate: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxWidth(), elevation = 8.dp) {
        Box(contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (statusMessage != null) {
                    Text(
                        text = statusMessage,
                        color = if (statusError) MaterialTheme.colors.error else MaterialTheme.colors.onSurface,
                        style = MaterialTheme.typography.body2,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 88.dp).verticalScroll(rememberScrollState()),
                    )
                }
                if (generationIssue != null) {
                    Text(generationIssue, style = MaterialTheme.typography.caption)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onClear, enabled = !busy && canClear) {
                        Text("Clear All")
                    }
                    Button(onClick = onGenerate, enabled = !busy && generationIssue == null) {
                        Text("Generate")
                    }
                }
            }
        }
    }
}
