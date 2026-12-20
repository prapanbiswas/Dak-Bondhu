package com.example

import com.example.data.parser.BdPostHtmlParser
import com.example.data.parser.ParseStatus
import com.example.data.parser.StatusMapper
import com.example.data.parser.TrackingStage
import com.example.ui.mascot.DakbhaiReaction
import com.example.util.CountryCatalog
import com.example.util.TimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class BdPostHtmlParserTest {

    private val parser = BdPostHtmlParser()

    @Test
    fun `sample 1 parses JSON-escaped search1 response with Incomming mapped to INCOMING and Maldives origin`() {
        val jsonEncodedResponse =
            "\uFEFF  \"<div class=\\\"table-responsive\\\">\\r\\n\\t\\t<table id=\\\"tbl_result\\\" class=\\\"table table-bordered\\\">" +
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
                "<\\/tr><\\/tbody><\\/table><\\/div>\"  "

        val result = parser.parse(jsonEncodedResponse, trackingId = "RR123456789MV")

        assertEquals(ParseStatus.SUCCESS, result.status)
        assertEquals("MV", result.originCountryCode)
        assertFalse(result.isDelivered)
        assertEquals(1, result.events.size)

        val event = result.events.first()
        val expectedEpoch = ZonedDateTime.of(
            2026, 12, 15, 6, 13, 19, 0,
            ZoneId.of("Asia/Dhaka")
        ).toInstant().toEpochMilli()

        assertEquals(expectedEpoch, event.eventEpochMs)
        assertEquals("15-12-2026 06:13:19", event.timestamp)
        assertEquals("DHAKA AIRPORT SORTING OFFICE", event.location)
        assertEquals("Incomming", event.status)
        assertEquals(TrackingStage.INCOMING, event.trackingStage)
        assertNotEquals(TrackingStage.ARRIVED_IN_BANGLADESH, event.trackingStage)
        assertEquals(1, result.highestStepperIndex)
        assertEquals(
            "Dhaka Airport Sorting Office",
            TimeFormatter.toTitleCaseLocation(event.location)
        )
        assertEquals(
            "15 Dec 2026, 6:13 AM",
            TimeFormatter.formatEventDisplayDate(event.eventEpochMs, event.timestamp)
        )
    }

    @Test
    fun `sample 2 sorts 3 unsorted rows newest-first using Asia Dhaka time without duplicates`() {
        val jsonEncoded3Rows =
            "\"<div class=\\\"table-responsive\\\">\\r\\n<table id=\\\"tbl_result\\\">" +
                "<tr>" +
                "<th>Status<\\/th>" +
                "<th>Location<\\/th>" +
                "<th>Event Date<\\/th>" +
                "<th>Destination Country<\\/th>" +
                "<th>Origin Country<\\/th>" +
                "<\\/tr>" +
                "<tr>" +
                "<td>Item in Customs inspection<\\/td>" +
                "<td>DHAKA FOREIGN POST<\\/td>" +
                "<td>16-12-2026 10:00:00<\\/td>" +
                "<td>Not Found<\\/td>" +
                "<td>UK<\\/td>" +
                "<\\/tr>" +
                "<tr>" +
                "<td>Despatched from origin country<\\/td>" +
                "<td>LONDON HEATHROW<\\/td>" +
                "<td>12-12-2026 08:30:00<\\/td>" +
                "<td>Not Found<\\/td>" +
                "<td>UK<\\/td>" +
                "<\\/tr>" +
                "<tr>" +
                "<td>Customs Cleared and forwarded<\\/td>" +
                "<td>DHAKA GPO<\\/td>" +
                "<td>18-12-2026 15:45:00<\\/td>" +
                "<td>Not Found<\\/td>" +
                "<td>UK<\\/td>" +
                "<\\/tr>" +
                "<\\/table><\\/div>\""

        val result = parser.parse(jsonEncoded3Rows, trackingId = "EE112233445GB")

        assertEquals(ParseStatus.SUCCESS, result.status)
        assertEquals(3, result.events.size)
        assertEquals("GB", result.originCountryCode)
        assertFalse(result.isDelivered)

        assertEquals("18-12-2026 15:45:00", result.events[0].timestamp)
        assertEquals(TrackingStage.CLEARED_CUSTOMS, result.events[0].trackingStage)

        assertEquals("16-12-2026 10:00:00", result.events[1].timestamp)
        assertEquals(TrackingStage.AT_CUSTOMS, result.events[1].trackingStage)

        assertEquals("12-12-2026 08:30:00", result.events[2].timestamp)
        assertEquals(TrackingStage.LEFT_ORIGIN, result.events[2].trackingStage)

        assertEquals(2, result.highestStepperIndex)
    }

    @Test
    fun `sample 3 empty table, empty quotes, and html without tbl_result return 0 events and never fake events`() {
        val emptyTable = "\"<table id=\\\"tbl_result\\\"><thead><tr><th>Event Date<\\/th><th>Origin Country<\\/th><th>Destination Country<\\/th><th>Location<\\/th><th>Status<\\/th><\\/tr><\\/thead><tbody><\\/tbody><\\/table>\""
        val emptyTableRes = parser.parse(emptyTable, "RR123456789MV")
        assertTrue(emptyTableRes.events.isEmpty())
        assertEquals(ParseStatus.NO_DATA, emptyTableRes.status)

        val emptyQuotesRes = parser.parse("\"\"", "RR123456789MV")
        assertTrue(emptyQuotesRes.events.isEmpty())
        assertEquals(ParseStatus.NO_DATA, emptyQuotesRes.status)

        val noTableNoData = "\"<div class=\\\"alert\\\">No Data Found<\\/div>\""
        val noDataRes = parser.parse(noTableNoData, "RR123456789MV")
        assertTrue(noDataRes.events.isEmpty())
        assertEquals(ParseStatus.NO_DATA, noDataRes.status)

        val htmlWithoutTable = "\"<div><p>Unexpected server layout</p></div>\""
        val missingTableRes = parser.parse(htmlWithoutTable, "RR123456789MV")
        assertTrue(missingTableRes.events.isEmpty())
        assertEquals(ParseStatus.PARSE_FAILED, missingTableRes.status)
    }

    @Test
    fun `sample 4 sanitizer rejects row containing literal closing td markup or escape sequences or bad date`() {
        val literalClosingTd =
            "\"<table id=\\\"tbl_result\\\">" +
                "<tr><th>Event Date<\\/th><th>Origin Country<\\/th><th>Destination Country<\\/th><th>Location<\\/th><th>Status<\\/th><\\/tr>" +
                "<tr>" +
                "<td>15-12-2026 06:13:19<\\/td>" +
                "<td>Maldives<\\/td>" +
                "<td>Not Found<\\/td>" +
                "<td>DHAKA AIRPORT SORTING OFFICE<\\/td>" +
                "<td>Incomming &lt;\\\\\\/td&gt;<\\/td>" +
                "<\\/tr><\\/table>\""

        val res1 = parser.parse(literalClosingTd, "RR123456789MV")
        assertTrue(res1.events.isEmpty())
        assertEquals(ParseStatus.PARSE_FAILED, res1.status)
        assertEquals(1, res1.rejectedRowCount)

        val rawSlashTd =
            """
            <table id="tbl_result">
              <tr><th>Event Date</th><th>Origin Country</th><th>Destination Country</th><th>Location</th><th>Status</th></tr>
              <tr><td>15-12-2026 06:13:19</td><td>Maldives</td><td>Not Found</td><td>DHAKA</td><td>Incomming <\/td></td></tr>
            </table>
            """.trimIndent()
        val res2 = parser.parse(rawSlashTd, "RR123456789MV")
        assertTrue(res2.events.isEmpty())
        assertEquals(ParseStatus.PARSE_FAILED, res2.status)

        val nbspAndBadDate =
            """
            <table id="tbl_result">
              <tr><th>Event Date</th><th>Origin Country</th><th>Destination Country</th><th>Location</th><th>Status</th></tr>
              <tr><td>15/12/2026 06:13</td><td>Maldives</td><td>Not Found</td><td>DHAKA</td><td>Incomming</td></tr>
              <tr><td>15-12-2026 06:13:19</td><td>Maldives</td><td>Not Found</td><td>DHAKA&nbsp;GPO</td><td>Incomming</td></tr>
            </table>
            """.trimIndent()
        val res3 = parser.parse(nbspAndBadDate, "RR123456789MV")
        assertTrue(res3.events.isEmpty())
        assertEquals(ParseStatus.PARSE_FAILED, res3.status)
        assertEquals(2, res3.rejectedRowCount)
    }

    @Test
    fun `status mapper maps Incomming variants to INCOMING and reserves ARRIVED_IN_BANGLADESH for explicit BD arrivals`() {
        listOf("Incomming", "incoming", "INCOMING ", "In-comming").forEach { raw ->
            val mapped = StatusMapper.map(raw, "DHAKA AIRPORT SORTING OFFICE")
            assertEquals("Expected INCOMING for '$raw'", TrackingStage.INCOMING, mapped.stage)
            assertNotEquals(TrackingStage.ARRIVED_IN_BANGLADESH, mapped.stage)
            assertEquals(DakbhaiReaction.CURIOUS_STAMP, mapped.reaction)
            assertEquals(0.40f, mapped.stage.progressPercent, 0.001f)
            assertEquals(1, mapped.stage.stepperIndex)
        }

        val explicitBdArrival = StatusMapper.map("Arrived in Bangladesh", "DHAKA FOREIGN POST")
        assertEquals(TrackingStage.ARRIVED_IN_BANGLADESH, explicitBdArrival.stage)

        val exchangeOfficeArrival = StatusMapper.map("Received at Office of Exchange", "DHAKA AIRPORT")
        assertEquals(TrackingStage.ARRIVED_IN_BANGLADESH, exchangeOfficeArrival.stage)

        val customs = StatusMapper.map("Sent to Customs for Assessment", "DHAKA AIRPORT")
        assertEquals(TrackingStage.AT_CUSTOMS, customs.stage)
        assertEquals(DakbhaiReaction.CURIOUS_STAMP, customs.reaction)

        val cleared = StatusMapper.map("Delivered to Customs Release!", "DHAKA")
        assertEquals(TrackingStage.CLEARED_CUSTOMS, cleared.stage)
        assertEquals(DakbhaiReaction.THUMBS_UP, cleared.reaction)

        val outDelivery = StatusMapper.map("Out for Delivery", "BANANI PO")
        assertEquals(TrackingStage.OUT_FOR_DELIVERY, outDelivery.stage)
        assertEquals(DakbhaiReaction.RUNNING_BAG, outDelivery.reaction)
        assertFalse(outDelivery.isDelivered)

        val delivered = StatusMapper.map("Item Delivered to Addressee", "BANANI PO")
        assertEquals(TrackingStage.DELIVERED, delivered.stage)
        assertEquals(DakbhaiReaction.PARTY, delivered.reaction)
        assertTrue(delivered.isDelivered)

        val held = StatusMapper.map("Item Held at Customs Pending Invoice", "ISC DHAKA")
        assertEquals(TrackingStage.PROBLEM_HELD_CUSTOMS, held.stage)
        assertTrue(held.isProblem)
        assertEquals(DakbhaiReaction.WORRIED, held.reaction)

        val unknown = StatusMapper.map("Special Bag Verification Scan 42", "CHITTAGONG")
        assertEquals(TrackingStage.UNKNOWN_UPDATE, unknown.stage)
        assertFalse(unknown.isProblem)
    }

    @Test
    fun `stepper milestone index never skips steps prematurely and marks Posted abroad done once any event exists`() {
        assertEquals(0, StatusMapper.computeHighestStepperIndex(emptyList()))
        assertEquals(1, StatusMapper.computeHighestStepperIndex(listOf(TrackingStage.INCOMING)))
        assertEquals(1, StatusMapper.computeHighestStepperIndex(listOf(TrackingStage.LEFT_ORIGIN)))
        assertEquals(1, StatusMapper.computeHighestStepperIndex(listOf(TrackingStage.INCOMING, TrackingStage.PROBLEM_HELD_CUSTOMS)))
        assertEquals(1, StatusMapper.computeHighestStepperIndex(listOf(TrackingStage.INCOMING, TrackingStage.IN_TRANSIT_BD)))
        assertEquals(2, StatusMapper.computeHighestStepperIndex(listOf(TrackingStage.INCOMING, TrackingStage.CLEARED_CUSTOMS)))
        assertEquals(3, StatusMapper.computeHighestStepperIndex(listOf(TrackingStage.INCOMING, TrackingStage.OUT_FOR_DELIVERY)))
        assertEquals(4, StatusMapper.computeHighestStepperIndex(listOf(TrackingStage.INCOMING, TrackingStage.DELIVERED)))
    }

    @Test
    fun `country catalog maps common names and aliases case-insensitively and ignores Not Found`() {
        assertEquals("MV", CountryCatalog.findCodeFromText("Maldives"))
        assertEquals("GB", CountryCatalog.findCodeFromText("uk"))
        assertEquals("US", CountryCatalog.findCodeFromText("USA"))
        assertEquals("KR", CountryCatalog.findCodeFromText("Korea, Republic of"))
        assertNull(CountryCatalog.findCodeFromText("Not Found"))
        assertNotNull(CountryCatalog.findCodeFromText("Bangladesh"))
    }
}
