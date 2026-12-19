package com.example.vedicjyotish.ui.apple

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.example.vedicjyotish.data.astrology.*
import com.example.vedicjyotish.theme.*
import com.google.gson.JsonObject
import java.util.Locale

@Composable
fun MatchScreen(
    activeProfile: SavedBirthProfile,
    profileConfig: OfflineProfileConfig,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var partnerProfile by remember {
        mutableStateOf(
            ProfileStore.loadProfiles(context).lastOrNull() ?: activeProfile
        )
    }
    var showAddPartnerDialog by remember { mutableStateOf(false) }
    var matchJson by remember { mutableStateOf<JsonObject?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(activeProfile, partnerProfile, profileConfig) {
        isLoading = true
        matchJson = runCatching {
            OfflineJyotishRepository.computeCompatibility(
                context, activeProfile.toBirthInput(), partnerProfile.toBirthInput()
            )
        }.getOrNull()
        isLoading = false
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "match_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Match",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Ashtakoota Guna Milan",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = { showAddPartnerDialog = true },
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Partner")
                }
            }
        }

        item(key = "partner_picker") {
            val profiles = remember(showAddPartnerDialog, partnerProfile) {
                ProfileStore.loadProfiles(context)
            }
            AppleGroupedCard {
                AppleKeyValueRow(
                    label = "Person 1",
                    value = "${activeProfile.name} (${activeProfile.date})"
                )
                AppleKeyValueRow(
                    label = "Person 2",
                    value = "${partnerProfile.name} (${partnerProfile.date})",
                    showDivider = profiles.isNotEmpty()
                )
                if (profiles.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Select Partner Profile",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        profiles.forEach { p ->
                            FilterChip(
                                selected = p.id == partnerProfile.id,
                                onClick = {
                                    if (p.id != partnerProfile.id) {
                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        partnerProfile = p
                                    }
                                },
                                label = { Text(p.name) },
                                shape = RoundedCornerShape(14.dp)
                            )
                        }
                    }
                }
            }
        }

        if (isLoading) {
            item(key = "match_loading") { VedicShimmerCard(lineCount = 6) }
        } else if (matchJson == null) {
            item(key = "match_error") { VedicUnavailableCard("Guna Milan") }
        } else {
            item(key = "match_score") {
                val m = matchJson!!
                val score = m.num("total_score", m.num("score", 0.0))
                val maxScore = m.num("max_score", 36.0).coerceAtLeast(1.0)
                val progress = (score / maxScore).toFloat().coerceIn(0f, 1f)
                val verdictText = m.str("verdict", m.str("recommendation", "")).ifBlank {
                    when {
                        score >= 25.0 -> "Excellent Match"
                        score >= 18.0 -> "Good / Recommended"
                        else -> "Low Ashtakoota Score"
                    }
                }
                val scoreColor = when {
                    score >= 25.0 -> AppleGreen
                    score >= 18.0 -> AppleOrange
                    else -> AppleRed
                }
                AppleGroupedCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("TOTAL COMPATIBILITY", style = MaterialTheme.typography.labelSmall)
                        VedicBadge(text = verdictText, accentColor = scoreColor)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = String.format(Locale.US, "%.1f / %.0f", score, maxScore),
                        style = MaterialTheme.typography.displaySmall,
                        color = scoreColor
                    )
                    Spacer(Modifier.height(8.dp))
                    val animatedProgress by animateFloatAsState(
                        targetValue = progress,
                        animationSpec = tween(durationMillis = 700),
                        label = "match_progress"
                    )
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = scoreColor
                    )
                    val kootas = m.arr("kootas") ?: m.arr("ashtakoota")
                    if (kootas != null && kootas.size() > 0) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(thickness = 0.5.dp)
                        for (i in 0 until kootas.size()) {
                            val k = kootas[i].asJsonObject
                            val kName = k.str("name", k.str("koota", "Koota ${i + 1}"))
                            val kPts = k.num("score", k.num("obtained", 0.0))
                            val kMax = k.num("max", k.num("maximum", 0.0))
                            AppleKeyValueRow(
                                label = kName,
                                value = if (kMax > 0) String.format(Locale.US, "%.1f / %.0f", kPts, kMax) else "$kPts",
                                showDivider = i < kootas.size() - 1
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAddPartnerDialog) {
        AddBirthProfileDialog(
            onDismiss = { showAddPartnerDialog = false },
            onSave = { newPartner ->
                val list = ProfileStore.loadProfiles(context).toMutableList()
                list.add(newPartner)
                ProfileStore.saveProfiles(context, list)
                partnerProfile = newPartner
                showAddPartnerDialog = false
            }
        )
    }
}
