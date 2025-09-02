package com.atharva.trafficviolationapp.adapters

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.atharva.trafficviolationapp.models.Violation

@Composable
fun ViolationItem(violation: Violation) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        elevation = CardDefaults.cardElevation(6.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Violation ID
            Text(
                text = "ID: ${violation.id}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Status with color highlight
            Text(
                text = "Status: ${violation.status.uppercase()}",
                style = MaterialTheme.typography.bodyMedium,
                color = when (violation.status) {
                    "pending" -> MaterialTheme.colorScheme.tertiary
                    "verified" -> MaterialTheme.colorScheme.primary
                    "rejected" -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )

            // Media type
            Text(
                text = "Type: ${violation.mediaType}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Created timestamp
            Text(
                text = "Created: ${violation.createdAt.toDate()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Media preview (only image shown for user)
            if (violation.mediaType == "image") {
                Image(
                    painter = rememberAsyncImagePainter(violation.mediaUrl),
                    contentDescription = "Violation image",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .padding(top = 8.dp)
                )
            }
        }
    }
}
