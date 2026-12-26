package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.MailType
import com.example.data.db.ParcelWithEvents
import com.example.data.parser.TrackingStage
import com.example.data.prefs.AppSettings
import com.example.data.repository.RefreshSummary
import com.example.ui.components.AirmailChevronBorder
import com.example.ui.components.MiniFiveDotProgressBar
import com.example.ui.components.ParcelSkeletonCard
import com.example.ui.components.PerforatedStampBadge
import com.example.ui.components.PostcardCornerHeader
import com.example.ui.components.PostcardPaperBackground
import com.example.ui.components.PostcardRuledDivider
import com.example.ui.components.PostmarkCancellationSeal
import com.example.ui.components.RouteCard
import com.example.ui.components.VintagePostcardSurface
import com.example.ui.components.WaxSealPill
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
import com.example.ui.theme.SepiaInk
import com.example.ui.theme.VintageBorder
import com.example.ui.theme.WaxOrange
import com.example.ui.theme.WaxOrangeSoft
import com.example.data.update.UpdateCheckResult
import com.example.ui.components.AirmailParAvionLabel
import com.example.ui.components.BangladeshCommemorativeStamp
import com.example.ui.components.CommemorativeStampDenomination
import com.example.ui.components.CustomsClearanceStamp
import com.example.ui.components.DeliveredWaxSealStamp
import com.example.ui.components.ExpressSpeedPostCachet
import com.example.ui.dialogs.AppUpdateBanner
import com.example.util.CountryCatalog
import com.example.util.TimeFormatter
import com.example.util.TrackingIdValidator
import com.example.util.TrackingStageLabels

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    parcels: List<ParcelWithEvents>,
    activeMailTab: MailType,
    settings: AppSettings,
    isRefreshing: Boolean,
    lastRefreshSummary: RefreshSummary?,
    isBangla: Boolean,
    updateCheckResult: UpdateCheckResult = UpdateCheckResult.Idle,
    onOpenUpdateDialog: () -> Unit = {},
    onSelectTab: (MailType) -> Unit,
    onRefresh: () -> Unit,
    onOpenAddParcel: (MailType) -> Unit,
    onOpenParcelDetail: (String) -> Unit,
    onDeleteParcel: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    val internationalParcels = remember(parcels) {
        parcels.filter { !it.parcel.isDomestic }
    }
    val domesticParcels = remember(parcels) {
        parcels.filter { it.parcel.isDomestic }
    }
    val visibleParcels = if (activeMailTab == MailType.INTERNATIONAL) internationalParcels else domesticParcels

    val anyIntlError = internationalParcels.any { !it.parcel.lastError.isNullOrBlank() } ||
        (lastRefreshSummary != null && lastRefreshSummary.failedCount > 0 && lastRefreshSummary.succeededCount == 0)

    val mascotMood = when {
        activeMailTab == MailType.DOMESTIC -> DakbhaiMood.HAPPY
        isRefreshing -> DakbhaiMood.EXCITED
        anyIntlError -> DakbhaiMood.WORRIED
        lastRefreshSummary != null && lastRefreshSummary.parcelsWithNewEvents > 0 -> DakbhaiMood.EXCITED
        internationalParcels.isNotEmpty() && internationalParcels.all { it.parcel.isDelivered } -> DakbhaiMood.PARTY
        internationalParcels.isNotEmpty() -> DakbhaiMood.SLEEPY
        else -> DakbhaiMood.HAPPY
    }

    val mascotSubtitle = when {
        activeMailTab == MailType.DOMESTIC -> stringResource(R.string.domestic_tab_subtitle)
        isRefreshing -> stringResource(R.string.status_checking_post_office)
        anyIntlError -> stringResource(R.string.error_could_not_reach_retry)
        lastRefreshSummary != null && lastRefreshSummary.parcelsWithNewEvents > 0 ->
            stringResource(R.string.status_new_updates_found)
        internationalParcels.isNotEmpty() && internationalParcels.all { it.parcel.isDelivered } ->
            stringResource(R.string.status_all_delivered)
        internationalParcels.isNotEmpty() -> stringResource(R.string.status_keeping_watch)
        else -> stringResource(R.string.greeting_ready_to_watch)
    }

    val relativeUpdated = TimeFormatter.formatRelativeTime(
        epochMs = settings.lastGlobalRefreshEpochMs,
        isBangla = isBangla
    )

    PostcardPaperBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { onOpenAddParcel(activeMailTab) },
                    containerColor = PostalCrimson,
                    contentColor = CrispIvory,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_parcel_fab"),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.add_parcel)
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.add_parcel),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                )
            }
        ) { innerPadding ->
            PullToRefreshBox(
                isRefreshing = isRefreshing && activeMailTab == MailType.INTERNATIONAL,
                onRefresh = {
                    if (activeMailTab == MailType.INTERNATIONAL) onRefresh()
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 640.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = 104.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "header") {
                            PostcardGreetingHeader(
                                mascotMood = mascotMood,
                                subtitle = mascotSubtitle,
                                lastUpdatedLabel = relativeUpdated,
                                activeTab = activeMailTab,
                                isRefreshing = isRefreshing,
                                onRefresh = onRefresh,
                                onOpenSettings = onOpenSettings
                            )
                        }

                        if (updateCheckResult is UpdateCheckResult.UpdateAvailable) {
                            item(key = "in_app_update_banner") {
                                AppUpdateBanner(
                                    release = updateCheckResult.release,
                                    onClick = onOpenUpdateDialog,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                        }

                        item(key = "mail_type_tabs") {
                            MailTypePostcardTabs(
                                activeTab = activeMailTab,
                                intlCount = internationalParcels.size,
                                domesticCount = domesticParcels.size,
                                isBangla = isBangla,
                                onSelectTab = onSelectTab
                            )
                        }

                        if (visibleParcels.isEmpty()) {
                            item(key = "empty_state_${activeMailTab.name}") {
                                EmptyPostcardState(
                                    mailType = activeMailTab,
                                    onAddParcel = { onOpenAddParcel(activeMailTab) }
                                )
                            }
                        } else {
                            items(
                                items = visibleParcels,
                                key = { it.parcel.trackingId }
                            ) { item ->
                                var visible by remember { mutableStateOf(false) }
                                LaunchedEffect(item.parcel.trackingId) { visible = true }

                                AnimatedVisibility(
                                    visible = visible,
                                    enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 6 }
                                ) {
                                    if (!item.parcel.isDomestic && !item.parcel.hasFetchedOnce && isRefreshing && item.orderedEvents.isEmpty()) {
                                        ParcelSkeletonCard()
                                    } else if (item.parcel.isDomestic) {
                                        DomesticPostcardSummaryCard(
                                            item = item,
                                            isBangla = isBangla,
                                            onClick = { onOpenParcelDetail(item.parcel.trackingId) },
                                            onRequestDelete = { pendingDeleteId = item.parcel.trackingId }
                                        )
                                    } else {
                                        InternationalPostcardSummaryCard(
                                            item = item,
                                            isBangla = isBangla,
                                            onClick = { onOpenParcelDetail(item.parcel.trackingId) },
                                            onRequestDelete = { pendingDeleteId = item.parcel.trackingId }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteId?.let { targetId ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            containerColor = CrispIvory,
            shape = RoundedCornerShape(12.dp),
            title = { Text(stringResource(R.string.delete_parcel_title)) },
            text = { Text(stringResource(R.string.delete_parcel_message, targetId)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteParcel(targetId)
                        pendingDeleteId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PostalCrimson)
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun PostcardGreetingHeader(
    mascotMood: DakbhaiMood,
    subtitle: String,
    lastUpdatedLabel: String,
    activeTab: MailType,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val spinTransition = rememberInfiniteTransition(label = "sync_spin")
    val spinAngle by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "angle"
    )

    VintagePostcardSurface(
        showAirmailTop = true,
        elevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DakbhaiPostalScene(
                    scene = DakbhaiSceneType.POSTBOX_WATCH,
                    mood = mascotMood,
                    sceneWidth = 104.dp,
                    sceneHeight = 84.dp,
                    mascotSize = 68.dp,
                    interactive = true
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    PostcardCornerHeader(
                        title = stringResource(R.string.postcard_corner_label),
                        subtitle = null
                    )
                    Text(
                        text = stringResource(R.string.header_brand_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = SepiaInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = FadedInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Row {
                        if (activeTab == MailType.INTERNATIONAL) {
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier.testTag("home_refresh_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.refresh_now),
                                    tint = SepiaInk,
                                    modifier = if (isRefreshing) Modifier.rotate(spinAngle) else Modifier
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("open_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.settings),
                                tint = SepiaInk
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            PostcardRuledDivider(dashed = true)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = KraftTan.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (activeTab == MailType.INTERNATIONAL) {
                            stringResource(R.string.last_updated_format, lastUpdatedLabel)
                        } else {
                            stringResource(R.string.domestic_live_portal_badge)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = FadedInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                PostmarkCancellationSeal(
                    topText = stringResource(R.string.postmark_dhaka_top),
                    centerText = stringResource(R.string.postmark_dak_center),
                    bottomText = "BD",
                    inkColor = if (activeTab == MailType.INTERNATIONAL) {
                        AirmailIndigo.copy(alpha = 0.72f)
                    } else {
                        PostalCrimson.copy(alpha = 0.72f)
                    },
                    size = 46.dp,
                    rotationDegrees = -9f
                )
            }
        }
    }
}

@Composable
private fun MailTypePostcardTabs(
    activeTab: MailType,
    intlCount: Int,
    domesticCount: Int,
    isBangla: Boolean,
    onSelectTab: (MailType) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = KraftTan.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, VintageBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MailTypeTabButton(
                label = stringResource(R.string.international_tab_label),
                count = intlCount,
                isBangla = isBangla,
                icon = Icons.Rounded.Flight,
                selected = activeTab == MailType.INTERNATIONAL,
                selectedColor = AirmailIndigo,
                onClick = { onSelectTab(MailType.INTERNATIONAL) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_international")
            )
            MailTypeTabButton(
                label = stringResource(R.string.domestic_tab_label),
                count = domesticCount,
                isBangla = isBangla,
                icon = Icons.Rounded.LocalShipping,
                selected = activeTab == MailType.DOMESTIC,
                selectedColor = PostalCrimson,
                onClick = { onSelectTab(MailType.DOMESTIC) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_domestic")
            )
        }
    }
}

@Composable
private fun MailTypeTabButton(
    label: String,
    count: Int,
    isBangla: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    selectedColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val countTxt = if (isBangla) TimeFormatter.toBanglaDigits(count) else count.toString()
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) CrispIvory else Color.Transparent,
        border = if (selected) BorderStroke(1.2.dp, selectedColor.copy(alpha = 0.55f)) else null,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) selectedColor else FadedInk,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) SepiaInk else FadedInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (count > 0) {
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) selectedColor else VintageBorder
                ) {
                    Text(
                        text = countTxt,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) CrispIvory else SepiaInk,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun InternationalPostcardSummaryCard(
    item: ParcelWithEvents,
    isBangla: Boolean,
    onClick: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val parcel = item.parcel
    val displayName = parcel.nickname.ifBlank { parcel.trackingId }
    val serviceLabel = TrackingIdValidator.describeServicePrefix(parcel.trackingId.take(2), isBangla)
    val orderedEvents = item.orderedEvents
    val latestEvent = orderedEvents.firstOrNull()
    val hasScans = latestEvent != null

    val latestRawStatus = latestEvent?.statusText.orEmpty()
    val latestRawLocation = latestEvent?.locationText.orEmpty()
    val stage = latestEvent?.stage ?: TrackingStage.LEFT_ORIGIN

    val friendlyTitle = when {
        hasScans && stage == TrackingStage.UNKNOWN_UPDATE && latestRawStatus.isNotBlank() ->
            latestRawStatus
        hasScans -> stringResource(TrackingStageLabels.titleRes(stage))
        parcel.hasFetchedOnce -> stringResource(R.string.no_tracking_info_yet)
        else -> stringResource(R.string.fetching_initial_status)
    }
    val cleanLocation = TimeFormatter.toTitleCaseLocation(latestRawLocation)
    val subtitleLine = when {
        hasScans && stage == TrackingStage.INCOMING && cleanLocation.isNotBlank() ->
            stringResource(R.string.recorded_at_format, cleanLocation)
        else -> cleanLocation
    }

    val eventRefEpochMs = item.latestEventEpochMs.takeIf { it > 0L } ?: parcel.lastUpdatedEpochMs
    val relativeEventTime = TimeFormatter.formatRelativeTime(eventRefEpochMs, isBangla = isBangla)

    val statusBg = when {
        parcel.isDelivered -> HeritagePostGreenSoft
        hasScans && stage.isProblem -> WaxOrangeSoft
        hasScans -> AirmailIndigoSoft
        else -> KraftTan.copy(alpha = 0.55f)
    }
    val statusFg = when {
        parcel.isDelivered -> HeritagePostGreen
        hasScans && stage.isProblem -> WaxOrange
        hasScans -> AirmailIndigo
        else -> FadedInk
    }

    VintagePostcardSurface(
        showAirmailTop = true,
        borderColor = when {
            parcel.isDelivered -> HeritagePostGreen.copy(alpha = 0.65f)
            hasScans && stage.isProblem -> WaxOrange.copy(alpha = 0.6f)
            else -> VintageBorder
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parcel_card_${parcel.trackingId}")
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PerforatedStampBadge(
                    topLabel = if (isBangla) "আগত" else "IN",
                    centerEmoji = CountryCatalog.isoToFlagEmoji(parcel.sendingCountryCode),
                    codeLabel = parcel.sendingCountryCode.uppercase(),
                    denomination = "",
                    accentColor = if (parcel.isDelivered) HeritagePostGreen else AirmailIndigo,
                    stampWidth = 52.dp,
                    stampHeight = 62.dp,
                    rotationDegrees = -3f
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = SepiaInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = parcel.trackingId,
                        fontFamily = CourierPrimeFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium,
                        color = FadedInk
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    WaxSealPill(
                        label = if (parcel.isDelivered) stringResource(R.string.stage_delivered) else serviceLabel,
                        sealColor = if (parcel.isDelivered) HeritagePostGreen else AirmailIndigo
                    )
                }

                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.testTag("delete_parcel_${parcel.trackingId}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.delete),
                        tint = FadedInk
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            RouteCard(
                sendingCountryCode = parcel.sendingCountryCode,
                isDelivered = parcel.isDelivered,
                isBangla = isBangla,
                progressPercent = if (hasScans) stage.progressPercent else 0.08f,
                isProblem = hasScans && stage.isProblem,
                compact = true
            )

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                color = statusBg,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = friendlyTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = statusFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitleLine.isNotBlank()) {
                            Text(
                                text = subtitleLine,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SepiaInk.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    when {
                        parcel.isDelivered -> {
                            DeliveredWaxSealStamp(isBangla = isBangla, size = 38.dp, rotationDegrees = 8f)
                        }
                        stage == TrackingStage.AT_CUSTOMS || stage == TrackingStage.CLEARED_CUSTOMS -> {
                            CustomsClearanceStamp(isBangla = isBangla, rotationDegrees = 3f)
                        }
                        stage == TrackingStage.OUT_FOR_DELIVERY -> {
                            ExpressSpeedPostCachet(isBangla = isBangla, rotationDegrees = -4f)
                        }
                        hasScans -> {
                            AirmailParAvionLabel(isBangla = isBangla, rotationDegrees = -2f)
                        }
                    }
                }
            }

            if (!parcel.lastError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = WaxOrangeSoft,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = WaxOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.error_could_not_reach_retry),
                            style = MaterialTheme.typography.labelMedium,
                            color = WaxOrange
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            PostcardRuledDivider()
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniFiveDotProgressBar(
                    currentStepIndex = if (hasScans) item.highestStepperIndex else 0,
                    isDelivered = parcel.isDelivered,
                    isProblem = hasScans && stage.isProblem
                )
                Text(
                    text = relativeEventTime,
                    style = MaterialTheme.typography.labelSmall,
                    color = FadedInk,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DomesticPostcardSummaryCard(
    item: ParcelWithEvents,
    isBangla: Boolean,
    onClick: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val parcel = item.parcel
    val displayName = parcel.nickname.ifBlank { parcel.trackingId }
    val serviceLabel = TrackingIdValidator.describeServicePrefix(parcel.trackingId.take(2), isBangla)

    VintagePostcardSurface(
        showAirmailTop = false,
        borderColor = if (parcel.isDelivered) HeritagePostGreen.copy(alpha = 0.65f) else VintageBorder,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parcel_card_${parcel.trackingId}")
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AirmailChevronBorder(height = 4.dp)
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PerforatedStampBadge(
                        topLabel = if (isBangla) "দেশীয়" else "BD POST",
                        centerEmoji = CountryCatalog.isoToFlagEmoji("BD"),
                        codeLabel = "BD",
                        denomination = if (isBangla) "৳৫" else "",
                        accentColor = if (parcel.isDelivered) HeritagePostGreen else PostalCrimson,
                        stampWidth = 54.dp,
                        stampHeight = 62.dp,
                        rotationDegrees = -2f
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = SepiaInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = parcel.trackingId,
                            fontFamily = CourierPrimeFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            color = FadedInk
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = serviceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = FadedInk
                        )
                    }

                    IconButton(
                        onClick = onRequestDelete,
                        modifier = Modifier.testTag("delete_parcel_${parcel.trackingId}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.delete),
                            tint = FadedInk
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                PostcardRuledDivider(dashed = true)
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (parcel.isDelivered) {
                        WaxSealPill(
                            label = stringResource(R.string.stage_delivered),
                            sealColor = HeritagePostGreen,
                            icon = Icons.Rounded.CheckCircle
                        )
                    } else {
                        WaxSealPill(
                            label = stringResource(R.string.open_live_portal),
                            sealColor = PostalCrimson,
                            icon = Icons.Rounded.LocalShipping
                        )
                    }
                    Text(
                        text = TimeFormatter.formatRelativeTime(parcel.lastUpdatedEpochMs, isBangla = isBangla),
                        style = MaterialTheme.typography.labelSmall,
                        color = FadedInk
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyPostcardState(
    mailType: MailType,
    onAddParcel: () -> Unit
) {
    VintagePostcardSurface(
        showAirmailTop = true,
        elevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DakbhaiPostalScene(
                scene = if (mailType == MailType.DOMESTIC) {
                    DakbhaiSceneType.DOORSTEP_DELIVERY
                } else {
                    DakbhaiSceneType.EMPTY_LETTERBOX
                },
                mood = DakbhaiMood.HAPPY,
                sceneWidth = 156.dp,
                sceneHeight = 128.dp,
                mascotSize = 96.dp
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = if (mailType == MailType.DOMESTIC) {
                    stringResource(R.string.empty_domestic_title)
                } else {
                    stringResource(R.string.empty_parcels_title)
                },
                style = MaterialTheme.typography.headlineSmall,
                color = SepiaInk,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (mailType == MailType.DOMESTIC) {
                    stringResource(R.string.empty_domestic_subtitle)
                } else {
                    stringResource(R.string.empty_parcels_subtitle)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = FadedInk,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BangladeshCommemorativeStamp(
                    denomination = CommemorativeStampDenomination.TEN_POISHA,
                    width = 44.dp,
                    height = 54.dp,
                    rotationDegrees = -4f,
                    showCancellation = true
                )
                BangladeshCommemorativeStamp(
                    denomination = CommemorativeStampDenomination.FIFTY_POISHA,
                    width = 44.dp,
                    height = 54.dp,
                    rotationDegrees = 2f,
                    showCancellation = false
                )
                BangladeshCommemorativeStamp(
                    denomination = CommemorativeStampDenomination.FIVE_TAKA,
                    width = 44.dp,
                    height = 54.dp,
                    rotationDegrees = 5f,
                    showCancellation = true
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onAddParcel,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (mailType == MailType.DOMESTIC) PostalCrimson else AirmailIndigo,
                    contentColor = CrispIvory
                ),
                modifier = Modifier
                    .height(50.dp)
                    .testTag("empty_add_parcel_button")
            ) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.add_first_parcel),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
