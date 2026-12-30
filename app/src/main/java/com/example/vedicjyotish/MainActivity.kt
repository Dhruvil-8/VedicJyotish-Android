package com.example.vedicjyotish

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vedicjyotish.data.astrology.OfflineJyotishRepository
import com.example.vedicjyotish.data.astrology.ProfileStore
import com.example.vedicjyotish.theme.VedicJyotishTheme
import com.example.vedicjyotish.ui.apple.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ProfileStore.runUpgradeMigrationIfNeeded(
            applicationContext,
            AppUpdateHelper.installedVersionCode(applicationContext)
        )
        OfflineJyotishRepository.ensureInitialized(applicationContext)
        enableEdgeToEdge()
        setContent {
            VedicJyotishTheme {
                VedicOfflineApp()
            }
        }
    }
}

private data class TabSpec(
    val index: Int,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@Composable
fun VedicOfflineApp() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var fontScaleMode by remember { mutableStateOf(ProfileStore.getFontScaleMode(context)) }
    val baseDensity = LocalDensity.current
    val effectiveDensity = remember(baseDensity, fontScaleMode) {
        val factor = if (fontScaleMode == "large") 1.12f else 1.0f
        Density(baseDensity.density, fontScale = baseDensity.fontScale * factor)
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var activeProfile by remember { mutableStateOf(ProfileStore.getActiveProfile(context)) }
    var profileConfig by remember { mutableStateOf(ProfileStore.loadProfileConfig(context)) }
    var showOnboarding by remember {
        mutableStateOf(
            !ProfileStore.hasCompletedOnboarding(context) &&
                ProfileStore.loadProfiles(context).let { it.size == 1 && it.first().id == "default-ujjain" }
        )
    }

    CompositionLocalProvider(LocalDensity provides effectiveDensity) {
        // Retains each tab's UI state (scroll position, etc.) across switches so
        // returning to a tab feels instant instead of resetting to the top.
        val stateHolder = rememberSaveableStateHolder()

        val tabs = remember {
            listOf(
                TabSpec(0, "Panchang", Icons.Rounded.WbSunny),
                TabSpec(1, "Kundli", Icons.Rounded.AutoAwesomeMosaic),
                TabSpec(2, "Dashas", Icons.Rounded.Timeline),
                TabSpec(3, "Match", Icons.Rounded.Favorite),
                TabSpec(4, "Settings", Icons.Rounded.Tune)
            )
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 0.dp
                ) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab.index,
                            onClick = {
                                if (selectedTab != tab.index) {
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    selectedTab = tab.index
                                }
                            },
                            icon = {
                                Icon(
                                    tab.icon,
                                    contentDescription = tab.label,
                                    modifier = Modifier.size(if (selectedTab == tab.index) 26.dp else 24.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 11.sp
                                )
                            }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                AnimatedContent(
                    targetState = selectedTab,
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize(),
                    transitionSpec = {
                        // Crisp lightweight crossfade avoids compositing two heavy screens at once
                        fadeIn(tween(150)) togetherWith fadeOut(tween(100))
                    },
                    label = "tab_transition"
                ) { tab ->
                    stateHolder.SaveableStateProvider(key = "tab_$tab") {
                        when (tab) {
                            0 -> PanchangHubScreen(
                                activeProfile = activeProfile,
                                profileConfig = profileConfig
                            )
                            1 -> KundliScreen(
                                activeProfile = activeProfile,
                                profileConfig = profileConfig,
                                onProfileSelected = { activeProfile = it },
                                onProfileSaved = { activeProfile = it }
                            )
                            2 -> DashasAndYogasScreen(
                                activeProfile = activeProfile,
                                profileConfig = profileConfig
                            )
                            3 -> MatchScreen(
                                activeProfile = activeProfile,
                                profileConfig = profileConfig
                            )
                            4 -> SettingsScreen(
                                profileConfig = profileConfig,
                                onConfigChanged = { profileConfig = it },
                                fontScaleMode = fontScaleMode,
                                onFontScaleChanged = { mode ->
                                    ProfileStore.setFontScaleMode(context, mode)
                                    fontScaleMode = mode
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showOnboarding) {
            AddBirthProfileDialog(
                onDismiss = {
                    ProfileStore.setOnboardingCompleted(context, true)
                    showOnboarding = false
                },
                onSave = { newProfile ->
                    val list = ProfileStore.loadProfiles(context).toMutableList()
                    list.add(0, newProfile)
                    ProfileStore.saveProfiles(context, list)
                    ProfileStore.setActiveProfileId(context, newProfile.id)
                    ProfileStore.setOnboardingCompleted(context, true)
                    activeProfile = newProfile
                    showOnboarding = false
                }
            )
        }
    }
}
