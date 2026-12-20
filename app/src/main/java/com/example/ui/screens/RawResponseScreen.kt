package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.db.ParcelWithEvents
import com.example.data.prefs.AppSettings
import com.example.ui.components.PostcardPaperBackground
import com.example.ui.theme.CourierPrimeFontFamily
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.FadedInk
import com.example.ui.theme.PostcardPaper
import com.example.ui.theme.SepiaInk
import com.example.ui.theme.VintageBorder
import com.example.util.TimeFormatter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RawResponseScreen(
    settings: AppSettings,
    parcels: List<ParcelWithEvents>,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val parcelsWithRaw = remember(parcels) {
        parcels.filter { !it.parcel.rawHtml.isNullOrBlank() }
    }
    var selectedParcelId by remember(parcelsWithRaw) {
        mutableStateOf(parcelsWithRaw.firstOrNull()?.parcel?.trackingId)
    }

    val activeHtml = remember(selectedParcelId, parcelsWithRaw, settings) {
        val selectedParcel = parcelsWithRaw.firstOrNull { it.parcel.trackingId == selectedParcelId }
        selectedParcel?.parcel?.rawHtml ?: settings.lastDebugRawHtml
    }
    val activeTrackingLabel = remember(selectedParcelId, parcelsWithRaw, settings) {
        val selectedParcel = parcelsWithRaw.firstOrNull { it.parcel.trackingId == selectedParcelId }
        selectedParcel?.parcel?.trackingId ?: settings.lastDebugTrackingId
    }

    val copiedText = stringResource(R.string.copied_raw_html)

    PostcardPaperBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = PostcardPaper.copy(alpha = 0.94f),
                        titleContentColor = SepiaInk
                    ),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    },
                    title = { Text(stringResource(R.string.settings_raw_response)) },
                    actions = {
                        if (activeHtml.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("Raw HTML", activeHtml))
                                    scope.launch { snackbarHostState.showSnackbar(copiedText) }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = stringResource(R.string.copy)
                                )
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (parcelsWithRaw.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            parcelsWithRaw.forEach { item ->
                                FilterChip(
                                    selected = item.parcel.trackingId == selectedParcelId,
                                    onClick = { selectedParcelId = item.parcel.trackingId },
                                    label = { Text(item.parcel.trackingId, fontFamily = CourierPrimeFontFamily) }
                                )
                            }
                        }
                    }

                    if (activeTrackingLabel.isNotBlank()) {
                        Text(
                            text = "$activeTrackingLabel • ${TimeFormatter.formatClockTime(settings.lastDebugTimestampMs)}",
                            fontFamily = CourierPrimeFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = FadedInk
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CrispIvory,
                        border = BorderStroke(1.dp, VintageBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        if (activeHtml.isBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.raw_response_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FadedInk
                                )
                            }
                        } else {
                            Text(
                                text = activeHtml,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = CourierPrimeFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp
                                ),
                                color = SepiaInk,
                                modifier = Modifier
                                    .padding(14.dp)
                                    .verticalScroll(rememberScrollState())
                                    .horizontalScroll(rememberScrollState())
                            )
                        }
                    }
                }
            }
        }
    }
}
