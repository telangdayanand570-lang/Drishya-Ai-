package com.example.drishya.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.drishya.i18n.DrishyaStrings
import com.example.drishya.model.AppLanguage
import com.example.drishya.ui.components.DrishyaGradientButton
import com.example.drishya.ui.components.DrishyaLogoMark
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    strings: DrishyaStrings,
    onFinished: () -> Unit
) {
    val scale = remember { Animatable(0.75f) }
    var showText by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        scale.animateTo(
            targetValue = 1.0f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        )
        showText = true
        delay(1150)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .scale(scale.value)
                    .size(116.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(PureWhite),
                contentAlignment = Alignment.Center
            ) {
                DrishyaLogoMark(size = 92.dp)
            }
            Spacer(modifier = Modifier.height(20.dp))
            AnimatedVisibility(visible = showText, enter = fadeIn()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Drishya",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = CrimsonPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.splashSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FirstRunOnboardingScreen(
    strings: DrishyaStrings,
    currentLanguage: AppLanguage,
    initialName: String,
    onSelectLanguage: (AppLanguage) -> Unit,
    onComplete: (String) -> Unit
) {
    var step by remember { mutableIntStateOf(0) } // 0 = Name screen, 1 = 3-card onboarding
    var nameInput by remember { mutableStateOf(initialName) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Language switcher pills at top
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AppLanguage.entries.forEach { lang ->
                    val selected = lang == currentLanguage
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (selected) InkBlack else MaterialTheme.colorScheme.surface)
                            .clickable { onSelectLanguage(lang) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("lang_pill_${lang.code}")
                    ) {
                        Text(
                            text = lang.nativeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) PureWhite else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
            if (step == 1) {
                TextButton(onClick = { onComplete(nameInput.trim().ifBlank { "Creator" }) }) {
                    Text(strings.skipBtn, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (step == 0) {
            Spacer(modifier = Modifier.weight(0.7f))
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(PureWhite),
                contentAlignment = Alignment.Center
            ) {
                DrishyaLogoMark(size = 70.dp)
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = strings.whatsYourName,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(24.dp))
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                placeholder = { Text(strings.namePlaceholder) },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = CrimsonPrimary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_name_input")
            )
            Spacer(modifier = Modifier.weight(1f))
            DrishyaGradientButton(
                text = strings.continueBtn,
                enabled = nameInput.trim().isNotEmpty(),
                onClick = { step = 1 },
                testTagName = "onboarding_continue_button"
            )
            Spacer(modifier = Modifier.height(12.dp))
        } else {
            val pagerState = rememberPagerState(pageCount = { 3 })
            val scope = rememberCoroutineScope()

            data class OnboardingCardData(
                val title: String,
                val desc: String,
                val icon: ImageVector,
                val accent: Color
            )
            val cards = listOf(
                OnboardingCardData(strings.onboardingTitle1, strings.onboardingDesc1, Icons.Rounded.MovieCreation, CrimsonPrimary),
                OnboardingCardData(strings.onboardingTitle2, strings.onboardingDesc2, Icons.Rounded.GraphicEq, EditorViolet),
                OnboardingCardData(strings.onboardingTitle3, strings.onboardingDesc3, Icons.Rounded.VerifiedUser, AccentGreen)
            )

            Spacer(modifier = Modifier.weight(0.4f))
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp)
            ) { page ->
                val item = cards[page]
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .background(item.accent.copy(alpha = 0.14f))
                                .border(1.5.dp, item.accent.copy(alpha = 0.3f), RoundedCornerShape(28.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = item.accent,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(28.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = item.desc,
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 24.sp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { idx ->
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(if (pagerState.currentPage == idx) 28.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (pagerState.currentPage == idx) CrimsonPrimary else MaterialTheme.colorScheme.outline)
                    )
                }
            }
            Spacer(modifier = Modifier.weight(0.6f))
            DrishyaGradientButton(
                text = if (pagerState.currentPage < 2) strings.continueBtn else strings.getStartedBtn,
                onClick = {
                    if (pagerState.currentPage < 2) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    } else {
                        onComplete(nameInput.trim().ifBlank { "Creator" })
                    }
                },
                testTagName = "onboarding_finish_button"
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
