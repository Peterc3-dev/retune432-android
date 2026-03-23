package com.retune432.app.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun FileChip(name: String, onRemove: () -> Unit) {
    InputChip(
        selected = true,
        onClick = {},
        label = { Text(name, style = MaterialTheme.typography.bodySmall) },
        trailingIcon = {
            IconButton(onClick = onRemove, modifier = Modifier.size(16.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp))
            }
        }
    )
}
