package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.ParcelEventEntity
import com.example.data.db.ParcelWithEvents
import com.example.data.parser.TrackingStage
import com.example.ui.components.ConfettiCanvas
import com.example.ui.components.ParcelSkeletonCard
import com.example.ui.components.PostcardPaperBackground
import com.example.ui.components.PostcardRuledDivider
import com.example.ui.components.PostcardShareDialog
import com.example.ui.components.PostmarkCancellationSeal
import com.example.ui.components.RouteCard
import com.example.ui.components.TimelineNodeIcon
import com.example.ui.components.AirmailParAvionLabel
import com.example.ui.components.BangladeshCommemorativeStamp
import com.example.ui.components.CommemorativeStampDenomination
import com.example.ui.components.CustomsClearanceStamp
import com.example.ui.components.DeliveredWaxSealStamp
import com.example.ui.components.ExpressSpeedPostCachet
import com.example.ui.components.TrackingProgressStepper
import com.example.ui.components.VintagePostcardSurface
import com.example.ui.mascot.DakbhaiMood
import com.example.ui.mascot.DakbhaiPostalScene
import com.example.ui.mascot.DakbhaiSceneType
import com.example.ui.theme.AirmailIndigo
import com.example.ui.theme.AirmailIndigoSoft
import com.example.ui.theme.AntiqueBrassSoft
import com.example.ui.theme.CourierPrimeFontFamily
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.FadedInk
import com.example.ui.theme.HeritagePostGreen
import com.example.ui.theme.HeritagePostGreenSoft
import com.example.ui.theme.KraftTan
import com.example.ui.theme.PostalCrimson
import com.example.ui.theme.PostalCrimsonSoft
import com.example.ui.theme.PostcardPaper
import com.example.ui.theme.SepiaInk
import com.example.ui.theme.VintageBorder
import com.example.ui.theme.WaxOrange
import com.example.ui.theme.WaxOrangeSoft
import com.example.util.PostcardShareData
import com.example.util.TimeFormatter
import com.example.util.TrackingStageLabels
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParcelDetailScreen(
    parcelWithEvents: ParcelWithEvents?,
    isRefreshing: Boolean,
    isBangla: Boolean,
    onBack: () -> Unit,
    onRefreshNow: () -> Unit,
    onDeleteParcel: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }

    val parcel = parcelWithEvents?.parcel
    val events = parcelWithEvents?.orderedEvents.orEmpty()
    val copiedMsg = stringResource(R.string.copied_tracking_id)
    val shareErrorMsg = stringResource(R.string.share_postcard_error)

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
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("detail_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = parcel?.nickname?.ifBlank { parcel.trackingId } ?: "",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (parcel != null && parcel.nickname.isNotBlank()) {
                                Text(
                                    text = parcel.trackingId,
                                    fontFamily = CourierPrimeFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FadedInk
                                )
                            }
                        }
                    },
                    actions = {
                        if (parcel != null) {
                            IconButton(
                                onClick = { showDeleteDialog = true },
                                modifier = Modifier.testTag("detail_delete_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.delete),
                                    tint = PostalCrimson
                                )
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            if (parcel == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.parcel_not_found))
                }
                return@Scaffold
            }

            val latestEvent = events.firstOrNull()
            val hasScans = latestEvent != null
            val latestRawStatus = latestEvent?.statusText.orEmpty()
            val latestRawLocation = latestEvent?.locationText.orEmpty()
            val activeStage = latestEvent?.stage ?: TrackingStage.UNKNOWN_UPDATE

            val mascotScene = when {
                parcel.isDelivered -> DakbhaiSceneType.WAX_SEAL_CELEBRATION
                !hasScans -> DakbhaiSceneType.POSTBOX_WATCH
                activeStage == TrackingStage.OUT_FOR_DELIVERY ||
                    activeStage == TrackingStage.ARRIVED_DELIVERY_OFFICE -> DakbhaiSceneType.DOORSTEP_DELIVERY
                activeStage == TrackingStage.INCOMING ||
                    activeStage == TrackingStage.AT_CUSTOMS ||
                    activeStage == TrackingStage.CLEARED_CUSTOMS -> DakbhaiSceneType.STAMP_DESK
                activeStage == TrackingStage.LEFT_ORIGIN -> DakbhaiSceneType.AIRMAIL_FLIGHT
                else -> DakbhaiSceneType.POSTBOX_WATCH
            }
            val mascotMood = when {
                parcel.isDelivered -> DakbhaiMood.PARTY
                hasScans && activeStage.isProblem -> DakbhaiMood.WORRIED
                isRefreshing -> DakbhaiMood.EXCITED
                else -> DakbhaiMood.HAPPY
            }

            val statusCardBg = when {
                parcel.isDelivered -> HeritagePostGreenSoft
                hasScans && activeStage.isProblem -> WaxOrangeSoft
                activeStage == TrackingStage.AT_CUSTOMS -> AntiqueBrassSoft
                activeStage == TrackingStage.OUT_FOR_DELIVERY -> PostalCrimsonSoft
                hasScans -> AirmailIndigoSoft
                else -> KraftTan.copy(alpha = 0.55f)
            }
            val statusCardFg = when {
                parcel.isDelivered -> HeritagePostGreen
                hasScans && activeStage.isProblem -> WaxOrange
                activeStage == TrackingStage.AT_CUSTOMS -> Color(0xFF8C5D00)
                activeStage == TrackingStage.OUT_FOR_DELIVERY -> PostalCrimson
                hasScans -> AirmailIndigo
                else -> FadedInk
            }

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
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "top_stepper") {
                        VintagePostcardSurface(
                            showAirmailTop = false,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TrackingProgressStepper(
                                    currentStepIndex = if (hasScans) parcelWithEvents.highestStepperIndex else 0,
                                    isDelivered = parcel.isDelivered,
                                    isProblem = hasScans && activeStage.isProblem
                                )
                            }
                        }
                    }

                    item(key = "route_and_status_chip") {
                        VintagePostcardSurface(
                            showAirmailTop = true,
                            borderColor = when {
                                parcel.isDelivered -> HeritagePostGreen
                                hasScans && activeStage.isProblem -> WaxOrange.copy(alpha = 0.65f)
                                else -> VintageBorder
                            },
                            elevation = 3.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                RouteCard(
                                    sendingCountryCode = parcel.sendingCountryCode,
                                    isDelivered = parcel.isDelivered,
                                    isBangla = isBangla,
                                    progressPercent = if (hasScans) activeStage.progressPercent else 0.08f,
                                    isProblem = hasScans && activeStage.isProblem,
                                    compact = false
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        BangladeshCommemorativeStamp(
                                            denomination = when (activeStage) {
                                                TrackingStage.DELIVERED -> CommemorativeStampDenomination.TEN_TAKA
                                                TrackingStage.OUT_FOR_DELIVERY -> CommemorativeStampDenomination.FIVE_TAKA
                                                TrackingStage.AT_CUSTOMS, TrackingStage.CLEARED_CUSTOMS -> CommemorativeStampDenomination.ONE_TAKA
                                                TrackingStage.INCOMING -> CommemorativeStampDenomination.FIFTY_POISHA
                                                else -> CommemorativeStampDenomination.TEN_POISHA
                                            },
                                            width = 46.dp,
                                            height = 56.dp,
                                            rotationDegrees = -2f,
                                            isBangla = isBangla
                                        )
                                        when {
                                            parcel.isDelivered -> {
                                                DeliveredWaxSealStamp(isBangla = isBangla, size = 42.dp, rotationDegrees = 8f)
                                            }
                                            activeStage == TrackingStage.AT_CUSTOMS || activeStage == TrackingStage.CLEARED_CUSTOMS -> {
                                                CustomsClearanceStamp(isBangla = isBangla, rotationDegrees = 4f)
                                            }
                                            activeStage == TrackingStage.OUT_FOR_DELIVERY -> {
                                                ExpressSpeedPostCachet(isBangla = isBangla, rotationDegrees = -3f)
                                            }
                                            else -> {
                                                AirmailParAvionLabel(isBangla = isBangla, rotationDegrees = 2f)
                                            }
                                        }
                                    }

                                    PostmarkCancellationSeal(
                                        topText = stringResource(R.string.postmark_dhaka_top),
                                        centerText = if (parcel.isDelivered) "DELIV" else "TRANSIT",
                                        bottomText = "BD",
                                        inkColor = AirmailIndigo.copy(alpha = 0.7f),
                                        size = 52.dp,
                                        rotationDegrees = -8f,
                                        showWaveBars = true
                                    )
                                }

                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Surface(
                                        color = statusCardBg,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, statusCardFg.copy(alpha = 0.28f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            DakbhaiPostalScene(
                                                scene = mascotScene,
                                                mood = mascotMood,
                                                sceneWidth = 104.dp,
                                                sceneHeight = 88.dp,
                                                mascotSize = 72.dp,
                                                interactive = true
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                if (parcel.isDelivered) {
                                                    Text(
                                                        text = stringResource(R.string.delivered_celebration_title),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = HeritagePostGreen
                                                    )
                                                }
                                                Text(
                                                    text = when {
                                                        hasScans && activeStage == TrackingStage.UNKNOWN_UPDATE && latestRawStatus.isNotBlank() ->
                                                            latestRawStatus
                                                        hasScans -> stringResource(TrackingStageLabels.titleRes(activeStage))
                                                        isRefreshing -> stringResource(R.string.fetching_initial_status)
                                                        else -> stringResource(R.string.no_tracking_info_yet)
                                                    },
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = statusCardFg
                                                )
                                                val cleanLatestLocation = TimeFormatter.toTitleCaseLocation(latestRawLocation)
                                                val subtitleLine = when {
                                                    hasScans && activeStage == TrackingStage.INCOMING && cleanLatestLocation.isNotBlank() ->
                                                        stringResource(R.string.recorded_at_format, cleanLatestLocation)
                                                    else -> cleanLatestLocation
                                                }
                                                if (subtitleLine.isNotBlank()) {
                                                    Spacer(modifier = Modifier.height(3.dp))
                                                    Text(
                                                        text = subtitleLine,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium,
                                                        color = SepiaInk
                                                    )
                                                }
                                                if (hasScans && latestRawStatus.isNotBlank()) {
                                                    Spacer(modifier = Modifier.height(3.dp))
                                                    Text(
                                                        text = latestRawStatus,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = FadedInk
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (parcel.isDelivered) {
                                        ConfettiCanvas(modifier = Modifier.matchParentSize())
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.last_updated_format,
                                            TimeFormatter.formatRelativeTime(parcel.lastUpdatedEpochMs, isBangla = isBangla)
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = FadedInk
                                    )
                                    if (parcel.isDelivered) {
                                        PostmarkCancellationSeal(
                                            topText = stringResource(R.string.postmark_dhaka_top),
                                            centerText = stringResource(R.string.stage_delivered),
                                            bottomText = "BD",
                                            inkColor = HeritagePostGreen,
                                            size = 54.dp,
                                            showWaveBars = true,
                                            animateThump = true
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onRefreshNow,
                                enabled = !isRefreshing,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PostalCrimson,
                                    contentColor = CrispIvory
                                ),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(48.dp)
                                    .testTag("detail_refresh_button")
                            ) {
                                if (isRefreshing) {
                                    CircularProgressIndicator(
                                        color = CrispIvory,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.refresh_now), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Tracking ID", parcel.trackingId))
                                    scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .height(48.dp)
                                    .testTag("detail_copy_button")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.copy), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            OutlinedButton(
                                onClick = { showShareDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1.0f)
                                    .height(48.dp)
                                    .testTag("detail_share_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.share), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    if (!parcel.lastError.isNullOrBlank()) {
                        item(key = "error_note") {
                            Surface(
                                color = WaxOrangeSoft,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, WaxOrange.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = WaxOrange)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.error_could_not_reach_retry),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = WaxOrange
                                    )
                                }
                            }
                        }
                    }

                    item(key = "timeline_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.tracking_history_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = SepiaInk
                            )
                            PostcardRuledDivider(modifier = Modifier.weight(1f), dashed = true)
                        }
                    }

                    if (events.isEmpty() && isRefreshing) {
                        item(key = "loading_skeleton") {
                            ParcelSkeletonCard()
                        }
                    } else if (events.isEmpty()) {
                        item(key = "no_events") {
                            VintagePostcardSurface(
                                showAirmailTop = false,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    DakbhaiPostalScene(
                                        scene = DakbhaiSceneType.EMPTY_LETTERBOX,
                                        mood = DakbhaiMood.HAPPY,
                                        sceneWidth = 132.dp,
                                        sceneHeight = 108.dp,
                                        mascotSize = 84.dp
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.no_tracking_info_yet),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = SepiaInk,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.no_tracking_info_yet_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = FadedInk,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = events,
                            key = { _, ev -> ev.eventHash }
                        ) { index, event ->
                            val nextOlderEvent = events.getOrNull(index + 1)
                            val gapLabel = if (
                                nextOlderEvent != null &&
                                event.eventEpochMs > 0L &&
                                nextOlderEvent.eventEpochMs > 0L
                            ) {
                                TimeFormatter.formatStepGap(
                                    diffMs = event.eventEpochMs - nextOlderEvent.eventEpochMs,
                                    isBangla = isBangla
                                )
                            } else {
                                null
                            }

                            PostalLedgerTimelineRow(
                                event = event,
                                isFirst = index == 0,
                                isLast = index == events.lastIndex,
                                isBangla = isBangla,
                                stepGapLabel = gapLabel
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }

    if (showDeleteDialog && parcel != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = CrispIvory,
            shape = RoundedCornerShape(12.dp),
            title = { Text(stringResource(R.string.delete_parcel_title)) },
            text = { Text(stringResource(R.string.delete_parcel_message, parcel.trackingId)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteParcel()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PostalCrimson)
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showShareDialog && parcelWithEvents != null && parcel != null) {
        val shareData = remember(parcelWithEvents, isBangla) {
            PostcardShareData.fromParcel(context, parcelWithEvents, isBangla)
        }
        PostcardShareDialog(
            data = shareData,
            onCopyId = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("Tracking ID", parcel.trackingId))
                scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
            },
            onShareFailed = {
                scope.launch { snackbarHostState.showSnackbar(shareErrorMsg) }
            },
            onDismiss = { showShareDialog = false }
        )
    }
}

@Composable
private fun PostalLedgerTimelineRow(
    event: ParcelEventEntity,
    isFirst: Boolean,
    isLast: Boolean,
    isBangla: Boolean,
    stepGapLabel: String?
) {
    val stage = event.stage
    val friendlyTitle = if (stage == TrackingStage.UNKNOWN_UPDATE && event.statusText.isNotBlank()) {
        event.statusText
    } else {
        stringResource(TrackingStageLabels.titleRes(stage))
    }
    val cleanLocation = TimeFormatter.toTitleCaseLocation(event.locationText)
    val formattedDate = TimeFormatter.formatEventDisplayDate(
        event.eventEpochMs,
        event.timestampText,
        isBangla = isBangla
    )
    val relativeDate = if (event.eventEpochMs > 0L) {
        TimeFormatter.formatRelativeTime(event.eventEpochMs, isBangla = isBangla)
    } else {
        ""
    }

    val highlightColor = when {
        stage.isDelivered -> HeritagePostGreen
        stage.isProblem -> WaxOrange
        isFirst -> AirmailIndigo
        else -> VintageBorder
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(44.dp)
            ) {
                TimelineNodeIcon(
                    stage = stage,
                    isTopLatest = isFirst,
                    size = 40.dp
                )
                if (!isLast) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .fillMaxHeight()
                            .padding(vertical = 2.dp)
                            .background(VintageBorder, RoundedCornerShape(1.dp))
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isFirst) {
                    when {
                        stage.isDelivered -> HeritagePostGreenSoft.copy(alpha = 0.55f)
                        stage.isProblem -> WaxOrangeSoft.copy(alpha = 0.65f)
                        else -> CrispIvory
                    }
                } else {
                    CrispIvory
                },
                border = BorderStroke(
                    width = if (isFirst) 1.4.dp else 1.dp,
                    color = if (isFirst) highlightColor.copy(alpha = 0.75f) else VintageBorder
                ),
                shadowElevation = if (isFirst) 2.dp else 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = if (isLast || stepGapLabel != null) 4.dp else 10.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = friendlyTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (isFirst) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (stage.isProblem) WaxOrange else SepiaInk
                    )

                    if (cleanLocation.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = cleanLocation,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = SepiaInk.copy(alpha = 0.85f)
                        )
                    }

                    if (formattedDate.isNotBlank()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = formattedDate,
                                fontFamily = CourierPrimeFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = FadedInk
                            )
                            if (relativeDate.isNotBlank()) {
                                Surface(
                                    color = KraftTan.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = relativeDate,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FadedInk,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (event.statusText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        PostcardRuledDivider()
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = event.statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = FadedInk.copy(alpha = 0.82f)
                        )
                    }
                }
            }
        }

        if (!isLast && stepGapLabel != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.width(44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(22.dp)
                            .background(VintageBorder)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    color = KraftTan.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(0.8.dp, VintageBorder)
                ) {
                    Text(
                        text = stepGapLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = FadedInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
