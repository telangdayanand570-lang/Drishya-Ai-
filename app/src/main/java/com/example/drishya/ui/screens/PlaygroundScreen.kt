package com.example.drishya.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.drishya.i18n.DrishyaStrings
import com.example.drishya.model.VideoOrientation
import com.example.drishya.ui.components.DrishyaGradientButton
import com.example.drishya.viewmodel.DrishyaViewModel
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun PlaygroundScreen(
    viewModel: DrishyaViewModel,
    strings: DrishyaStrings
) {
    val state by viewModel.playgroundState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val styleOptions = listOf("Cinematic", "2D flat cartoon illustration", "35mm Documentary", "Vibrant 3D Clay", "Minimal Aesthetic")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 12.dp)
    ) {
        Text(
            text = strings.playgroundTitle,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = strings.playgroundSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = state.prompt,
                    onValueChange = { v -> viewModel.updatePlayground { it.copy(prompt = v) } },
                    placeholder = { Text(strings.playgroundPromptHint) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().testTag("playground_prompt_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(styleOptions) { st ->
                        FilterChip(
                            selected = state.styleHint == st,
                            onClick = { viewModel.updatePlayground { it.copy(styleHint = st) } },
                            label = { Text(st) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoOrientation.entries.forEach { o ->
                        FilterChip(
                            selected = state.orientation == o,
                            onClick = { viewModel.updatePlayground { it.copy(orientation = o) } },
                            label = { Text("${o.label} (${o.ratioText})") }
                        )
                    }
                }

                DrishyaGradientButton(
                    text = strings.generateImageBtn,
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = { viewModel.generatePlaygroundImage() },
                    testTagName = "playground_generate_btn"
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (state.generatedUrls.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(bottom = 110.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.ImageSearch, null, tint = MutedText, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("No images generated yet — 100% free via Pollinations AI", color = MutedText, style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(bottom = 110.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(state.generatedUrls) { (url, prompt) ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 3.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(if (state.orientation == VideoOrientation.PORTRAIT_9_16) 0.72f else 1.4f)
                        ) {
                            AsyncImage(
                                model = url,
                                contentDescription = prompt,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.7f))
                                    .clickable {
                                        scope.launch {
                                            val file = viewModel.visualEngine.downloadAndCacheImage(url)
                                            if (file != null) {
                                                val share = viewModel.buildShareIntent(file, "image/jpeg")
                                                context.startActivity(Intent.createChooser(share, "Save / Share AI Image"))
                                            } else {
                                                viewModel.showToast("Still loading image, try again in a moment")
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Download, "Download image", tint = PureWhite, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
