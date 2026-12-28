package com.wonddak.fonthelper.widget

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.TextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun InputRow(
    title: String,
    text: String,
    onValueChange: (text: String) -> Unit,
    labelAction: (@Composable () -> Unit)? = null,
    otherContent: @Composable RowScope.() -> Unit = {}
) {
    LabelContent(
        title = title,
        labelAction = labelAction,
    ) {
        TextField(
            value = text,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = {
                Text(title)
            },
            trailingIcon = if (text.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = {
                                onValueChange("")
                            }
                        ) {
                            Icon(Icons.Default.Clear, "Clear $title")
                        }
                    }
                } else {
                    null
                }
        )
        otherContent()
    }
}
