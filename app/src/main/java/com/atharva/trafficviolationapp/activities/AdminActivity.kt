package com.atharva.trafficviolationapp.activities

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.atharva.trafficviolationapp.adapters.AdminViolationItem
import com.atharva.trafficviolationapp.firebase.ViolationRepository
import com.atharva.trafficviolationapp.models.Violation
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

    // 🔄 Load data (filtered if needed)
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

    // Load whenever filter changes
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
                .padding(8.dp)
        ) {
            // ✅ Filter Buttons (LazyRow so "Rejected" never clips)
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
            .defaultMinSize(minWidth = 92.dp) // ✅ ensure "Rejected" fits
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
