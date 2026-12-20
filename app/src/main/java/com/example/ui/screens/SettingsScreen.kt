package com.example.ui.screens

import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.prefs.AppSettings
import com.example.ui.components.AirmailChevronBorder
import com.example.ui.components.PostcardPaperBackground
import com.example.ui.theme.AntiqueBrassSoft
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.FadedInk
import com.example.ui.theme.HeritagePostGreen
import com.example.ui.theme.HeritagePostGreenSoft
import com.example.ui.theme.PostalCrimson
import com.example.ui.theme.PostcardPaper
import com.example.ui.theme.SepiaInk
import com.example.ui.theme.VintageBorder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onSetIntervalHours: (Int) -> Unit,
    onSetNotificationsEnabled: (Boolean) -> Unit,
    onSetAppLanguage: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenRawResponse: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val context = LocalContext.current
    var showClearDialog by remember { mutableStateOf(false) }

    val powerManager = context.getSystemService(PowerManager::class.java)
    val isIgnoringBattery = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true

    PostcardPaperBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = PostcardPaper.copy(alpha = 0.94f),
                        titleContentColor = SepiaInk
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("settings_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    },
                    title = { Text(stringResource(R.string.settings)) }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Language Toggle (Promoted to top for quick বাংলা / English switch)
                    item {
                        SettingsCard(showAirmailTop = true) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Translate, contentDescription = null, tint = PostalCrimson)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.settings_language),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SepiaInk
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    "bn" to "বাংলা",
                                    "en" to "English",
                                    "system" to stringResource(R.string.lang_system)
                                ).forEach { (code, label) ->
                                    FilterChip(
                                        selected = settings.appLanguage == code,
                                        onClick = { onSetAppLanguage(code) },
                                        label = { Text(label, maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AntiqueBrassSoft,
                                            selectedLabelColor = SepiaInk
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("lang_chip_$code")
                                    )
                                }
                            }
                        }
                    }

                    // Refresh Interval (International auto-watch)
                    item {
                        SettingsCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = SepiaInk)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_refresh_interval),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SepiaInk
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_refresh_interval_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = FadedInk
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(1, 2, 4, 6).forEach { hrs ->
                                    val selected = settings.refreshIntervalHours == hrs
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSetIntervalHours(hrs) },
                                        label = { Text(stringResource(R.string.hours_short, hrs), maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AntiqueBrassSoft,
                                            selectedLabelColor = SepiaInk
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("interval_${hrs}h")
                                    )
                                }
                            }
                        }
                    }

                    // Notifications Toggle
                    item {
                        SettingsCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = SepiaInk)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_notifications),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SepiaInk
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_notifications_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = FadedInk
                                    )
                                }
                                Switch(
                                    checked = settings.notificationsEnabled,
                                    onCheckedChange = onSetNotificationsEnabled,
                                    modifier = Modifier.testTag("notifications_switch")
                                )
                            }
                        }
                    }

                    // Battery Optimization Shortcut
                    item {
                        SettingsCard(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = SepiaInk)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_battery_opt),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SepiaInk
                                    )
                                    Text(
                                        text = if (isIgnoringBattery) {
                                            stringResource(R.string.battery_unrestricted_ok)
                                        } else {
                                            stringResource(R.string.battery_restricted_tap)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isIgnoringBattery) HeritagePostGreen else FadedInk
                                    )
                                }
                                if (isIgnoringBattery) {
                                    Surface(color = HeritagePostGreenSoft, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = "OK",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = HeritagePostGreen,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                } else {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                                }
                            }
                        }
                    }

                    // Clear History
                    item {
                        SettingsCard(
                            onClick = { showClearDialog = true },
                            testTag = "clear_history_button"
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = PostalCrimson)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_clear_history),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PostalCrimson
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_clear_history_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = FadedInk
                                    )
                                }
                            }
                        }
                    }

                    // About
                    item {
                        SettingsCard(
                            onClick = onOpenAbout,
                            testTag = "open_about_button"
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Info, contentDescription = null, tint = SepiaInk)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_about),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = SepiaInk
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_about_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = FadedInk
                                    )
                                }
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                            }
                        }
                    }

                    // Quiet diagnostic viewer tucked cleanly at the very bottom
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_raw_response_button")
                                .clickable(onClick = onOpenRawResponse)
                                .padding(horizontal = 8.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, tint = FadedInk)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.settings_raw_response),
                                style = MaterialTheme.typography.labelMedium,
                                color = FadedInk,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = FadedInk
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = CrispIvory,
            shape = RoundedCornerShape(12.dp),
            title = { Text(stringResource(R.string.clear_history_confirm_title)) },
            text = { Text(stringResource(R.string.clear_history_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        onClearHistory()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PostalCrimson)
                ) {
                    Text(stringResource(R.string.clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    showAirmailTop: Boolean = false,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
    content: @Composable () -> Unit
) {
    val baseMod = Modifier
        .fillMaxWidth()
        .let { if (testTag != null) it.testTag(testTag) else it }
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CrispIvory,
        border = BorderStroke(1.dp, VintageBorder),
        modifier = baseMod
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (showAirmailTop) {
                AirmailChevronBorder(height = 4.dp)
            }
            Column(modifier = Modifier.padding(16.dp)) {
                content()
            }
        }
    }
}
