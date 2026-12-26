package com.example.ui.dialogs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileDownloadDone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.update.AppReleaseInfo
import com.example.data.update.DownloadStatus
import com.example.ui.components.AirmailChevronBorder
import com.example.ui.components.BangladeshCommemorativeStamp
import com.example.ui.components.CommemorativeStampDenomination
import com.example.ui.components.PostcardRuledDivider
import com.example.ui.components.PostmarkCancellationSeal
import com.example.ui.theme.AirmailIndigo
import com.example.ui.theme.AntiqueBrass
import com.example.ui.theme.CourierPrimeFontFamily
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.FadedInk
import com.example.ui.theme.HeritagePostGreen
import com.example.ui.theme.HeritagePostGreenSoft
import com.example.ui.theme.LedgerRule
import com.example.ui.theme.NotoSerifBengaliFontFamily
import com.example.ui.theme.PostalCrimson
import com.example.ui.theme.PostcardPaper
import com.example.ui.theme.SepiaInk
import com.example.ui.theme.VintageBorder
import java.io.File

/**
 * Vintage telegram / special postal dispatch modal for in-app updates.
 */
@Composable
fun AppUpdateDialog(
    release: AppReleaseInfo,
    currentVersion: String,
    downloadStatus: DownloadStatus,
    isBangla: Boolean,
    onDownloadAndInstall: () -> Unit,
    onInstallDownloaded: (File) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CrispIvory,
            border = BorderStroke(1.2.dp, VintageBorder),
            shadowElevation = 8.dp,
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .fillMaxWidth()
                .testTag("app_update_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                AirmailChevronBorder(height = 6.dp)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    // Header row with close button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PostmarkCancellationSeal(
                                topText = if (isBangla) "জরুরি ডাক" else "EXPRESS",
                                centerText = "UPDATE",
                                bottomText = release.displayVersion,
                                inkColor = AirmailIndigo,
                                size = 50.dp,
                                rotationDegrees = -6f
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.update_dialog_title),
                                    fontFamily = NotoSerifBengaliFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    lineHeight = 22.sp,
                                    color = SepiaInk
                                )
                                Text(
                                    text = stringResource(R.string.update_dialog_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FadedInk
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.close),
                                tint = FadedInk
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    PostcardRuledDivider(color = LedgerRule, dashed = true)
                    Spacer(modifier = Modifier.height(14.dp))

                    // Version transition card
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PostcardPaper,
                        border = BorderStroke(1.dp, VintageBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Column {
                                Text(
                                    text = if (isBangla) "বর্তমান সংস্করণ" else "Installed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FadedInk
                                )
                                Text(
                                    text = "v$currentVersion",
                                    fontFamily = CourierPrimeFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = SepiaInk
                                )
                            }

                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = PostalCrimson,
                                modifier = Modifier.size(20.dp)
                            )

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (isBangla) "নতুন সংস্করণ" else "New Edition",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HeritagePostGreen
                                )
                                Text(
                                    text = "v${release.displayVersion}",
                                    fontFamily = CourierPrimeFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = HeritagePostGreen
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Instant download badge (~3.2 MB)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "⚡",
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.update_size_instant_note, release.formattedSize),
                            style = MaterialTheme.typography.labelSmall,
                            color = AntiqueBrass
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Release notes section
                    if (release.releaseNotes.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.update_release_notes_label),
                            fontFamily = NotoSerifBengaliFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = SepiaInk
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = CrispIvory,
                            border = BorderStroke(0.8.dp, VintageBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 140.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(10.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = release.releaseNotes.trim(),
                                    fontFamily = CourierPrimeFontFamily,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = SepiaInk
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // Download / Installation action area
                    when (downloadStatus) {
                        is DownloadStatus.Idle -> {
                            Button(
                                onClick = onDownloadAndInstall,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PostalCrimson,
                                    contentColor = CrispIvory
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("download_update_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.download_and_install, release.formattedSize),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        is DownloadStatus.Downloading -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(R.string.downloading_update, downloadStatus.percent),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = SepiaInk
                                    )
                                    val mbDownloaded = "%.1f".format(downloadStatus.bytesDownloaded / (1024.0 * 1024.0))
                                    val mbTotal = "%.1f MB".format(downloadStatus.totalBytes / (1024.0 * 1024.0))
                                    Text(
                                        text = "$mbDownloaded / $mbTotal",
                                        fontFamily = CourierPrimeFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FadedInk
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { downloadStatus.percent / 100f },
                                    color = PostalCrimson,
                                    trackColor = PostcardPaper,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }

                        is DownloadStatus.ReadyToInstall -> {
                            Button(
                                onClick = { onInstallDownloaded(downloadStatus.apkFile) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = HeritagePostGreen,
                                    contentColor = CrispIvory
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("install_update_now_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FileDownloadDone,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.install_now),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        is DownloadStatus.Error -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.download_failed),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PostalCrimson,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onDownloadAndInstall,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.retry))
                                }
                            }
                        }
                    }
                }

                AirmailChevronBorder(height = 6.dp)
            }
        }
    }
}

/**
 * Subtle vintage postal banner shown on HomeScreen when a new release is available.
 */
@Composable
fun AppUpdateBanner(
    release: AppReleaseInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = CrispIvory,
        border = BorderStroke(1.2.dp, PostalCrimson.copy(alpha = 0.5f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_update_banner")
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AirmailChevronBorder(height = 4.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                // Mini 5T mascot commemorative stamp
                BangladeshCommemorativeStamp(
                    denomination = CommemorativeStampDenomination.FIVE_TAKA,
                    width = 38.dp,
                    height = 46.dp,
                    rotationDegrees = -4f,
                    showCancellation = false
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = PostalCrimson
                        ) {
                            Text(
                                text = "UPDATE",
                                fontFamily = CourierPrimeFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp,
                                color = CrispIvory,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "v${release.displayVersion} (${release.formattedSize})",
                            fontFamily = CourierPrimeFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = SepiaInk
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.update_available_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = FadedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = CircleShape,
                    color = PostalCrimson.copy(alpha = 0.12f),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = PostalCrimson,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
