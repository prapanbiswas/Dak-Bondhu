package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.db.MailType
import com.example.data.prefs.SettingsDataStore
import com.example.notifications.ParcelNotificationHelper
import com.example.ui.MainViewModel
import com.example.ui.components.AirmailChevronBorder
import com.example.ui.components.PostcardPaperBackground
import com.example.ui.components.PostmarkCancellationSeal
import com.example.ui.mascot.DakbhaiMascot
import com.example.ui.mascot.DakbhaiMood
import com.example.ui.mascot.DakbhaiPostalScene
import com.example.ui.mascot.DakbhaiSceneType
import com.example.data.update.UpdateCheckResult
import com.example.ui.dialogs.AppUpdateDialog
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AddParcelBottomSheet
import com.example.ui.screens.DomesticParcelDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ParcelDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AirmailIndigo
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.DakBondhuTheme
import com.example.ui.theme.FadedInk
import com.example.ui.theme.PostalCrimson
import com.example.ui.theme.PostcardPaper
import com.example.ui.theme.SepiaInk
import kotlinx.coroutines.delay
import java.util.Locale

object Routes {
    const val HOME = "home"
    const val DETAIL = "detail/{trackingId}"
    const val SETTINGS = "settings"
    const val ABOUT = "about"

    fun detail(trackingId: String) = "detail/${Uri.encode(trackingId)}"
}

class MainActivity : ComponentActivity() {

    private val pendingDeepLinkId = mutableStateOf<String?>(null)
    private var appliedLanguage: String = SettingsDataStore.DEFAULT_LANGUAGE

