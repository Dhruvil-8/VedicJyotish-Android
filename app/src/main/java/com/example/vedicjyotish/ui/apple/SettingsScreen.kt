package com.example.vedicjyotish.ui.apple

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.vedicjyotish.data.astrology.OfflineJyotishRepository
import com.example.vedicjyotish.data.astrology.OfflineProfileConfig
import com.example.vedicjyotish.data.astrology.ProfileStore
import com.example.vedicjyotish.theme.*
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    profileConfig: OfflineProfileConfig,
    onConfigChanged: (OfflineProfileConfig) -> Unit,
    fontScaleMode: String = "normal",
    onFontScaleChanged: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val installedVersion = remember { AppUpdateHelper.installedVersionName(context) }
    val engineVer = remember { OfflineJyotishRepository.engineVersion(context) }
    var showAyanamsaDialog by remember { mutableStateOf(false) }
    var chartStyle by remember { mutableStateOf(ProfileStore.getDefaultChartStyle(context)) }
    var cacheClearedBanner by remember { mutableStateOf(false) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<AppUpdateHelper.UpdateInfo?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }

    fun applyConfig(updated: OfflineProfileConfig) {
        OfflineJyotishRepository.clearCaches()
        ProfileStore.saveProfileConfig(context, updated)
        onConfigChanged(updated)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Display & classical Vedic calculation preferences",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            VedicSectionHeader("Display")
            AppleGroupedCard {
                Text(
                    "Readable Text Size",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                VedicSegmentedControl(
                    options = listOf("Normal", "Large"),
                    selectedIndex = if (fontScaleMode == "large") 1 else 0,
                    onOptionSelected = { idx ->
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onFontScaleChanged(if (idx == 1) "large" else "normal")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            VedicSectionHeader("Astronomical & Ayanamsa")
            AppleGroupedCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            showAyanamsaDialog = true
                        }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Ayanamsa",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            profileConfig.ayanamsa,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text("Node Type (Rahu / Ketu)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                VedicSegmentedControl(
                    options = listOf("Mean", "True"),
                    selectedIndex = if (profileConfig.nodeType.equals("True", true)) 1 else 0,
                    onOptionSelected = { idx ->
                        applyConfig(profileConfig.copy(nodeType = if (idx == 1) "True" else "Mean"))
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(14.dp))
                Text("Sunrise / Sunset Calculation", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                VedicSegmentedControl(
                    options = listOf("Civil (Standard)", "Vedic (Sun Center)"),
                    selectedIndex = if (profileConfig.riseSetMode.equals("hindu", true)) 1 else 0,
                    onOptionSelected = { idx ->
                        applyConfig(profileConfig.copy(riseSetMode = if (idx == 1) "hindu" else "apparent"))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            VedicSectionHeader("Dashas & Divisional Charts")
            AppleGroupedCard {
                Text("Dasha Year Length", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                val dashaYearOptions = listOf("Sidereal 365.256", "True Solar", "Savana 360")
                val dashaYearIdx = when {
                    profileConfig.dashaYear.contains("Savana", true) -> 2
                    profileConfig.dashaYear == "Sidereal365.256363004" -> 1
                    else -> 0
                }
                VedicSegmentedControl(
                    options = dashaYearOptions,
                    selectedIndex = dashaYearIdx,
                    onOptionSelected = { idx ->
                        val v = when (idx) {
                            1 -> "Sidereal365.256363004"
                            2 -> "Savana360"
                            else -> "MeanSidereal365.256364"
                        }
                        applyConfig(profileConfig.copy(dashaYear = v))
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(14.dp))
                Text("First Mahadasha Start", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                VedicSegmentedControl(
                    options = listOf("From Birth Date", "Pre-Birth Balance"),
                    selectedIndex = if (profileConfig.dashaStart.equals("pre_birth", true)) 1 else 0,
                    onOptionSelected = { idx ->
                        applyConfig(profileConfig.copy(dashaStart = if (idx == 1) "pre_birth" else "birth"))
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(14.dp))
                Text("D2 (Hora) Chart Method", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                VedicSegmentedControl(
                    options = listOf("Traditional (Le/Cn)", "Uma Shambhu"),
                    selectedIndex = if (profileConfig.d2Method == 1) 1 else 0,
                    onOptionSelected = { idx ->
                        applyConfig(profileConfig.copy(d2Method = if (idx == 1) 1 else 2))
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(14.dp))
                Text("Default Chart Style", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                VedicSegmentedControl(
                    options = listOf("North", "South", "East"),
                    selectedIndex = when {
                        chartStyle.equals("South", true) -> 1
                        chartStyle.equals("East", true) -> 2
                        else -> 0
                    },
                    onOptionSelected = { idx ->
                        val s = when (idx) {
                            1 -> "South"
                            2 -> "East"
                            else -> "North"
                        }
                        chartStyle = s
                        ProfileStore.setDefaultChartStyle(context, s)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            VedicSectionHeader("App & Data")
            AppleGroupedCard {
                AppleKeyValueRow(label = "App Version", value = installedVersion, singleLineValue = true)
                AppleKeyValueRow(label = "Ephemeris", value = "Swiss Ephemeris", singleLineValue = true)
                AppleKeyValueRow(label = "Privacy", value = "On-Device", valueColor = AppleGreen, showDivider = true, singleLineValue = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            runCatching {
                                val intent = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://github.com/Dhruvil-8/VedicJyotish-Android")
                                )
                                context.startActivity(intent)
                            }
                        }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Source Code", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text("GitHub ↗", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }

                Spacer(Modifier.height(12.dp))
                val backupLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
                ) { uri ->
                    if (uri != null) {
                        runCatching {
                            val profilesJson = com.google.gson.GsonBuilder().setPrettyPrinting().create()
                                .toJson(ProfileStore.loadProfiles(context))
                            context.contentResolver.openOutputStream(uri)?.use { out ->
                                out.write(profilesJson.toByteArray(Charsets.UTF_8))
                            }
                            android.widget.Toast.makeText(context, "Profiles backed up!", android.widget.Toast.LENGTH_SHORT).show()
                        }.onFailure {
                            android.widget.Toast.makeText(context, "Backup failed: ${it.message}", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                val restoreLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        runCatching {
                            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: return@runCatching
                            val type = object : com.google.gson.reflect.TypeToken<List<com.example.vedicjyotish.data.astrology.SavedBirthProfile>>() {}.type
                            val imported: List<com.example.vedicjyotish.data.astrology.SavedBirthProfile> =
                                com.google.gson.Gson().fromJson(text, type)
                            val existing = ProfileStore.loadProfiles(context)
                            val merged = (existing + imported).distinctBy { it.id }
                            ProfileStore.saveProfiles(context, merged)
                            android.widget.Toast.makeText(context, "Imported ${imported.size} profile(s)!", android.widget.Toast.LENGTH_SHORT).show()
                        }.onFailure {
                            android.widget.Toast.makeText(context, "Restore failed: ${it.message}", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { backupLauncher.launch("vedic_jyotish_profiles.json") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Backup Profiles")
                    }
                    OutlinedButton(
                        onClick = { restoreLauncher.launch(arrayOf("application/json")) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Restore")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (isCheckingUpdate) return@OutlinedButton
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        isCheckingUpdate = true
                        updateError = null
                        scope.launch {
                            AppUpdateHelper.checkForUpdate(context)
                                .onSuccess { info -> updateInfo = info }
                                .onFailure { err -> updateError = err.message ?: "Could not check for updates" }
                            isCheckingUpdate = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (isCheckingUpdate) "Checking…" else "Check for Updates")
                }
                if (updateError != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = updateError ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = AppleOrange
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        OfflineJyotishRepository.clearCaches()
                        context.cacheDir.listFiles { f ->
                            (f.name.startsWith("chart_") || f.name.startsWith("cal_")) && f.name.endsWith(".json")
                        }?.forEach { it.delete() }
                        cacheClearedBanner = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (cacheClearedBanner) "Cache Cleared ✓" else "Refresh Calculations")
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAyanamsaDialog) {
        val options = listOf("Lahiri", "Raman", "KP", "TrueChitra", "Yukteshwar", "TruePushya", "FaganBradley", "SuryaSiddhanta", "Tropical")
        AlertDialog(
            onDismissRequest = { showAyanamsaDialog = false },
            title = { Text("Select Ayanamsa") },
            text = {
                Column {
                    options.forEach { opt ->
                        val isSelected = opt == profileConfig.ayanamsa
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (!isSelected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        applyConfig(profileConfig.copy(ayanamsa = opt))
                                    }
                                    showAyanamsaDialog = false
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = opt,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                            if (isSelected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAyanamsaDialog = false }) { Text("Close") }
            }
        )
    }

    updateInfo?.let { info ->
        AlertDialog(
            onDismissRequest = { updateInfo = null },
            title = {
                Text(
                    if (info.isUpdateAvailable) "Update Available (v${info.latestVersion})"
                    else "You're Up to Date"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (info.isUpdateAvailable) {
                            "Installed: v${info.currentVersion} → Latest: v${info.latestVersion}\n\n" +
                                "Installing over the existing app keeps your saved charts, language, and settings intact."
                        } else {
                            "Installed version v${info.currentVersion} is the latest release."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (info.isUpdateAvailable && info.releaseNotes.isNotBlank()) {
                        Text(
                            text = info.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                if (info.isUpdateAvailable) {
                    TextButton(onClick = {
                        AppUpdateHelper.openDownload(context, info.downloadUrl)
                        updateInfo = null
                    }) { Text("Download Update") }
                } else {
                    TextButton(onClick = { updateInfo = null }) { Text("Close") }
                }
            },
            dismissButton = {
                if (info.isUpdateAvailable) {
                    TextButton(onClick = { updateInfo = null }) { Text("Close") }
                }
            }
        )
    }
}
