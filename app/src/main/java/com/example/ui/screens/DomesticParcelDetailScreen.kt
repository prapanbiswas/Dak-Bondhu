package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.http.SslError
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import com.example.R
import com.example.data.db.ParcelWithEvents
import com.example.ui.components.PerforatedStampBadge
import com.example.ui.components.PostcardPaperBackground
import com.example.ui.components.PostcardShareDialog
import com.example.ui.components.PostmarkCancellationSeal
import com.example.ui.components.VintagePostcardSurface
import com.example.ui.components.WaxSealPill
import com.example.ui.theme.AirmailIndigo
import com.example.ui.theme.AirmailIndigoSoft
import com.example.ui.theme.AntiqueBrassSoft
import com.example.ui.theme.CourierPrimeFontFamily
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.FadedInk
import com.example.ui.theme.HeritagePostGreen
import com.example.ui.theme.PostalCrimson
import com.example.ui.theme.PostcardPaper
import com.example.ui.theme.SepiaInk
import com.example.ui.theme.VintageBorder
import com.example.ui.theme.WaxOrange
import com.example.ui.theme.WaxOrangeSoft
import com.example.util.AppConfig
import com.example.util.CountryCatalog
import com.example.util.PostcardShareData
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DomesticParcelDetailScreen(
    parcelWithEvents: ParcelWithEvents?,
    isBangla: Boolean,
    onBack: () -> Unit,
    onToggleDelivered: (Boolean) -> Unit,
    onDeleteParcel: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var useReportPortal by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef = null
        }
    }

    val activeUrl = if (useReportPortal) {
        AppConfig.DOMESTIC_PORTAL_URL
    } else {
        AppConfig.DOMESTIC_PRIMARY_PORTAL_URL
    }

    val copiedMsg = stringResource(R.string.copied_tracking_id)
    val shareErrorMsg = stringResource(R.string.share_postcard_error)
    val parcel = parcelWithEvents?.parcel

    PostcardPaperBackground {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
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
                            modifier = Modifier.testTag("domestic_back_button")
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
                            Text(
                                text = stringResource(R.string.domestic_tab_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = FadedInk
                            )
                        }
                    },
                    actions = {
                        if (parcel != null) {
                            IconButton(
                                onClick = {
                                    loadFailed = false
                                    isLoading = true
                                    webViewRef?.reload()
                                },
                                modifier = Modifier.testTag("domestic_reload_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.refresh_now),
                                    tint = SepiaInk
                                )
                            }
                            IconButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, activeUrl.toUri()))
                                    }
                                },
                                modifier = Modifier.testTag("domestic_open_browser_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = stringResource(R.string.open_in_browser),
                                    tint = AirmailIndigo
                                )
                            }
                            IconButton(
                                onClick = { showShareDialog = true },
                                modifier = Modifier.testTag("domestic_share_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.share_postcard_title),
                                    tint = AirmailIndigo
                                )
                            }
                            IconButton(
                                onClick = { showDeleteDialog = true },
                                modifier = Modifier.testTag("domestic_delete_button")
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

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Vintage Bangladesh Post Domestic Postcard Header
                VintagePostcardSurface(
                    showAirmailTop = true,
                    borderColor = if (parcel.isDelivered) HeritagePostGreen else VintageBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            PerforatedStampBadge(
                                topLabel = if (isBangla) "দেশীয়" else "BD POST",
                                centerEmoji = CountryCatalog.isoToFlagEmoji("BD"),
                                codeLabel = "BD",
                                denomination = if (isBangla) "৳৫" else "",
                                accentColor = PostalCrimson,
                                stampWidth = 50.dp,
                                stampHeight = 56.dp,
                                rotationDegrees = -3f
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = parcel.trackingId,
                                    fontFamily = CourierPrimeFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SepiaInk
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                if (parcel.isDelivered) {
                                    WaxSealPill(
                                        label = stringResource(R.string.stage_delivered),
                                        sealColor = HeritagePostGreen,
                                        icon = Icons.Rounded.CheckCircle
                                    )
                                } else {
                                    WaxSealPill(
                                        label = stringResource(R.string.domestic_live_portal_badge),
                                        sealColor = AirmailIndigo,
                                        icon = Icons.Rounded.LocalShipping
                                    )
                                }
                            }
                            if (parcel.isDelivered) {
                                PostmarkCancellationSeal(
                                    topText = if (isBangla) "ঢাকা জিপিও" else "DHAKA GPO",
                                    centerText = if (isBangla) "বিতরিত" else "DELIVERED",
                                    bottomText = "BD",
                                    inkColor = HeritagePostGreen,
                                    size = 56.dp,
                                    rotationDegrees = -10f,
                                    animateThump = true
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Tracking ID", parcel.trackingId))
                                    scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("domestic_copy_id_button")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.copy), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            Button(
                                onClick = { onToggleDelivered(!parcel.isDelivered) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (parcel.isDelivered) AirmailIndigo else HeritagePostGreen,
                                    contentColor = CrispIvory
                                ),
                                modifier = Modifier
                                    .weight(1.35f)
                                    .height(48.dp)
                                    .testTag("domestic_toggle_delivered_button")
                            ) {
                                Icon(
                                    imageVector = if (parcel.isDelivered) Icons.Rounded.LocalShipping else Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (parcel.isDelivered) {
                                        stringResource(R.string.mark_in_progress)
                                    } else {
                                        stringResource(R.string.mark_delivered)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Switch between official Bangladesh Post DMS web portals
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !useReportPortal,
                                onClick = {
                                    if (useReportPortal) {
                                        useReportPortal = false
                                        loadFailed = false
                                        isLoading = true
                                    }
                                },
                                label = { Text(stringResource(R.string.domestic_portal_primary), maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AntiqueBrassSoft,
                                    selectedLabelColor = SepiaInk
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = useReportPortal,
                                onClick = {
                                    if (!useReportPortal) {
                                        useReportPortal = true
                                        loadFailed = false
                                        isLoading = true
                                    }
                                },
                                label = { Text(stringResource(R.string.domestic_portal_report), maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AirmailIndigoSoft,
                                    selectedLabelColor = AirmailIndigo
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Embedded Official DMS Web Portal Container
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CrispIvory,
                    border = BorderStroke(1.dp, VintageBorder),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(bottom = 8.dp)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (isLoading && loadProgress in 1..99) {
                            LinearProgressIndicator(
                                progress = { loadProgress / 100f },
                                color = PostalCrimson,
                                trackColor = VintageBorder.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (loadFailed) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Surface(
                                    color = WaxOrangeSoft,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.WarningAmber,
                                            contentDescription = null,
                                            tint = WaxOrange,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.domestic_portal_error_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SepiaInk,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.domestic_portal_error_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FadedInk,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            loadFailed = false
                                            isLoading = true
                                            webViewRef?.loadUrl(activeUrl)
                                        },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(stringResource(R.string.retry))
                                    }
                                    Button(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, activeUrl.toUri()))
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = PostalCrimson),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(stringResource(R.string.open_in_browser))
                                    }
                                }
                            }
                        } else {
                            val escapedId = remember(parcel.trackingId) {
                                parcel.trackingId.filter { it.isLetterOrDigit() }
                            }
                            AndroidView(
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        webViewRef = this
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        settings.useWideViewPort = true
                                        settings.loadWithOverviewMode = true
                                        settings.builtInZoomControls = true
                                        settings.displayZoomControls = false
                                        webChromeClient = object : WebChromeClient() {
                                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                                loadProgress = newProgress
                                            }
                                        }
                                        webViewClient = object : WebViewClient() {
                                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                                isLoading = true
                                                loadFailed = false
                                            }

                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                isLoading = false
                                                // Gently attempt to prefill the tracking code into the portal's search/tracking input.
                                                val js = """
                                                    (function() {
                                                      var inputs = document.querySelectorAll('input[type="text"], input[type="search"], input[name*="track" i], input[name*="item" i], input[id*="track" i], input[id*="item" i]');
                                                      for (var i = 0; i < inputs.length; i++) {
                                                        var el = inputs[i];
                                                        if (!el.value && el.offsetParent !== null) {
                                                          el.value = '$escapedId';
                                                          el.dispatchEvent(new Event('input', { bubbles: true }));
                                                          el.dispatchEvent(new Event('change', { bubbles: true }));
                                                          break;
                                                        }
                                                      }
                                                    })();
                                                """.trimIndent()
                                                view?.evaluateJavascript(js, null)
                                            }

                                            override fun onReceivedError(
                                                view: WebView?,
                                                request: WebResourceRequest?,
                                                error: WebResourceError?
                                            ) {
                                                if (request?.isForMainFrame == true) {
                                                    isLoading = false
                                                    loadFailed = true
                                                }
                                            }

                                            override fun onReceivedSslError(
                                                view: WebView?,
                                                handler: SslErrorHandler?,
                                                error: SslError?
                                            ) {
                                                // Never bypass TLS verification on government postal portals.
                                                handler?.cancel()
                                                isLoading = false
                                                loadFailed = true
                                            }
                                        }
                                        tag = activeUrl
                                        loadUrl(activeUrl)
                                    }
                                },
                                update = { webView ->
                                    if (webView.tag != activeUrl) {
                                        webView.tag = activeUrl
                                        webView.loadUrl(activeUrl)
                                    }
                                },
                                onRelease = { webView ->
                                    webView.stopLoading()
                                    webView.destroy()
                                    if (webViewRef === webView) {
                                        webViewRef = null
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("domestic_portal_webview")
                            )
                        }
                    }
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
