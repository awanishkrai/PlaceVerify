package com.placeverify.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.placeverify.R
import com.placeverify.domain.models.ApplicationStatus
import com.placeverify.ui.components.LinkWarningDialog
import com.placeverify.ui.components.SignalList
import com.placeverify.ui.components.VerdictBadge
import com.placeverify.ui.detail.PostDetailViewModel
import com.placeverify.workers.ReminderScheduler
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostDetailScreen(
    postId: String,
    onNavigateUp: () -> Unit,
    viewModel: PostDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showLinkDialog by remember { mutableStateOf(false) }
    var pendingUrl by remember { mutableStateOf<String?>(null) }
    var showReportConfirmDialog by remember { mutableStateOf(false) }

    val confirmedSnackbar = stringResource(R.string.snackbar_confirmed_genuine)
    val reportedSnackbar = stringResource(R.string.snackbar_reported_scam)

    LaunchedEffect(postId) {
        viewModel.loadPost(postId)
    }

    LaunchedEffect(uiState.voteFeedbackType) {
        uiState.voteFeedbackType?.let { type ->
            val msg = if (type == "report") reportedSnackbar else confirmedSnackbar
            snackbarHostState.showSnackbar(msg)
            viewModel.clearVoteFeedback()
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.clearErrorMessage()
        }
    }

    LaunchedEffect(uiState.trackerFeedbackMessage) {
        uiState.trackerFeedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearTrackerFeedback()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Drive Details") },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Navigate back")
                    }
                },
                actions = {
                    uiState.post?.let { post ->
                        IconButton(onClick = { viewModel.toggleBookmark() }) {
                            Icon(
                                imageVector = if (post.isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = if (post.isBookmarked) "Remove bookmark" else "Bookmark post",
                                tint = if (post.isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (uiState.isLoading && uiState.post == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (uiState.post == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Post not found or network error.")
            }
        } else {
            val post = uiState.post!!
            val extracted = post.extracted

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header Card with Verdict Badge + Gauge
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = extracted.company ?: "Unknown Company",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.weight(1f)
                            )
                            VerdictBadge(
                                verdict = post.verdict,
                                score = post.score,
                                gaugeSize = 56.dp
                            )
                        }

                        Text(
                            text = "${extracted.role ?: "Placement Drive"} · ${extracted.employmentType.label}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (extracted.ctcOrStipend != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Paid, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = extracted.ctcOrStipend,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (extracted.location != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = extracted.location,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Student Eligibility Card
                uiState.isEligible?.let { eligible ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (eligible) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = if (eligible) "✔ You are eligible for this drive" else "✖ You may not meet eligibility criteria",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (eligible) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                            )
                            uiState.eligibilityReasons.forEach { reason ->
                                Text(
                                    text = "• $reason",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Why We Think This (Signals list)
                SignalList(signals = post.ruleSignals)

                // Registration Fee Warning if flagged
                if (extracted.registrationFeeMentioned) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "CRITICAL ALERT: This notice requests registration or training fees. Legitimate campus recruiters NEVER charge students.",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                // Summary and Details
                if (!extracted.summary.isNullOrBlank()) {
                    Text(
                        text = "Drive Overview",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = extracted.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Contacts
                if (extracted.contactEmails.isNotEmpty() || extracted.contactPhones.isNotEmpty()) {
                    Text(
                        text = "Recruiter Contacts",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    extracted.contactEmails.forEach { email ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(email, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    extracted.contactPhones.forEach { phone ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(phone, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                // Deadline and Set Reminder
                val deadlineDate = post.deadline ?: extracted.deadline
                if (deadlineDate != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Application Deadline", style = MaterialTheme.typography.labelMedium)
                            Text(deadlineDate, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        }

                        Button(
                            onClick = {
                                ReminderScheduler.scheduleDeadlineReminder(
                                    context = context,
                                    postId = post.id,
                                    company = extracted.company ?: "Campus Drive",
                                    deadlineIso = deadlineDate
                                )
                                scope.launch {
                                    snackbarHostState.showSnackbar("Reminders scheduled 24h & 3h before deadline!")
                                }
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Set Reminder")
                        }
                    }
                }

                // Apply Link with Warning Dialog
                if (!extracted.applyLink.isNullOrBlank()) {
                    Button(
                        onClick = {
                            pendingUrl = extracted.applyLink
                            showLinkDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Apply / Visit Link")
                    }
                }

                Divider(modifier = Modifier.padding(vertical = 8.dp))

                // Application Tracker Status & Note
                var selectedStatus by remember(uiState.applicationEntry) {
                    mutableStateOf(uiState.applicationEntry?.status ?: ApplicationStatus.SAVED)
                }
                var trackerNote by remember(uiState.applicationEntry) {
                    mutableStateOf(uiState.applicationEntry?.note ?: "")
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.AssignmentTurnedIn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.tracker_section_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ApplicationStatus.entries.forEach { appStatus ->
                                FilterChip(
                                    selected = selectedStatus == appStatus && (uiState.applicationEntry != null || selectedStatus != ApplicationStatus.SAVED || appStatus == selectedStatus),
                                    onClick = { selectedStatus = appStatus },
                                    label = { Text(appStatus.label) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = trackerNote,
                            onValueChange = { if (it.length <= 500) trackerNote = it },
                            label = { Text(stringResource(R.string.tracker_note_label)) },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 4,
                            supportingText = { Text("${trackerNote.length}/500") }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { viewModel.saveApplicationStatus(selectedStatus, trackerNote) },
                                enabled = !uiState.isSavingTracker,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(stringResource(R.string.tracker_save_status))
                            }

                            if (uiState.applicationEntry != null) {
                                OutlinedButton(
                                    onClick = { viewModel.removeApplicationStatus() },
                                    enabled = !uiState.isSavingTracker,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(stringResource(R.string.tracker_remove))
                                }
                            }
                        }
                    }
                }

                Divider(modifier = Modifier.padding(vertical = 8.dp))

                // Community Corroboration Votes
                Text(
                    text = "Community Feedback (${post.confirmCount} confirmed real · ${post.reportCount} reported scam)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val isConfirmed = post.userVote == "confirm"
                    val isReported = post.userVote == "report"

                    OutlinedButton(
                        onClick = { viewModel.vote("confirm") },
                        enabled = !uiState.isVoting && !isConfirmed,
                        modifier = Modifier
                            .weight(1f)
                            .semantics {
                                contentDescription = if (isConfirmed) "Confirmed" else "Confirm this is genuine"
                            },
                        shape = RoundedCornerShape(12.dp),
                        colors = if (isConfirmed) ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                            disabledContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                            disabledContentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ) else ButtonDefaults.outlinedButtonColors()
                    ) {
                        Icon(
                            Icons.Filled.ThumbUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isConfirmed) {
                                "${stringResource(R.string.action_confirmed)} (${post.confirmCount})"
                            } else {
                                "${stringResource(R.string.action_confirm_genuine)} (${post.confirmCount})"
                            },
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }

                    Button(
                        onClick = { showReportConfirmDialog = true },
                        enabled = !uiState.isVoting && !isReported,
                        modifier = Modifier
                            .weight(1f)
                            .semantics {
                                contentDescription = if (isReported) "Reported" else "Report as scam"
                            },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                            disabledContainerColor = MaterialTheme.colorScheme.errorContainer,
                            disabledContentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    ) {
                        Icon(
                            Icons.Filled.ThumbDown,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isReported) {
                                "${stringResource(R.string.action_reported)} (${post.reportCount})"
                            } else {
                                "${stringResource(R.string.action_report_scam)} (${post.reportCount})"
                            },
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        if (showReportConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showReportConfirmDialog = false },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                title = { Text(stringResource(R.string.dialog_report_title)) },
                text = { Text(stringResource(R.string.dialog_report_message)) },
                confirmButton = {
                    Button(
                        onClick = {
                            showReportConfirmDialog = false
                            viewModel.vote("report")
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Text(stringResource(R.string.dialog_report_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showReportConfirmDialog = false }) {
                        Text(stringResource(R.string.dialog_cancel))
                    }
                }
            )
        }

        // Link Warning Dialog
        if (showLinkDialog && pendingUrl != null) {
            LinkWarningDialog(
                url = pendingUrl!!,
                onConfirm = { url ->
                    showLinkDialog = false
                    try {
                        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        context.startActivity(browserIntent)
                    } catch (e: Exception) {
                        scope.launch {
                            snackbarHostState.showSnackbar("Unable to open browser.")
                        }
                    }
                },
                onDismiss = { showLinkDialog = false }
            )
        }
    }
}

