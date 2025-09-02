package com.atharva.trafficviolationapp.activities

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.atharva.trafficviolationapp.firebase.ViolationRepository
import com.atharva.trafficviolationapp.models.Violation
import com.atharva.trafficviolationapp.adapters.AdminViolationItem
import com.atharva.trafficviolationapp.ui.theme.MobileTrafficViolationAppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
class AdminActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MobileTrafficViolationAppTheme {
                AdminScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen() {
    val repository = remember { ViolationRepository() }
    var violations by remember { mutableStateOf<List<Violation>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var selectedFilter by remember { mutableStateOf("all") }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    fun loadViolations(filter: String) {
        scope.launch(Dispatchers.IO) {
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
            }
        }
    }

    // 🔄 Load whenever filter changes
    LaunchedEffect(selectedFilter) {
        isLoading = true
        loadViolations(selectedFilter)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Dashboard", color = MaterialTheme.colorScheme.onPrimary) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(12.dp)
        ) {
            // ✅ Filter Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                FilterButton("All", "all", selectedFilter) { selectedFilter = it }
                FilterButton("Pending", "pending", selectedFilter) { selectedFilter = it }
                FilterButton("Verified", "verified", selectedFilter) { selectedFilter = it }
                FilterButton("Rejected", "rejected", selectedFilter) { selectedFilter = it }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (isLoading) {
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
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
                                            snackbarHostState.showSnackbar("✅ Verified")
                                            loadViolations(selectedFilter)
                                        } else {
                                            snackbarHostState.showSnackbar("❌ Failed to update")
                                        }
                                    }
                                }
                            },
                            onReject = {
                                scope.launch(Dispatchers.IO) {
                                    val success = repository.updateStatus(violation.id, "rejected")
                                    withContext(Dispatchers.Main) {
                                        if (success) {
                                            snackbarHostState.showSnackbar("❌ Rejected")
                                            loadViolations(selectedFilter)
                                        } else {
                                            snackbarHostState.showSnackbar("❌ Failed to update")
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
fun FilterButton(text: String, filter: String, selectedFilter: String, onClick: (String) -> Unit) {
    Button(
        onClick = { onClick(filter) },
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selectedFilter == filter) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Text(text)
    }
}
