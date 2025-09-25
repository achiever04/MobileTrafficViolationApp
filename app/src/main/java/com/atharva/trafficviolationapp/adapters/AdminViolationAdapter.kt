package com.atharva.trafficviolationapp.adapters

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.atharva.trafficviolationapp.R
import com.atharva.trafficviolationapp.models.Violation
import androidx.compose.foundation.layout.size

@Composable
fun AdminViolationItem(
    violation: Violation,
    onVerify: () -> Unit,
    onReject: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        elevation = CardDefaults.cardElevation(6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Violation details
            Text("ID: ${violation.id}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Reporter: ${violation.reporterUid}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "Status: ${violation.status.uppercase()}",
                style = MaterialTheme.typography.bodyMedium,
                color = when (violation.status) {
                    "pending" -> MaterialTheme.colorScheme.tertiary
                    "verified" -> MaterialTheme.colorScheme.primary
                    "rejected" -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )
            Text("Type: ${violation.mediaType}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Created: ${violation.createdAt.toDate()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Spacer(modifier = Modifier.height(8.dp))

            // Media preview
            when (violation.mediaType) {
                "image" -> {
                    violation.mediaBase64?.takeIf { it.isNotBlank() }?.let { base64 ->
                        val imageBitmap = remember(base64) {
                            try {
                                val cleaned = base64.substringAfter(',', base64)
                                val bytes = Base64.decode(cleaned, Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                            } catch (e: Exception) {
                                e.printStackTrace()
                                null
                            }
                        }

                        imageBitmap?.let {
                            Image(bitmap = it, contentDescription = "Violation image", modifier = Modifier.fillMaxWidth().height(200.dp), contentScale = ContentScale.Crop)
                        } ?: Text("Image unavailable", style = MaterialTheme.typography.bodySmall)
                    } ?: Text("No image attached", style = MaterialTheme.typography.bodySmall)
                }

                "video" -> {
                    violation.videoThumbnailBase64?.takeIf { it.isNotBlank() }?.let { thumbBase64 ->
                        val thumbBitmap = remember(thumbBase64) {
                            try {
                                val cleaned = thumbBase64.substringAfter(',', thumbBase64)
                                val bytes = Base64.decode(cleaned, Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                            } catch (e: Exception) {
                                e.printStackTrace()
                                null
                            }
                        }

                        thumbBitmap?.let {
                            Box(modifier = Modifier.fillMaxWidth().height(200.dp)) {
                                Image(bitmap = it, contentDescription = "Violation video thumbnail", modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                                Icon(painter = painterResource(R.drawable.ic_video), contentDescription = "Video indicator", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(48.dp).align(Alignment.Center))
                            }
                        } ?: Text("Video thumbnail unavailable", style = MaterialTheme.typography.bodySmall)
                    } ?: Text("No video attached", style = MaterialTheme.typography.bodySmall)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Action buttons
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Button(onClick = onVerify, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) {
                    Icon(Icons.Default.Check, contentDescription = "Verify")
                    Spacer(Modifier.width(4.dp))
                    Text("Verify")
                }
                Button(onClick = onReject, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                    Icon(Icons.Default.Close, contentDescription = "Reject")
                    Spacer(Modifier.width(4.dp))
                    Text("Reject")
                }
            }
        }
    }
}
