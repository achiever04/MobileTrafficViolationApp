package com.atharva.trafficviolationapp.activities

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.atharva.trafficviolationapp.ui.theme.MobileTrafficViolationAppTheme

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MobileTrafficViolationAppTheme {
                ReportViolationScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportViolationScreen() {
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var mediaType by remember { mutableStateOf("none") } // "image", "video", or "none"
    var status by remember { mutableStateOf("No media selected") }
    val context = LocalContext.current

    // Launcher to pick *both images and videos*
    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        selectedUri = uri
        if (uri != null) {
            val type = context.contentResolver.getType(uri) ?: ""
            mediaType = when {
                type.startsWith("image") -> "image"
                type.startsWith("video") -> "video"
                else -> "unknown"
            }
            status = "Media selected: $mediaType"
        } else {
            mediaType = "none"
            status = "No media selected"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Traffic Violation Reporter") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(onClick = { pickLauncher.launch("*/*") }) {
                Text("Pick Image/Video")
            }

            // Preview depending on file type
            when (mediaType) {
                "image" -> {
                    selectedUri?.let { uri ->
                        AsyncImage(
                            model = uri,
                            contentDescription = "Selected image preview",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                        )
                    }
                }
                "video" -> {
                    selectedUri?.let { uri ->
                        AndroidView(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp),
                            factory = { ctx: Context ->
                                VideoView(ctx).apply {
                                    setVideoURI(uri)
                                    setOnPreparedListener { mp -> mp.isLooping = true }
                                    start()
                                }
                            }
                        )
                    }
                }
            }

            Text(text = "Status: $status")

            // placeholder upload button (will hook into ViolationRepository later)
            Button(
                onClick = { /* TODO: Upload selectedUri to Firebase Storage */ },
                enabled = selectedUri != null
            ) {
                Text("Upload to Firebase")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ReportViolationScreenPreview() {
    MobileTrafficViolationAppTheme {
        ReportViolationScreen()
    }
}
