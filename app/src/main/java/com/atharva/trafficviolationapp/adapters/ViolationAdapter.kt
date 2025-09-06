package com.atharva.trafficviolationapp.adapters

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import android.util.Base64
import android.graphics.BitmapFactory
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

            Spacer(modifier = Modifier.height(8.dp))

            // Media preview (only image shown for user)
            if (violation.mediaType == "image") {
                val base64 = violation.mediaBase64
                if (!base64.isNullOrBlank()) {
                    // remember the decoded ImageBitmap so we don't decode every recomposition
                    val imageBitmap = remember(base64) {
                        try {
                            // handle possible "data:image/..;base64,<data>" prefix
                            val cleaned = base64.substringAfter(',', base64)
                            val bytes = Base64.decode(cleaned, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        } catch (e: Exception) {
                            e.printStackTrace()
                            null
                        }
                    }

                    if (imageBitmap != null) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = "Violation image",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .padding(top = 8.dp),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = "Image unavailable",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = "No image attached",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
