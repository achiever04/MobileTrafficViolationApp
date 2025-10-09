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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.atharva.trafficviolationapp.adapters.AdminViolationItem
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
class AdminActivity : ComponentActivity() {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val currentUser = auth.currentUser

        if (currentUser == null) {
            Toast.makeText(this, "Please login first", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Show loading UI while role is being checked
        setContent {
            MobileTrafficViolationAppTheme {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Check if user is admin
        firestore.collection("users").document(currentUser.uid).get()
            .addOnSuccessListener { snapshot ->
                val role = snapshot.getString("role")
                if (role != "admin") {
                    Toast.makeText(this, "Access Denied", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this, MainActivity::class.java))
                    finish()
                } else {
                    setContent {
                        MobileTrafficViolationAppTheme {
                            AdminScreen(
                                onLogout = {
                                    // keep your existing logic: sign out and go to AuthActivity
                                    FirebaseHelper.logoutUser()
                                    startActivity(Intent(this, AuthActivity::class.java))
                                    finish()
                                }
                            )
                        }
                    }
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed to check permissions", Toast.LENGTH_SHORT).show()
                finish()
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(onLogout: () -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Upload, 1 = Violations
    val context = LocalContext.current
    val violationsRefreshTrigger = remember { mutableStateOf(0) } // refresh trigger state

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Dashboard", color = MaterialTheme.colorScheme.onPrimary) },
                actions = {
                    // Logout button
                    IconButton(onClick = { onLogout() }) {
                        Icon(Icons.Default.Logout, contentDescription = "Logout")
                    }
                    // Refresh button triggers reload in AdminViolationsListScreen
                    IconButton(onClick = {
                        violationsRefreshTrigger.value++ // increment to trigger LaunchedEffect
                        Toast.makeText(context, "Refreshing data...", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Add, contentDescription = "Report") },
                    label = { Text("Upload") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Person, contentDescription = "Violations") },
                    label = { Text("Violations") }
                )
            }
        }
    ) { padding ->
        when (selectedTab) {
            // use the admin-specific upload screen (unique name avoids overload ambiguity)
            0 -> AdminReportViolationScreen(modifier = Modifier.padding(padding))
            // pass refresh trigger so Refresh button actually reloads the list
            1 -> AdminViolationsListScreen(
                modifier = Modifier.padding(padding),
                refreshTrigger = violationsRefreshTrigger.value
            )
        }
    }
}

// -------------- Admin upload screen --------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminReportViolationScreen(modifier: Modifier = Modifier) {
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var mediaType by remember { mutableStateOf("none") }
    var status by remember { mutableStateOf("No media selected") }
    var isUploading by remember { mutableStateOf(false) }

    // NEW: Description field
    var description by remember { mutableStateOf("") }

    // NEW: Location state
    var latitude by remember { mutableStateOf<Double?>(null) }
    var longitude by remember { mutableStateOf<Double?>(null) }
    var locationStatus by remember { mutableStateOf("Location not captured") }
    var isCapturingLocation by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // NEW: Location permission launcher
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
                title = { Text("Upload Violation", color = MaterialTheme.colorScheme.onPrimary) },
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

            // NEW: Description field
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

            // NEW: Location capture button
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
                                            snackbarHostState.showSnackbar("Location captured")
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

                                    // IMPROVED: Now passes description and location
                                    val success = FirebaseHelper.uploadAndSaveViolation(
                                        context = context,
                                        fileUri = uri,
                                        mediaType = mediaType,
                                        plate = plateNumber ?: "",
                                        description = description.take(200),
                                        latitude = latitude,
                                        longitude = longitude
                                    )

                                    withContext(Dispatchers.Main) {
                                        isUploading = false
                                        if (success) {
                                            status = "Uploaded successfully!"
                                            snackbarHostState.showSnackbar("Upload successful")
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
                        Text("Upload")
                    }
                }
            }
        }
    }
}

// ------------------- ADMIN VIOLATIONS LIST -------------------
@Composable
fun AdminViolationsListScreen(
    modifier: Modifier = Modifier,
    refreshTrigger: Int // new param to handle refresh
) {
    val repository = remember { ViolationRepository() }
    var violations by remember { mutableStateOf<List<Violation>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var selectedFilter by remember { mutableStateOf("all") }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    fun loadViolations(filter: String, refresh: Boolean = false) {
        scope.launch(Dispatchers.IO) {
            try {
                val list = repository.getAllViolations()
                val filtered = when (filter) {
                    "pending" -> list.filter { it.status == "pending" }
                    "verified" -> list.filter { it.status == "verified" }
                    "rejected" -> list.filter { it.status == "rejected" }
                    else -> list
                }
                withContext(Dispatchers.Main) {
                    violations = filtered
                    isLoading = false
                    if (refresh) snackbarHostState.showSnackbar("Data refreshed")
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    snackbarHostState.showSnackbar("Failed to load data: ${e.message}")
                    isLoading = false
                }
            }
        }
    }

    // reload on filter change OR refreshTrigger increment
    LaunchedEffect(selectedFilter, refreshTrigger) {
        isLoading = true
        loadViolations(selectedFilter, refresh = refreshTrigger > 0)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(8.dp)
    ) {
        // Filter Buttons
        val filters = listOf(
            "all" to "All",
            "pending" to "Pending",
            "verified" to "Verified",
            "rejected" to "Rejected"
        )

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 8.dp)
        ) {
            items(filters) { (key, label) ->
                FilterButton(
                    text = label,
                    filter = key,
                    selectedFilter = selectedFilter,
                    onClick = { selectedFilter = it }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when {
            isLoading -> {
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            violations.isEmpty() -> {
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No violations found", style = MaterialTheme.typography.bodyLarge)
                }
            }

            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(violations) { violation ->
                        AdminViolationItem(
                            violation = violation,
                            onVerify = {
                                scope.launch(Dispatchers.IO) {
                                    val success = repository.updateStatus(violation.id, "verified")
                                    withContext(Dispatchers.Main) {
                                        if (success) {
                                            snackbarHostState.showSnackbar("Verified")
                                            loadViolations(selectedFilter)
                                        } else {
                                            snackbarHostState.showSnackbar("Failed to update")
                                        }
                                    }
                                }
                            },
                            onReject = {
                                scope.launch(Dispatchers.IO) {
                                    val success = repository.updateStatus(violation.id, "rejected")
                                    withContext(Dispatchers.Main) {
                                        if (success) {
                                            snackbarHostState.showSnackbar("Rejected")
                                            loadViolations(selectedFilter)
                                        } else {
                                            snackbarHostState.showSnackbar("Failed to update")
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FilterButton(
    text: String,
    filter: String,
    selectedFilter: String,
    onClick: (String) -> Unit
) {
    val backgroundColor = when (filter) {
        "pending" -> MaterialTheme.colorScheme.tertiary
        "verified" -> MaterialTheme.colorScheme.primary
        "rejected" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.secondary
    }

    val selectedColor = when (filter) {
        "pending" -> MaterialTheme.colorScheme.tertiaryContainer
        "verified" -> MaterialTheme.colorScheme.primaryContainer
        "rejected" -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }

    val isSelected = selectedFilter == filter

    Button(
        onClick = { onClick(filter) },
        modifier = Modifier
            .defaultMinSize(minWidth = 92.dp)
            .height(40.dp),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isSelected) selectedColor else backgroundColor,
            contentColor = Color.White
        ),
        contentPadding = PaddingValues(horizontal = 14.dp)
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}