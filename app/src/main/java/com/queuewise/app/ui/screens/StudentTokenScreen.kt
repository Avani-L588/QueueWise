package com.queuewise.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.queuewise.app.model.QueueService
import com.queuewise.app.model.QueueToken
import com.queuewise.app.model.TokenStatus
import com.queuewise.app.ui.components.LocalDemoModeBadge
import com.queuewise.app.ui.components.TokenStatusBadge
import com.queuewise.app.ui.viewmodel.StudentQueueUiState
import com.queuewise.app.ui.viewmodel.StudentViewModel

/**
 * Screen 2: Student Token Screen.
 * Allows students to switch services, generate sequential tokens, and view their
 * token number, currently serving token, dynamic waiting position, and status.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentTokenScreen(
    initialService: QueueService,
    onServiceChanged: (QueueService) -> Unit,
    onBack: () -> Unit,
    viewModel: StudentViewModel = viewModel(
        key = "student_${initialService.id}",
        factory = StudentViewModel.factory(initialService)
    )
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Student Token") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Home"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = uiState.selectedService.displayName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                LocalDemoModeBadge()
            }

            ServiceSelectorRow(
                selectedService = uiState.selectedService,
                onSelectService = { service ->
                    viewModel.selectService(service)
                    onServiceChanged(service)
                }
            )

            Button(
                onClick = { viewModel.generateToken() },
                enabled = !uiState.isGenerating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddCircleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (uiState.isGenerating) {
                        "Generating Token..."
                    } else {
                        "Generate Token for ${uiState.selectedService.displayName}"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }

            QueueMetricsRow(uiState = uiState)

            val trackedToken = uiState.trackedToken
            if (trackedToken == null) {
                EmptyQueueStudentCard(service = uiState.selectedService)
            } else {
                TrackedTokenCard(
                    service = uiState.selectedService,
                    token = trackedToken,
                    waitingPosition = uiState.waitingPosition,
                    tokensAhead = uiState.tokensAhead
                )
            }

            if (uiState.serviceTokens.size > 1) {
                TokenSwitchStrip(
                    service = uiState.selectedService,
                    tokens = uiState.serviceTokens,
                    trackedTokenId = trackedToken?.tokenId,
                    onSelectToken = { viewModel.trackToken(it) }
                )
            }
        }
    }
}

@Composable
private fun ServiceSelectorRow(
    selectedService: QueueService,
    onSelectService: (QueueService) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        QueueService.entries.forEach { service ->
            FilterChip(
                selected = service == selectedService,
                onClick = { onSelectService(service) },
                label = { Text(service.displayName) },
                leadingIcon = {
                    Icon(
                        imageVector = service.icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun QueueMetricsRow(uiState: StudentQueueUiState) {
    val servingText = uiState.currentServingToken?.formattedCode(uiState.selectedService) ?: "--"
    val servingSubtitle = if (uiState.currentServingToken == null) {
        "Not started yet"
    } else {
        "Being served now"
    }

    val positionValue = when (uiState.trackedToken?.status) {
        null -> "--"
        TokenStatus.WAITING -> "#${uiState.waitingPosition}"
        TokenStatus.NOW_SERVING -> "0"
        TokenStatus.COMPLETED -> "0"
    }

    val positionSubtitle = when (uiState.trackedToken?.status) {
        null -> "No active token"
        TokenStatus.WAITING -> if (uiState.tokensAhead == 0) {
            "Next in line (0 ahead)"
        } else {
            "${uiState.tokensAhead} ahead of you"
        }
        TokenStatus.NOW_SERVING -> "It is your turn!"
        TokenStatus.COMPLETED -> "Already completed"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MetricInfoCard(
            title = "Currently Serving",
            value = servingText,
            subtitle = servingSubtitle,
            isAccent = true,
            modifier = Modifier.weight(1f)
        )
        MetricInfoCard(
            title = "Waiting Position",
            value = positionValue,
            subtitle = positionSubtitle,
            isAccent = false,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MetricInfoCard(
    title: String,
    value: String,
    subtitle: String,
    isAccent: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (isAccent) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = if (isAccent) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TrackedTokenCard(
    service: QueueService,
    token: QueueToken,
    waitingPosition: Int,
    tokensAhead: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ConfirmationNumber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Your Token Number",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = token.formattedCode(service),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.primary
            )

            TokenStatusBadge(status = token.status)

            val guidance = when (token.status) {
                TokenStatus.WAITING -> if (waitingPosition <= 1) {
                    "You are #1 in the waiting line. Please be ready at the ${service.displayName} counter."
                } else {
                    "Position #$waitingPosition in line ($tokensAhead waiting ahead of you)."
                }
                TokenStatus.NOW_SERVING -> "Please proceed to the ${service.displayName} counter now."
                TokenStatus.COMPLETED -> "This token has been completed."
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ) {
                Text(
                    text = guidance,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyQueueStudentCard(service: QueueService) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.HourglassEmpty,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = "${service.displayName} Queue is Empty",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "No tokens have been issued for ${service.displayName} yet. Tap the button above to take your token.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TokenSwitchStrip(
    service: QueueService,
    tokens: List<QueueToken>,
    trackedTokenId: Long?,
    onSelectToken: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Tokens in ${service.displayName} (${tokens.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tokens.forEach { token ->
                FilterChip(
                    selected = token.tokenId == trackedTokenId,
                    onClick = { onSelectToken(token.tokenId) },
                    label = {
                        Text("${token.formattedCode(service)} • ${token.status.label}")
                    }
                )
            }
        }
    }
}
