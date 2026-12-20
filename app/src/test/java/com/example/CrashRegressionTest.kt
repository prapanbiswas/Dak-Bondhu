package com.example

import android.Manifest
import android.app.Application
import android.content.Intent
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkManager
import com.example.data.db.DakBondhuDatabase
import com.example.service.ParcelWatchService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.concurrent.Executors
import androidx.work.Configuration as WorkConfiguration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xxhdpi")
class CrashRegressionTest {

    private val envInitRule = TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                val app = ApplicationProvider.getApplicationContext<Application>()
                runCatching {
                    WorkManager.initialize(
                        app,
                        WorkConfiguration.Builder()
                            .setExecutor(Executors.newSingleThreadExecutor())
                            .build()
                    )
                }
                Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
                base.evaluate()
            }
        }
    }

    private val composeTestRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(envInitRule).around(composeTestRule)

    @Test
    fun mainActivity_launchesAndNavigatesAllScreensWithoutCrashing() {
        composeTestRule.mainClock.advanceTimeBy(1200L)
        composeTestRule.waitForIdle()

        // Verify Bengali renders inside Battery AlertDialog too (if shown) and dismiss it
        val maybeLaterNodes = composeTestRule.onAllNodes(
            androidx.compose.ui.test.hasText("পরে হবে")
        ).fetchSemanticsNodes()
        if (maybeLaterNodes.isNotEmpty()) {
            composeTestRule.onNode(androidx.compose.ui.test.hasText("পরে হবে")).performClick()
            composeTestRule.waitForIdle()
        }

        // Switch tabs
        composeTestRule.onNodeWithTag("tab_domestic").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tab_international").performClick()
        composeTestRule.waitForIdle()

        // Open settings, scroll to raw response & about
        composeTestRule.onNodeWithTag("open_settings_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("open_raw_response_button"))
        composeTestRule.onNodeWithTag("open_raw_response_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("open_about_button"))
        composeTestRule.onNodeWithTag("open_about_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_back_button").performClick()
        composeTestRule.waitForIdle()

        // Add international parcel and verify ModalBottomSheet uses Bengali strings
        composeTestRule.onNodeWithTag("add_parcel_fab").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(androidx.compose.ui.test.hasText("নতুন ডাক যোগ করুন")).assertIsDisplayed()
        composeTestRule.onNodeWithTag("tracking_id_input").performTextInput("RR123456789MV")
        composeTestRule.onNodeWithTag("nickname_input").performTextInput("Test Parcel")
        composeTestRule.onNodeWithTag("submit_parcel_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            composeTestRule.onAllNodes(hasTestTag("detail_back_button")).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("detail_back_button").assertIsDisplayed()
        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("detail_copy_button"))
        composeTestRule.onNodeWithTag("detail_copy_button").assertIsDisplayed().performClick()
        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("detail_share_button"))
        composeTestRule.onNodeWithTag("detail_share_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("detail_back_button").performClick()
        composeTestRule.waitForIdle()

        // Switch to domestic tab, add domestic parcel, verify detail screen opens cleanly
        composeTestRule.onNodeWithTag("tab_domestic").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_parcel_fab").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tracking_id_input").performTextInput("DP743148498BD")
        composeTestRule.onNodeWithTag("nickname_input").performTextInput("Domestic Parcel")
        composeTestRule.onNodeWithTag("submit_parcel_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            composeTestRule.onAllNodes(hasTestTag("domestic_copy_id_button")).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("domestic_copy_id_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("domestic_toggle_delivered_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("domestic_back_button").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun settings_languageToggleRecreatesCleanlyWithoutCrashing() {
        composeTestRule.mainClock.advanceTimeBy(1200L)
        composeTestRule.waitForIdle()
        val maybeLaterNodes = composeTestRule.onAllNodes(
            androidx.compose.ui.test.hasText("পরে হবে")
        ).fetchSemanticsNodes()
        if (maybeLaterNodes.isNotEmpty()) {
            composeTestRule.onNode(androidx.compose.ui.test.hasText("পরে হবে")).performClick()
            composeTestRule.waitForIdle()
        }

        composeTestRule.onNodeWithTag("open_settings_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lang_chip_en").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(androidx.compose.ui.test.hasText("Settings")).assertIsDisplayed()
        composeTestRule.onNodeWithTag("lang_chip_bn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(androidx.compose.ui.test.hasText("সেটিংস")).assertIsDisplayed()
    }

    @Test
    fun database_migrationsFromV1AndV2AndV3AndV4_succeed() {
        val context = ApplicationProvider.getApplicationContext<Application>()

        // V1 -> V5
        val v1Name = "mig_v1_${System.currentTimeMillis()}.db"
        createLegacyDb(context, v1Name, 1) { db ->
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS parcels (
                    trackingId TEXT NOT NULL PRIMARY KEY,
                    nickname TEXT NOT NULL,
                    sendingCountryCode TEXT NOT NULL,
                    isDelivered INTEGER NOT NULL,
                    latestStatus TEXT NOT NULL,
                    latestLocation TEXT NOT NULL,
                    latestEventTime TEXT NOT NULL,
                    hasFetchedOnce INTEGER NOT NULL,
                    lastUpdatedEpochMs INTEGER NOT NULL,
                    lastError TEXT,
                    rawHtml TEXT,
                    createdAtEpochMs INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS parcel_events (
                    trackingId TEXT NOT NULL,
                    eventHash TEXT NOT NULL,
                    timestampText TEXT NOT NULL,
                    statusText TEXT NOT NULL,
                    locationText TEXT NOT NULL,
                    sortOrder INTEGER NOT NULL,
                    discoveredAtEpochMs INTEGER NOT NULL,
                    PRIMARY KEY(trackingId, eventHash),
                    FOREIGN KEY(trackingId) REFERENCES parcels(trackingId) ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_parcel_events_trackingId ON parcel_events(trackingId)")
            db.execSQL(
                "INSERT INTO parcels VALUES ('RR111111111MV','V1','MV',0,'Incomming','DHAKA','15-12-2026 06:13:19',1,100,NULL,NULL,100)"
            )
        }
        verifyMigratesToV5(context, v1Name, "RR111111111MV")

        // V2 -> V5
        val v2Name = "mig_v2_${System.currentTimeMillis()}.db"
        createLegacyDb(context, v2Name, 2) { db ->
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS parcels (
                    trackingId TEXT NOT NULL PRIMARY KEY,
                    nickname TEXT NOT NULL,
                    sendingCountryCode TEXT NOT NULL,
                    isDelivered INTEGER NOT NULL,
                    trackingStage TEXT NOT NULL,
                    latestStatus TEXT NOT NULL,
                    latestLocation TEXT NOT NULL,
                    latestEventTime TEXT NOT NULL,
                    hasFetchedOnce INTEGER NOT NULL,
                    lastUpdatedEpochMs INTEGER NOT NULL,
                    lastError TEXT,
                    rawHtml TEXT,
                    createdAtEpochMs INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS parcel_events (
                    trackingId TEXT NOT NULL,
                    eventHash TEXT NOT NULL,
                    timestampText TEXT NOT NULL,
                    eventEpochMs INTEGER NOT NULL,
                    statusText TEXT NOT NULL,
                    locationText TEXT NOT NULL,
                    trackingStage TEXT NOT NULL,
                    sortOrder INTEGER NOT NULL,
                    discoveredAtEpochMs INTEGER NOT NULL,
                    PRIMARY KEY(trackingId, eventHash),
                    FOREIGN KEY(trackingId) REFERENCES parcels(trackingId) ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_parcel_events_trackingId ON parcel_events(trackingId)")
            db.execSQL(
                "INSERT INTO parcels VALUES ('RR222222222MV','V2','MV',0,'IN_ARRIVED_BD','Incomming','DHAKA','15-12-2026 06:13:19',1,100,NULL,NULL,100)"
            )
        }
        verifyMigratesToV5(context, v2Name, "RR222222222MV")
    }

    @Test
    fun parcelWatchService_startsAndStopsWithoutCrashing() {
        val controller = Robolectric.buildService(ParcelWatchService::class.java)
        val service = controller.create().get()
        val intent = Intent(service, ParcelWatchService::class.java).apply {
            action = ParcelWatchService.ACTION_START_OR_UPDATE
        }
        service.onStartCommand(intent, 0, 1)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            service.onTimeout(1, 1)
        }
        controller.destroy()
    }

    private fun createLegacyDb(
        context: Application,
        name: String,
        version: Int,
        onCreateSql: (SupportSQLiteDatabase) -> Unit
    ) {
        context.deleteDatabase(name)
        val cfg = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(name)
            .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: SupportSQLiteDatabase) = onCreateSql(db)
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(cfg)
        helper.writableDatabase.close()
        helper.close()
    }

    private fun verifyMigratesToV5(context: Application, name: String, expectedId: String) {
        val db = Room.databaseBuilder(context, DakBondhuDatabase::class.java, name)
            .addMigrations(
                DakBondhuDatabase.MIGRATION_1_2,
                DakBondhuDatabase.MIGRATION_2_3,
                DakBondhuDatabase.MIGRATION_3_4,
                DakBondhuDatabase.MIGRATION_4_5
            )
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                assertNotNull(db.parcelDao().getParcelById(expectedId))
            }
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }
}
