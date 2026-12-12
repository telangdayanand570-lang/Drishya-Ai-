package com.example.drishya.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.drishya.i18n.DrishyaStrings
import com.example.drishya.model.VideoTemplate
import com.example.drishya.ui.components.DrishyaGradientButton
import com.example.drishya.ui.components.DrishyaTopBar
import com.example.drishya.viewmodel.DrishyaViewModel
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.PureWhite

@Composable
fun SeriesModeScreen(
    viewModel: DrishyaViewModel,
    strings: DrishyaStrings,
    onBack: () -> Unit,
    onOpenEpisodeInScript: (String, VideoTemplate) -> Unit
) {
    val state by viewModel.seriesState.collectAsState()
    val prefs by viewModel.preferences.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        DrishyaTopBar(title = strings.seriesModeTitle, onBack = onBack)

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            item {
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = state.topic,
                            onValueChange = { v -> viewModel.updateSeriesState { it.copy(topic = v) } },
                            label = { Text("Series Topic (e.g. 10 Unknown History Facts)") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().testTag("series_topic_input")
                        )
                        Text("Episodes in Queue: ${state.episodeCount}", style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = state.episodeCount.toFloat(),
                            onValueChange = { v -> viewModel.updateSeriesState { it.copy(episodeCount = v.toInt()) } },
                            valueRange = 2f..8f,
                            steps = 5,
                            colors = SliderDefaults.colors(thumbColor = CrimsonPrimary, activeTrackColor = CrimsonPrimary)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(VideoTemplate.entries) { t ->
                                FilterChip(
                                    selected = state.template == t,
                                    onClick = { viewModel.updateSeriesState { it.copy(template = t) } },
                                    label = { Text(t.localizedTitle(prefs.uiLanguage)) }
                                )
                            }
                        }
                        DrishyaGradientButton(
                            text = if (state.isGenerating) "Generating Queue..." else "Generate ${state.episodeCount} Episodes",
                            icon = Icons.Rounded.AutoAwesome,
                            enabled = !state.isGenerating,
                            onClick = { viewModel.generateSeriesQueue() },
                            testTagName = "series_generate_btn"
                        )
                        state.errorMessage?.let { err ->
                            Text(err, color = CrimsonPrimary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            itemsIndexed(state.episodes) { idx, (epTitle, epScript) ->
                Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("EP ${idx + 1}", color = CrimsonPrimary, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(epTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        }
                        Text(epScript.take(220) + if (epScript.length > 220) "..." else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(
                            onClick = { onOpenEpisodeInScript(epScript, state.template) },
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = PureWhite, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Create Episode Video", color = PureWhite)
                        }
                    }
                }
            }
        }
    }
}
