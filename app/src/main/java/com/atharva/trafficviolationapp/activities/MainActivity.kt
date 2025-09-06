package com.atharva.trafficviolationapp.activities

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.atharva.trafficviolationapp.utils.OCRProcessor
import com.atharva.trafficviolationapp.firebase.ViolationRepository
import com.atharva.trafficviolationapp.models.Violation
import com.atharva.trafficviolationapp.adapters.ViolationItem
import com.atharva.trafficviolationapp.ui.theme.MobileTrafficViolationAppTheme
import com.atharva.trafficviolationapp.utils.FirebaseHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ✅ Step 1: Redirect unauthenticated users
        if (FirebaseHelper.getCurrentUser() == null) {
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }

        setContent {
            MobileTrafficViolationAppTheme {
                MainScreen()
            }
        }
    }
}

@Composable
fun MainScreen() {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Report, 1 = Violations
    val context = LocalContext.current

    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Add, contentDescription = "Report") },
                    label = { Text("Report") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Violations") },
                    label = { Text("Violations") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = {
                        val intent = Intent(context, AdminActivity::class.java)
                        context.startActivity(intent)
                    },
                    icon = { Icon(Icons.Default.Person, contentDescription = "Admin") },
                    label = { Text("Admin") }
                )
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> ReportViolationScreen(modifier = Modifier.padding(padding))
            1 -> ViolationsListScreen(modifier = Modifier.padding(padding))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportViolationScreen(modifier: Modifier = Modifier) {
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var mediaType by remember { mutableStateOf("none") }
    var status by remember { mutableStateOf("No media selected") }
    var isUploading by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val repository = remember { ViolationRepository() }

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
                title = { Text("Report Violation", color = MaterialTheme.colorScheme.onPrimary) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        modifier = modifier.fillMaxSize()
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = { pickLauncher.launch("*/*") },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                Text("Pick Image/Video")
            }

            when (mediaType) {
                "image" -> selectedUri?.let { uri ->
                    AsyncImage(
                        model = uri,
                        contentDescription = "Selected image preview",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                    )
                }
                "video" -> selectedUri?.let { uri ->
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

            Text(text = "Status: $status")

            Button(
                onClick = {
                    selectedUri?.let { uri ->
                        scope.launch(Dispatchers.IO) {
                            isUploading = true
                            status = "Uploading..."

                            try {
                                val id = UUID.randomUUID().toString()

                                // 🔹 Convert to Base64
                                val base64 = repository.uploadMediaAsBase64(context, uri, mediaType)

                                if (base64 != null) {
                                    val plateNumber = if (mediaType == "image") {
                                        OCRProcessor.extractPlateFromUri(context, uri)
                                    } else null

                                    val violation = Violation(
                                        id = id,
                                        reporterUid = FirebaseHelper.getCurrentUser()?.uid ?: "anonymous", // ✅ real UID
                                        mediaBase64 = base64,
                                        mediaType = mediaType,
                                        plate = plateNumber ?: "",
                                    )

                                    val success = repository.reportViolation(violation)

                                    withContext(Dispatchers.Main) {
                                        isUploading = false
                                        if (success) {
                                            status = "✅ Uploaded successfully!"
                                            snackbarHostState.showSnackbar("Upload successful ✅")
                                        } else {
                                            status = "❌ Failed to save violation"
                                            snackbarHostState.showSnackbar("Failed to save violation ❌")
                                        }
                                    }
                                } else {
                                    withContext(Dispatchers.Main) {
                                        isUploading = false
                                        status = "❌ Upload failed"
                                        snackbarHostState.showSnackbar("Upload failed ❌")
                                    }
                                }
                            } catch (e: Exception) {
                                withContext(Dispatchers.Main) {
                                    isUploading = false
                                    status = "❌ Error: ${e.message}"
                                    snackbarHostState.showSnackbar("Error: ${e.message}")
                                }
                            }
                        }
                    }
                },
                enabled = selectedUri != null && !isUploading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                if (isUploading) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Uploading...")
                } else {
                    Text("Upload")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViolationsListScreen(modifier: Modifier = Modifier) {
    val repository = remember { ViolationRepository() }
    var violations by remember { mutableStateOf<List<Violation>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        scope.launch(Dispatchers.IO) {
            val list = repository.getUserViolations()
            withContext(Dispatchers.Main) {
                violations = list
                isLoading = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Violations", color = MaterialTheme.colorScheme.onPrimary) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { padding ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(violations) { violation ->
                    ViolationItem(violation)
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun DefaultPreview() {
    MobileTrafficViolationAppTheme {
        MainScreen()
    }
}
