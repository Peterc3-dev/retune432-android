package com.retune432.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.retune432.app.util.ConversionResult

@Composable
fun ConversionLogItem(result: ConversionResult) {
    val (icon, color) = when (result.status) {
        ConversionResult.Status.SUCCESS -> Icons.Default.CheckCircle to MaterialTheme.colorScheme.primary
        ConversionResult.Status.SKIPPED -> Icons.Default.SkipNext to MaterialTheme.colorScheme.onSurfaceVariant
        ConversionResult.Status.FAILED -> Icons.Default.Error to MaterialTheme.colorScheme.error
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = result.status.name, tint = color, modifier = Modifier.size(20.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                result.inputName,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                result.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            "${result.durationMs / 1000}s",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
