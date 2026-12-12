package com.example.drishya.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.drishya.i18n.DrishyaStrings
import com.example.drishya.ui.components.DrishyaGradientButton
import com.example.drishya.ui.components.DrishyaLogoMark
import com.example.drishya.viewmodel.DrishyaViewModel
import com.example.drishya.viewmodel.GenerationUiState
import com.example.ui.theme.*

@Composable
fun GenerationProgressScreen(
    viewModel: DrishyaViewModel,
    strings: DrishyaStrings,
    onReadyOpenEditor: (String) -> Unit,
    onOpenProfileForKey: () -> Unit,
    onCancelled: () -> Unit
) {
    val state by viewModel.generationState.collectAsState()

    LaunchedEffect(state) {
        if (state is GenerationUiState.Ready) {
            val id = (state as GenerationUiState.Ready).projectId
            viewModel.resetGenerationState()
            onReadyOpenEditor(id)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        when (val s = state) {
            is GenerationUiState.Running -> {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DrishyaLogoMark(size = 64.dp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "${(s.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = CrimsonPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = s.detailMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        LinearProgressIndicator(
                            progress = { s.progress.coerceIn(0.02f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp)),
                            color = CrimsonPrimary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Spacer(modifier = Modifier.height(22.dp))

                        // Stepper pipeline pills
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            s.steps.forEachIndexed { idx, stepName ->
                                val done = idx < s.currentStepIndex
                                val active = idx == s.currentStepIndex
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    done -> AccentGreen
                                                    active -> CrimsonPrimary
                                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (done) {
                                            Icon(Icons.Rounded.Check, null, tint = PureWhite, modifier = Modifier.size(16.dp))
                                        } else {
                                            Text(
                                                "${idx + 1}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (active) PureWhite else MutedText
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = stepName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (active || done) FontWeight.Bold else FontWeight.Normal,
                                        color = if (active) CrimsonPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                        OutlinedButton(
                            onClick = {
                                viewModel.cancelGeneration()
                                onCancelled()
                            },
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("generation_cancel_button")
                        ) {
                            Text(strings.cancelBtn)
                        }
                    }
                }
            }
            is GenerationUiState.Error -> {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(CrimsonSoftBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (s.isMissingGeminiKey) Icons.Rounded.Key else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = CrimsonPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (s.isMissingGeminiKey) strings.missingGeminiKeyTitle else "Generation Paused",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (s.isRateLimit) strings.rateLimitMsg else s.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(22.dp))
                        if (s.isMissingGeminiKey) {
                            DrishyaGradientButton(
                                text = strings.openProfileKeysBtn,
                                onClick = {
                                    viewModel.resetGenerationState()
                                    onOpenProfileForKey()
                                },
                                testTagName = "error_open_profile_btn"
                            )
                        } else {
                            DrishyaGradientButton(
                                text = strings.retryBtn,
                                onClick = {
                                    if (s.isAudioWorkflow) viewModel.startAudioToVideoGeneration()
                                    else viewModel.startScriptToVideoGeneration()
                                },
                                testTagName = "generation_retry_button"
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        TextButton(onClick = {
                            viewModel.resetGenerationState()
                            onCancelled()
                        }) {
                            Text(strings.cancelBtn)
                        }
                    }
                }
            }
            else -> {
                CircularProgressIndicator(color = CrimsonPrimary)
            }
        }
    }
}