    override fun attachBaseContext(newBase: Context) {
        val langCode = SettingsDataStore.readLanguageSync(newBase)
        appliedLanguage = langCode
        val localizedBase = if (langCode == "system") {
            newBase
        } else {
            val locale = Locale.forLanguageTag(langCode)
            val config = Configuration(newBase.resources.configuration).apply {
                setLocale(locale)
                setLayoutDirection(locale)
            }
            newBase.createConfigurationContext(config)
        }
        super.attachBaseContext(localizedBase)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        pendingDeepLinkId.value = intent?.getStringExtra(ParcelNotificationHelper.EXTRA_TRACKING_ID)

        val app = application as DakBondhuApp
        val factory = MainViewModel.Factory(
            repository = app.container.repository,
            settingsDataStore = app.container.settingsDataStore,
            updateManager = app.container.updateManager
        )
        val isBangla = when (appliedLanguage) {
            "bn" -> true
            "en" -> false
            else -> Locale.getDefault().language.equals("bn", ignoreCase = true)
        }

        setContent {
            val viewModel: MainViewModel = viewModel(factory = factory)
            DakBondhuTheme {
                DakBondhuRoot(
                    viewModel = viewModel,
                    isBangla = isBangla,
                    deepLinkTrackingId = pendingDeepLinkId.value,
                    onConsumeDeepLink = { pendingDeepLinkId.value = null },
                    onLanguageSelected = { lang ->
                        SettingsDataStore.saveLanguageSync(this, lang)
                        viewModel.setAppLanguage(lang)
                        if (lang != appliedLanguage) {
                            recreate()
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val trackingId = intent.getStringExtra(ParcelNotificationHelper.EXTRA_TRACKING_ID)
        if (!trackingId.isNullOrBlank()) {
            pendingDeepLinkId.value = trackingId
        }
    }
}

@Composable
private fun DakBondhuRoot(
    viewModel: MainViewModel,
    isBangla: Boolean,
    deepLinkTrackingId: String?,
    onConsumeDeepLink: () -> Unit,
    onLanguageSelected: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()

    val parcels by viewModel.parcels.collectAsStateWithLifecycle()
    val activeMailTab by viewModel.activeMailTab.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val lastRefreshSummary by viewModel.lastRefreshSummary.collectAsStateWithLifecycle()
    val updateCheckResult by viewModel.updateCheckResult.collectAsStateWithLifecycle()
    val downloadStatus by viewModel.downloadStatus.collectAsStateWithLifecycle()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsStateWithLifecycle()

    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    var addSheetInitialType by rememberSaveable { mutableStateOf(MailType.INTERNATIONAL.name) }
    var showBatteryDialog by rememberSaveable { mutableStateOf(false) }
    var showSplash by rememberSaveable { mutableStateOf(deepLinkTrackingId == null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val alreadyExistsText = stringResource(R.string.parcel_already_exists)
    val invalidIdText = stringResource(R.string.err_id_format)
    val undoLabel = stringResource(R.string.undo)

    LaunchedEffect(Unit) {
        if (showSplash) {
            delay(800L)
            showSplash = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                viewModel.onAppForegrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.markNotificationPermissionRequested()
        val pm = context.getSystemService(PowerManager::class.java)
        val ignoring = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        if (!ignoring && !settings.hasShownBatteryPrompt) {
            showBatteryDialog = true
        }
    }

    LaunchedEffect(showSplash, settings.hasRequestedNotificationPermission, settings.hasShownBatteryPrompt) {
        if (showSplash) return@LaunchedEffect

        val needsNotifPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED

        if (needsNotifPerm && !settings.hasRequestedNotificationPermission) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val pm = context.getSystemService(PowerManager::class.java)
            val ignoring = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
            if (!ignoring && !settings.hasShownBatteryPrompt) {
                showBatteryDialog = true
            }
        }
    }

    LaunchedEffect(deepLinkTrackingId) {
        val targetId = deepLinkTrackingId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        showSplash = false
        runCatching {
            navController.navigate(Routes.detail(targetId)) {
                launchSingleTop = true
            }
        }
        onConsumeDeepLink()
    }

    LaunchedEffect(Unit) {
        viewModel.uiEvents.collect { ev ->
            when (ev) {
                is MainViewModel.UiEvent.ParcelAlreadyExists -> {
                    snackbarHostState.showSnackbar("$alreadyExistsText (${ev.trackingId})")
                }
                is MainViewModel.UiEvent.InvalidTrackingId -> {
                    snackbarHostState.showSnackbar(invalidIdText)
                }
                is MainViewModel.UiEvent.ParcelDeleted -> {
                    val label = ev.deleted.parcel.nickname.ifBlank { ev.deleted.parcel.trackingId }
                    val res = snackbarHostState.showSnackbar(
                        message = context.getString(R.string.parcel_removed_msg, label),
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.restoreParcel(ev.deleted)
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = PostcardPaper
        ) { _ ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        parcels = parcels,
                        activeMailTab = activeMailTab,
                        settings = settings,
                        isRefreshing = isRefreshing,
                        lastRefreshSummary = lastRefreshSummary,
                        isBangla = isBangla,
                        updateCheckResult = updateCheckResult,
                        onOpenUpdateDialog = { viewModel.openUpdateDialog() },
                        onSelectTab = { viewModel.setActiveMailTab(it) },
                        onRefresh = { viewModel.pullToRefresh() },
                        onOpenAddParcel = { type ->
                            addSheetInitialType = type.name
                            showAddSheet = true
                        },
                        onOpenParcelDetail = { trackingId ->
                            navController.navigate(Routes.detail(trackingId))
                        },
                        onDeleteParcel = { trackingId ->
                            viewModel.deleteParcel(trackingId, emitUndo = true)
                        },
                        onOpenSettings = {
                            navController.navigate(Routes.SETTINGS)
                        }
                    )
                }

                composable(
                    route = Routes.DETAIL,
                    arguments = listOf(navArgument("trackingId") { type = NavType.StringType })
                ) { backStackEntry ->
                    val trackingId = backStackEntry.arguments?.getString("trackingId").orEmpty()
                    val parcelWithEvents by remember(trackingId) {
                        viewModel.observeParcel(trackingId)
                    }.collectAsStateWithLifecycle(initialValue = null)

                    if (parcelWithEvents?.parcel?.isDomestic == true) {
                        DomesticParcelDetailScreen(
                            parcelWithEvents = parcelWithEvents,
                            isBangla = isBangla,
                            onBack = { navController.popBackStack() },
                            onToggleDelivered = { delivered ->
                                viewModel.setDomesticDelivered(trackingId, delivered)
                            },
                            onDeleteParcel = {
                                viewModel.deleteParcel(trackingId)
                                navController.popBackStack()
                            }
                        )
                    } else {
                        ParcelDetailScreen(
                            parcelWithEvents = parcelWithEvents,
                            isRefreshing = isRefreshing,
                            isBangla = isBangla,
                            onBack = { navController.popBackStack() },
                            onRefreshNow = { viewModel.refreshSingle(trackingId) },
                            onDeleteParcel = {
                                viewModel.deleteParcel(trackingId)
                                navController.popBackStack()
                            }
                        )
                    }
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        settings = settings,
                        onBack = { navController.popBackStack() },
                        onSetIntervalHours = { viewModel.updateRefreshInterval(it) },
                        onSetNotificationsEnabled = { viewModel.setNotificationsEnabled(it) },
                        onSetAppLanguage = onLanguageSelected,
                        onClearHistory = { viewModel.clearAllHistory() },
                        onOpenAbout = { navController.navigate(Routes.ABOUT) },
                        updateCheckResult = updateCheckResult,
                        onCheckForUpdates = { viewModel.checkForUpdates(isUserInitiated = true) },
                        onOpenUpdateDialog = { viewModel.openUpdateDialog() }
                    )
                }

                composable(Routes.ABOUT) {
                    AboutScreen(
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }

        if (showAddSheet) {
            val initialType = runCatching { MailType.valueOf(addSheetInitialType) }
                .getOrDefault(MailType.INTERNATIONAL)
            AddParcelBottomSheet(
                initialMailType = initialType,
                isBangla = isBangla,
                onAddParcel = { id, nickname, mailType ->
                    viewModel.addParcel(id, nickname, mailType) { addedId, _ ->
                        showAddSheet = false
                        navController.navigate(Routes.detail(addedId))
                    }
                },
                onDismiss = { showAddSheet = false }
            )
        }

        if (showBatteryDialog) {
            AlertDialog(
                onDismissRequest = {
                    viewModel.markBatteryPromptShown()
                    showBatteryDialog = false
                },
                containerColor = CrispIvory,
                shape = RoundedCornerShape(12.dp),
                icon = {
                    DakbhaiMascot(mood = DakbhaiMood.HAPPY, size = 72.dp)
                },
                title = {
                    Text(
                        text = stringResource(R.string.battery_dialog_title),
                        textAlign = TextAlign.Center
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.battery_dialog_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = FadedInk
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.markBatteryPromptShown()
                            showBatteryDialog = false
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PostalCrimson,
                            contentColor = CrispIvory
                        )
                    ) {
                        Text(stringResource(R.string.battery_dialog_allow))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            viewModel.markBatteryPromptShown()
                            showBatteryDialog = false
                        }
                    ) {
                        Text(stringResource(R.string.maybe_later))
                    }
                }
            )
        }

        if (showUpdateDialog && updateCheckResult is UpdateCheckResult.UpdateAvailable) {
            val available = updateCheckResult as UpdateCheckResult.UpdateAvailable
            AppUpdateDialog(
                release = available.release,
                currentVersion = available.currentVersion,
                downloadStatus = downloadStatus,
                isBangla = isBangla,
                onDownloadAndInstall = { viewModel.downloadAndInstallUpdate(available.release) },
                onInstallDownloaded = { file -> viewModel.installDownloadedApk(file) },
                onDismiss = { viewModel.dismissUpdateDialog() }
            )
        }

        AnimatedVisibility(
            visible = showSplash,
            exit = fadeOut()
        ) {
            PostcardPaperBackground {
                AirmailChevronBorder(
                    height = 8.dp,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp)
                ) {
                    DakbhaiPostalScene(
                        scene = DakbhaiSceneType.POSTBOX_WATCH,
                        mood = DakbhaiMood.EXCITED,
                        sceneWidth = 186.dp,
                        sceneHeight = 148.dp,
                        mascotSize = 118.dp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.header_brand_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = SepiaInk,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.splash_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = FadedInk,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    PostmarkCancellationSeal(
                        topText = stringResource(R.string.postmark_dhaka_top),
                        centerText = stringResource(R.string.postmark_dak_center),
                        bottomText = "BD",
                        inkColor = AirmailIndigo.copy(alpha = 0.72f),
                        size = 58.dp,
                        showWaveBars = true,
                        animateThump = true
                    )
                }
                AirmailChevronBorder(
                    height = 8.dp,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}
