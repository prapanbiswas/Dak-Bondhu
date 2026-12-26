package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.res.Configuration
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkManager
import com.example.data.api.BdPostApiClient
import com.example.data.db.DakBondhuDatabase
import com.example.data.db.FetchState
import com.example.data.db.MailType
import com.example.data.db.ParcelEventEntity
import com.example.data.db.TrackedParcelEntity
import com.example.data.parser.BdPostHtmlParser
import com.example.data.parser.TrackingStage
import com.example.data.prefs.SettingsDataStore
import com.example.data.repository.TrackingRepository
import com.example.data.update.AppReleaseInfo
import com.example.data.update.VersionComparator
import com.example.notifications.ParcelNotificationHelper
import com.example.service.WatcherCoordinator
import com.example.util.TrackingStageLabels
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import androidx.work.Configuration as WorkConfiguration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    private val sample1Json =
        "\"<div class=\\\"table-responsive\\\">\\r\\n\\t\\t<table id=\\\"tbl_result\\\" class=\\\"table table-bordered\\\">" +
            "<thead><tr>" +
            "<th>Event Date<\\/th>" +
            "<th>Origin Country<\\/th>" +
            "<th>Destination Country<\\/th>" +
            "<th>Location<\\/th>" +
            "<th>Status<\\/th>" +
            "<\\/tr><\\/thead>" +
            "<tbody><tr>" +
            "<td>15-12-2026 06:13:19<\\/td>" +
            "<td>Maldives<\\/td>" +
            "<td>Not Found<\\/td>" +
            "<td>DHAKA AIRPORT SORTING OFFICE<\\/td>" +
            "<td>Incomming<\\/td>" +
            "<\\/tr><\\/tbody><\\/table><\\/div>\""

    @Before
    fun setUp() {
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
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancelAll()
    }

    private fun buildFakeClient(responseBody: String): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(responseBody.toResponseBody("text/html; charset=utf-8".toMediaType()))
                    .build()
            }
            .build()
    }

    @Test
    fun `incoming labels never say Arrived in Bangladesh in English or Bangla`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val enTitle = TrackingStageLabels.getTitle(context, TrackingStage.INCOMING)
        assertEquals("Incoming", enTitle)
        assertFalse(enTitle.contains("Arrived in Bangladesh", ignoreCase = true))

        val bnConfig = Configuration(context.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("bn"))
        }
        val bnContext = context.createConfigurationContext(bnConfig)
        val bnTitle = TrackingStageLabels.getTitle(bnContext, TrackingStage.INCOMING)
        assertEquals("আগত ডাক", bnTitle)

        assertEquals("Posted abroad", context.getString(R.string.step_posted_abroad))
        assertEquals("Incoming", context.getString(R.string.step_incoming))
    }

    @Test
    fun `postcard share renderer creates valid PNG for international and domestic mail`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intlData = com.example.util.PostcardShareData(
            trackingId = "RR123456789MV",
            displayName = "রাফির জন্মদিনের উপহার",
            serviceLabel = "রেজিস্টার্ড ডাক",
            originCode = "MV",
            originFlag = "🇲🇻",
            originName = "মালদ্বীপ",
            isDomestic = false,
            isDelivered = false,
            isProblem = false,
            progressStepIndex = 1,
            statusHeadline = "আগত ডাক",
            locationLine = "Dhaka Airport Sorting Office",
            dateLine = "১৫ ডিসে ২০২৬, ৬:১৩ AM",
            isBangla = true
        )
        val domData = intlData.copy(
            trackingId = "DP743148498BD",
            originCode = "BD",
            originFlag = "🇧🇩",
            originName = "বাংলাদেশ",
            isDomestic = true,
            isDelivered = true,
            statusHeadline = "বিতরিত"
        )
        val intlFile = com.example.util.PostcardShareRenderer.writePostcardPng(context, intlData)
        val domFile = com.example.util.PostcardShareRenderer.writePostcardPng(context, domData)
        assertTrue(intlFile.exists() && intlFile.length() > 1024L)
        assertTrue(domFile.exists() && domFile.length() > 1024L)
        val intlBmp = android.graphics.BitmapFactory.decodeFile(intlFile.absolutePath)
        assertEquals(com.example.util.PostcardShareRenderer.WIDTH, intlBmp.width)
        assertEquals(com.example.util.PostcardShareRenderer.HEIGHT, intlBmp.height)
        intlBmp.recycle()
        intlFile.delete()
        domFile.delete()
    }

    @Test
    fun `refreshing sample 1 ten times keeps exactly one event and sends zero notifications`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DakBondhuDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val repository = TrackingRepository(
                parcelDao = db.parcelDao(),
                apiClient = BdPostApiClient(buildFakeClient(sample1Json)),
                parser = BdPostHtmlParser(),
                settingsDataStore = SettingsDataStore(context),
                notificationHelper = ParcelNotificationHelper(context),
                watcherCoordinator = WatcherCoordinator(context)
            )

            repository.addParcel("RR123456789MV", "Gift for Rafi")
            repeat(10) {
                val summary = repository.refreshSingle("RR123456789MV")
                assertEquals(1, summary.succeededCount)
            }

            val item = repository.observeParcel("RR123456789MV").first()!!
            assertEquals(1, item.orderedEvents.size)
            val event = item.orderedEvents.first()
            assertEquals("Incomming", event.statusText)
            assertEquals("DHAKA AIRPORT SORTING OFFICE", event.locationText)
            assertEquals(TrackingStage.INCOMING, event.stage)
            assertEquals(FetchState.SUCCESS.name, item.parcel.fetchState)
            assertTrue(item.parcel.hasFetchedOnce)

            // Verify zero notifications fired across all 10 refreshes
            assertEquals(0, Shadows.shadowOf(nm).allNotifications.size)

            // Verify no raw HTML or "Postal update" anywhere in saved event fields
            assertFalse(event.statusText.contains("<"))
            assertFalse(event.statusText.contains("\\"))
            assertFalse(event.statusText.contains("Postal update", ignoreCase = true))
        } finally {
            db.close()
        }
    }

    @Test
    fun `incoming notification uses friendly Incoming title and preserves raw Incomming in body`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val helper = ParcelNotificationHelper(context)

        val parcel = TrackedParcelEntity(
            trackingId = "RR123456789MV",
            nickname = "Gift for Rafi",
            sendingCountryCode = "MV",
            trackingStage = TrackingStage.INCOMING.name
        )
        val event = ParcelEventEntity(
            trackingId = "RR123456789MV",
            eventHash = "1797293599000|dhaka airport sorting office|incomming",
            timestampText = "15-12-2026 06:13:19",
            eventEpochMs = 1797293599000L,
            statusText = "Incomming",
            locationText = "DHAKA AIRPORT SORTING OFFICE",
            trackingStage = TrackingStage.INCOMING.name,
            sortOrder = 0,
            discoveredAtEpochMs = 1797293600000L
        )

        helper.notifyParcelUpdate(
            parcel = parcel,
            latestEvents = listOf(event),
            isDeliveredNow = false,
            appLanguage = "en"
        )

        val posted = Shadows.shadowOf(nm).allNotifications
        assertEquals(1, posted.size)
        val extras = posted.first().extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()

        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()

        assertEquals("Incoming: Gift for Rafi", title)
        assertEquals("RR123456789MV", subText)
        assertFalse(title.contains("Arrived in Bangladesh", ignoreCase = true))
        assertTrue(text.contains("Dhaka Airport Sorting Office"))
        assertTrue(bigText.contains("Incomming"))
        assertTrue(bigText.contains("Location: Dhaka Airport Sorting Office"))
        assertTrue(bigText.contains("Route:"))
        assertTrue(bigText.contains("Maldives 🇲🇻 → Bangladesh 🇧🇩"))
        assertNotNull(posted.first().getLargeIcon())
    }

    @Test
    fun `bengali notification shows natural bangla title, route, and rich expanded status`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val helper = ParcelNotificationHelper(context)

        val parcel = TrackedParcelEntity(
            trackingId = "RR123456789MV",
            nickname = "রাফির উপহার",
            sendingCountryCode = "MV",
            trackingStage = TrackingStage.INCOMING.name
        )
        val event = ParcelEventEntity(
            trackingId = "RR123456789MV",
            eventHash = "1797293599000|dhaka airport sorting office|incomming",
            timestampText = "15-12-2026 06:13:19",
            eventEpochMs = 1797293599000L,
            statusText = "Incomming",
            locationText = "DHAKA AIRPORT SORTING OFFICE",
            trackingStage = TrackingStage.INCOMING.name,
            sortOrder = 0,
            discoveredAtEpochMs = 1797293600000L
        )

        helper.notifyParcelUpdate(
            parcel = parcel,
            latestEvents = listOf(event),
            isDeliveredNow = false,
            appLanguage = "bn"
        )

        val posted = Shadows.shadowOf(nm).allNotifications
        assertTrue(posted.isNotEmpty())
        val lastNotif = posted.last()
        val extras = lastNotif.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()

        assertEquals("আগত ডাক: রাফির উপহার", title)
        assertTrue(bigText.contains("বর্তমান অবস্থা: আগত ডাক"))
        assertTrue(bigText.contains("অফিসিয়াল: Incomming"))
        assertTrue(bigText.contains("রুট: মালদ্বীপ 🇲🇻 → বাংলাদেশ 🇧🇩"))
        assertTrue(bigText.contains("ট্র্যাকিং আইডি: RR123456789MV"))
        assertNotNull(lastNotif.getLargeIcon())
    }

    @Test
    fun `migration 3 to 4 deletes garbage events, preserves clean event and nickname, and silently refreshes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val dbName = "migration_3_to_4_test_${System.currentTimeMillis()}.db"
        context.deleteDatabase(dbName)

        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                override fun onCreate(db: SupportSQLiteDatabase) {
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
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val v3Helper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
        val v3Db = v3Helper.writableDatabase
        v3Db.execSQL(
            """
            INSERT INTO parcels VALUES (
                'RR123456789MV',
                'Birthday Gift',
                'MV',
                0,
                'ARRIVED_BD',
                'Incomming',
                'DHAKA AIRPORT SORTING OFFICE',
                '15-12-2026 06:13:19',
                1,
                1797293600000,
                NULL,
                'raw',
                1797293500000
            )
            """.trimIndent()
        )
        v3Db.execSQL(
            """
            INSERT INTO parcel_events VALUES (
                'RR123456789MV',
                'bad_hash_1',
                '15-12-2026 06:13:19',
                1797293599000,
                'Maldives<\/td>\r\n\t\t\t\t\t<td>15-12-2026 06:13:19<\/td> Postal update',
                'DHAKA AIRPORT SORTING OFFICE<\/td>',
                'UNKNOWN_UPDATE',
                0,
                1797293600000
            )
            """.trimIndent()
        )
        v3Db.execSQL(
            """
            INSERT INTO parcel_events VALUES (
                'RR123456789MV',
                'clean_old_sha',
                '15-12-2026 06:13:19',
                1797293599000,
                'Incomming',
                'DHAKA AIRPORT SORTING OFFICE',
                'ARRIVED_BD',
                1,
                1797293600000
            )
            """.trimIndent()
        )
        v3Db.close()
        v3Helper.close()

        val v4Db = Room.databaseBuilder(context, DakBondhuDatabase::class.java, dbName)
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
                val parcel = v4Db.parcelDao().getParcelById("RR123456789MV")!!
                assertEquals("Birthday Gift", parcel.nickname)
                assertFalse(parcel.hasFetchedOnce)
                assertEquals(0L, parcel.lastFetchedAt)
                assertNull(parcel.lastNotifiedEventKey)
                assertEquals(TrackingStage.INCOMING.name, parcel.trackingStage)
                assertEquals(MailType.INTERNATIONAL.name, parcel.mailType)
                assertFalse(parcel.isDomestic)

                val events = v4Db.parcelDao().getEventsForParcel("RR123456789MV")
                assertEquals(1, events.size)
                assertEquals("Incomming", events.first().statusText)
                assertEquals(TrackingStage.INCOMING, events.first().stage)
                assertEquals(
                    "1797293599000|dhaka airport sorting office|incomming",
                    events.first().eventHash
                )

                val repository = TrackingRepository(
                    parcelDao = v4Db.parcelDao(),
                    apiClient = BdPostApiClient(buildFakeClient(sample1Json)),
                    parser = BdPostHtmlParser(),
                    settingsDataStore = SettingsDataStore(context),
                    notificationHelper = ParcelNotificationHelper(context),
                    watcherCoordinator = WatcherCoordinator(context)
                )
                repository.refreshSingle("RR123456789MV")

                val afterRefresh = repository.observeParcel("RR123456789MV").first()!!
                assertEquals(1, afterRefresh.orderedEvents.size)
                assertEquals(0, Shadows.shadowOf(nm).allNotifications.size)
            }
        } finally {
            v4Db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `domestic parcel is skipped by international refreshAll and toggles delivered cleanly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DakBondhuDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val apiCalls = AtomicInteger(0)
        val countingClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                apiCalls.incrementAndGet()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(sample1Json.toResponseBody("text/html; charset=utf-8".toMediaType()))
                    .build()
            }
            .build()

        try {
            val repository = TrackingRepository(
                parcelDao = db.parcelDao(),
                apiClient = BdPostApiClient(countingClient),
                parser = BdPostHtmlParser(),
                settingsDataStore = SettingsDataStore(context),
                notificationHelper = ParcelNotificationHelper(context),
                watcherCoordinator = WatcherCoordinator(context)
            )

            repository.addParcel("DP743148498BD", "NID Letter", MailType.DOMESTIC)
            assertEquals(0, repository.getActiveInternationalParcelCount())

            val summary = repository.refreshAll(allowStartService = false)
            assertEquals(0, summary.totalAttempted)
            assertEquals(0, apiCalls.get())

            repository.setDomesticDelivered("DP743148498BD", true)
            val delivered = repository.observeParcel("DP743148498BD").first()!!
            assertTrue(delivered.parcel.isDomestic)
            assertTrue(delivered.parcel.isDelivered)
            assertEquals("BD", delivered.parcel.sendingCountryCode)

            repository.setDomesticDelivered("DP743148498BD", false)
            val activeAgain = repository.observeParcel("DP743148498BD").first()!!
            assertFalse(activeAgain.parcel.isDelivered)
        } finally {
            db.close()
        }
    }

    @Test
    fun `settings default language is Bengali`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        val snapshot = store.getSnapshot()
        assertEquals("bn", snapshot.appLanguage)
    }

    @Test
    fun `version comparator detects newer semver versions correctly`() {
        assertTrue(VersionComparator.isNewer("v1.2", "1.0.1", 1))
        assertTrue(VersionComparator.isNewer("v2.0.0", "1.0.1", 1))
        assertTrue(VersionComparator.isNewer("1.0.2", "1.0.1", 1))
        assertTrue(VersionComparator.isNewer("v1.1.0", "1.0.1", 1))

        assertFalse(VersionComparator.isNewer("v1.0.1", "1.0.1", 1))
        assertFalse(VersionComparator.isNewer("1.0.1", "1.0.1", 1))
        assertFalse(VersionComparator.isNewer("v1.0.0", "1.0.1", 1))
        assertFalse(VersionComparator.isNewer("v0.9.9", "1.0.1", 1))
    }

    @Test
    fun `version comparator detects newer build numbers for same base version`() {
        assertTrue(VersionComparator.isNewer("v1.0.1-build5", "1.0.1", 2))
        assertFalse(VersionComparator.isNewer("v1.0.1-build2", "1.0.1", 2))
        assertFalse(VersionComparator.isNewer("v1.0.1-build1", "1.0.1", 2))
    }

    @Test
    fun `app release info formats size in MB and KB`() {
        val releaseMb = AppReleaseInfo(
            tagName = "v1.2",
            releaseTitle = "DakBondhu v1.2",
            releaseNotes = "New features",
            publishedAt = "2026-12-26",
            apkDownloadUrl = "https://github.com/prapanbiswas/Dak-Bondhu/releases/download/v1.2/app.apk",
            apkFileName = "app.apk",
            apkSizeBytes = 3_145_728L
        )
        assertEquals("3.0 MB", releaseMb.formattedSize)
        assertEquals("1.2", releaseMb.displayVersion)

        val releaseKb = releaseMb.copy(apkSizeBytes = 512 * 1024L)
        assertEquals("512.0 KB", releaseKb.formattedSize)

        val releaseZero = releaseMb.copy(apkSizeBytes = 0L)
        assertEquals("3.2 MB", releaseZero.formattedSize)
    }
}
