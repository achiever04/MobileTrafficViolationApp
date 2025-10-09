package com.atharva.trafficviolationapp.activities

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.VideoView
import android.widget.Toast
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
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.atharva.trafficviolationapp.adapters.ViolationItem
import com.atharva.trafficviolationapp.firebase.ViolationRepository
import com.atharva.trafficviolationapp.models.Violation
import com.atharva.trafficviolationapp.ui.theme.MobileTrafficViolationAppTheme
import com.atharva.trafficviolationapp.utils.FirebaseHelper
import com.atharva.trafficviolationapp.utils.LocationHelper
import com.atharva.trafficviolationapp.utils.OCRProcessor
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ✅ Redirect unauthenticated users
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

    var isAdmin by remember { mutableStateOf(false) }

    // ✅ Check if user is admin
    LaunchedEffect(Unit) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@LaunchedEffect
        FirebaseFirestore.getInstance().collection("users").document(uid).get()
            .addOnSuccessListener { snapshot ->
                isAdmin = snapshot.getString("role") == "admin"
            }
    }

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
                if (isAdmin) {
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

    // 🆕 NEW: Description field
    var description by remember { mutableStateOf("") }

    // 🆕 NEW: Location state
    var latitude by remember { mutableStateOf<Double?>(null) }
    var longitude by remember { mutableStateOf<Double?>(null) }
    var locationStatus by remember { mutableStateOf("Location not captured") }
    var isCapturingLocation by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // 🆕 NEW: Location permission launcher
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseLocationGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false

        if (fineLocationGranted || coarseLocationGranted) {
            scope.launch {
                snackbarHostState.showSnackbar("Location permission granted")
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Location permission denied")
            }
        }
    }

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
                actions = {
                    // ✅ Refresh button
                    IconButton(onClick = {
                        selectedUri = null
                        mediaType = "none"
                        description = ""
                        latitude = null
                        longitude = null
                        locationStatus = "Location not captured"
                        status = "Refreshed"
                        scope.launch { snackbarHostState.showSnackbar("Screen refreshed") }
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                    // ✅ Logout button
                    IconButton(onClick = {
                        FirebaseHelper.logoutUser()
                        context.startActivity(Intent(context, AuthActivity::class.java))
                        if (context is ComponentActivity) context.finish()
                    }) {
                        Icon(Icons.Default.Logout, contentDescription = "Logout")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        modifier = modifier.fillMaxSize()
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Button(
                    onClick = { pickLauncher.launch("*/*") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Text("Pick Image/Video")
                }
            }

            item {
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
            }

            item {
                Text(text = "Status: $status")
            }

            // 🆕 NEW: Description field
            item {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (Optional)") },
                    placeholder = { Text("Add details about the violation...") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                    supportingText = { Text("${description.length}/200") }
                )
            }

            // 🆕 NEW: Location capture button
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (LocationHelper.hasLocationPermission(context)) {
                                scope.launch(Dispatchers.IO) {
                                    isCapturingLocation = true
                                    locationStatus = "Capturing location..."

                                    val location = LocationHelper.getCurrentLocation(context)

                                    withContext(Dispatchers.Main) {
                                        isCapturingLocation = false
                                        if (location != null) {
                                            latitude = location.first
                                            longitude = location.second
                                            locationStatus = "Location: ${LocationHelper.formatCoordinates(latitude, longitude)}"
                                            snackbarHostState.showSnackbar("Location captured successfully")
                                        } else {
                                            locationStatus = "Failed to capture location"
                                            snackbarHostState.showSnackbar("Failed to capture location")
                                        }
                                    }
                                }
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        enabled = !isCapturingLocation
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = "Capture Location")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isCapturingLocation) "Capturing..." else "Capture Location")
                    }

                    Text(
                        text = locationStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (latitude != null && longitude != null)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Button(
                    onClick = {
                        selectedUri?.let { uri ->
                            scope.launch(Dispatchers.IO) {
                                isUploading = true
                                status = "Uploading..."

                                try {
                                    val plateNumber = if (mediaType == "image") {
                                        OCRProcessor.extractPlateFromUri(context, uri)
                                    } else null

                                    // ✅ IMPROVED: Now passes description and location
                                    val success = FirebaseHelper.uploadAndSaveViolation(
                                        context = context,
                                        fileUri = uri,
                                        mediaType = mediaType,
                                        plate = plateNumber ?: "",
                                        description = description.take(200), // Limit to 200 chars
                                        latitude = latitude,
                                        longitude = longitude
                                    )

                                    withContext(Dispatchers.Main) {
                                        isUploading = false
                                        if (success) {
                                            status = "Uploaded successfully!"
                                            snackbarHostState.showSnackbar("Upload successful")
                                            // Reset form
                                            selectedUri = null
                                            mediaType = "none"
                                            description = ""
                                            latitude = null
                                            longitude = null
                                            locationStatus = "Location not captured"
                                        } else {
                                            status = "Failed to save violation"
                                            snackbarHostState.showSnackbar("Failed to save violation")
                                        }
                                    }
                                } catch (e: Exception) {
                                    withContext(Dispatchers.Main) {
                                        isUploading = false
                                        status = "Error: ${e.message}"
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
                    ),
                    modifier = Modifier.fillMaxWidth()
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
                        Text("Upload Violation")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViolationsListScreen(modifier: Modifier = Modifier) {
    var violations by remember { mutableStateOf<List<Violation>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun loadViolations() {
        scope.launch(Dispatchers.IO) {
            val list = FirebaseHelper.getCurrentUser()?.uid?.let {
                ViolationRepository().getUserViolations()
            } ?: emptyList()

            withContext(Dispatchers.Main) {
                violations = list
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) { loadViolations() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Violations", color = MaterialTheme.colorScheme.onPrimary) },
                actions = {
                    // ✅ Refresh button
                    IconButton(onClick = { loadViolations() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                    // ✅ Logout button
                    IconButton(onClick = {
                        FirebaseHelper.logoutUser()
                        context.startActivity(Intent(context, AuthActivity::class.java))
                        if (context is ComponentActivity) context.finish()
                    }) {
                        Icon(Icons.Default.Logout, contentDescription = "Logout")
                    }
                },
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