package com.placeverify.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.placeverify.ui.profile.ProfileViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    onOnboardingComplete: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    val commonBranches = listOf(
        "Computer Science and Engineering (CSE)",
        "Information Technology (IT)",
        "Electronics and Communication (ECE)",
        "Electrical Engineering (EE)",
        "Mechanical Engineering (ME)",
        "Civil Engineering (CE)",
        "Chemical Engineering (CHE)"
    )

    var branchExpanded by remember { mutableStateOf(false) }
    var selectedBranch by remember { mutableStateOf(uiState.profile.branch) }
    var batchText by remember { mutableStateOf(uiState.profile.batch?.toString() ?: "2025") }
    var cgpaText by remember { mutableStateOf(uiState.profile.cgpa?.toString() ?: "8.0") }
    var skillsText by remember { mutableStateOf(uiState.profile.skills.joinToString(", ")) }

    LaunchedEffect(uiState.saveSuccess) {
        if (uiState.saveSuccess) {
            onOnboardingComplete()
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }

            Text(
                text = "Welcome to PlaceVerify!",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )

            Text(
                text = "Set up your academic profile so we can highlight 'You are eligible' badges on genuine campus drives.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Branch Dropdown
            ExposedDropdownMenuBox(
                expanded = branchExpanded,
                onExpandedChange = { branchExpanded = !branchExpanded }
            ) {
                OutlinedTextField(
                    value = selectedBranch,
                    onValueChange = {
                        selectedBranch = it
                        viewModel.onBranchChanged(it)
                    },
                    label = { Text("Degree Branch / Major") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = branchExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor()
                        .semantics { contentDescription = "Select Engineering Branch" },
                    singleLine = true
                )

                ExposedDropdownMenu(
                    expanded = branchExpanded,
                    onDismissRequest = { branchExpanded = false }
                ) {
                    commonBranches.forEach { branch ->
                        DropdownMenuItem(
                            text = { Text(branch) },
                            onClick = {
                                selectedBranch = branch
                                viewModel.onBranchChanged(branch)
                                branchExpanded = false
                            }
                        )
                    }
                }
            }

            // Batch Textfield
            OutlinedTextField(
                value = batchText,
                onValueChange = {
                    batchText = it
                    val b = it.toIntOrNull()
                    viewModel.onBatchChanged(b)
                },
                label = { Text("Graduation Year / Batch (e.g. 2025)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Graduation Year" },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )

            // CGPA Textfield
            OutlinedTextField(
                value = cgpaText,
                onValueChange = {
                    cgpaText = it
                    val c = it.toDoubleOrNull()
                    viewModel.onCgpaChanged(c)
                },
                label = { Text("Current CGPA (out of 10.0)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "CGPA out of 10" },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true
            )

            // Skills Textfield
            OutlinedTextField(
                value = skillsText,
                onValueChange = {
                    skillsText = it
                    viewModel.onSkillsChanged(it)
                },
                label = { Text("Key Skills (comma separated, e.g. Java, Python, SQL)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Student Technical Skills" },
                minLines = 2
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    viewModel.onBranchChanged(selectedBranch)
                    viewModel.onBatchChanged(batchText.toIntOrNull())
                    viewModel.onCgpaChanged(cgpaText.toDoubleOrNull())
                    viewModel.onSkillsChanged(skillsText)
                    viewModel.saveProfile()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .semantics { contentDescription = "Save profile and proceed to feed" },
                shape = RoundedCornerShape(12.dp),
                enabled = !uiState.isSaving
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Get Started",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

