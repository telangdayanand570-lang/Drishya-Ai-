package com.example.drishya.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.drishya.i18n.DrishyaStrings
import com.example.drishya.model.AppLanguage
import com.example.drishya.model.VideoTemplate
import com.example.drishya.ui.components.DrishyaTopBar
import com.example.ui.theme.PureWhite

@Composable
fun TemplatesScreen(
    language: AppLanguage,
    strings: DrishyaStrings,
    onBack: () -> Unit,
    onSelectTemplate: (VideoTemplate) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        DrishyaTopBar(title = strings.templatesTitle, onBack = onBack)

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            items(VideoTemplate.entries) { template ->
                val accent = Color(android.graphics.Color.parseColor(template.accentHex))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .clickable { onSelectTemplate(template) }
                        .testTag("template_card_${template.key}"),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 4.dp
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(88.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = templateIcon(template),
                                    contentDescription = template.titleEn,
                                    tint = PureWhite,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            if (template.enableFilmGrain) {
                                BadgePill("FILM GRAIN", Modifier.align(Alignment.TopEnd).padding(6.dp))
                            } else if (template.enableFactBadge) {
                                BadgePill("DID YOU KNOW?", Modifier.align(Alignment.TopEnd).padding(6.dp))
                            } else if (template == VideoTemplate.CARTOON_2D) {
                                BadgePill("2D FLAT", Modifier.align(Alignment.TopEnd).padding(6.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = template.localizedTitle(language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = template.subtitleEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniPresetTag(template.defaultCaptionStyle.label)
                            MiniPresetTag(template.defaultTransition.label)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgePill(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.65f))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = PureWhite)
    }
}

@Composable
private fun MiniPresetTag(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

private fun templateIcon(template: VideoTemplate): ImageVector = when (template) {
    VideoTemplate.EXPLAINER -> Icons.Rounded.School
    VideoTemplate.FACELESS_YOUTUBE -> Icons.Rounded.SmartDisplay
    VideoTemplate.MOTIVATIONAL -> Icons.Rounded.LocalFireDepartment
    VideoTemplate.DOCUMENTARY -> Icons.Rounded.Movie
    VideoTemplate.FACTS -> Icons.Rounded.Lightbulb
    VideoTemplate.CARTOON_2D -> Icons.Rounded.Face
    VideoTemplate.NEWS -> Icons.Rounded.Newspaper
    VideoTemplate.STORY -> Icons.Rounded.AutoStories
    VideoTemplate.AD_PROMO -> Icons.Rounded.Campaign
}
