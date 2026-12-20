package com.example.data.parser

import com.example.ui.mascot.DakbhaiReaction
import java.util.Locale

/**
 * Incoming international mail stages for Bangladesh Post (`ipsbd.bdpost.gov.bd`).
 *
 * All keyword lists live here so server phrasing changes or typos
 * (such as "Incomming" with two m's) can be tuned in one place.
 */
enum class TrackingStage(
    val progressPercent: Float,
    val stepperIndex: Int,
    val isProblem: Boolean = false,
    val isDelivered: Boolean = false
) {
    LEFT_ORIGIN(0.14f, 0),
    INCOMING(0.40f, 1),
    ARRIVED_IN_BANGLADESH(0.50f, 1),
    AT_CUSTOMS(0.56f, 1),
    CLEARED_CUSTOMS(0.68f, 2),
    IN_TRANSIT_BD(0.74f, 1),
    ARRIVED_DELIVERY_OFFICE(0.82f, 2),
    OUT_FOR_DELIVERY(0.92f, 3),
    DELIVERED(1.00f, 4, isDelivered = true),

    PROBLEM_HELD_CUSTOMS(0.48f, 1, isProblem = true),
    PROBLEM_UNDELIVERABLE(0.85f, 3, isProblem = true),
    PROBLEM_RETURNED(0.85f, 3, isProblem = true),
    PROBLEM_REFUSED(0.85f, 3, isProblem = true),
    PROBLEM_NOT_FOUND(0.05f, 0, isProblem = true),
    UNKNOWN_UPDATE(0.40f, 1)
}

data class MappedStatus(
    val stage: TrackingStage,
    val reaction: DakbhaiReaction,
    val isDelivered: Boolean,
    val isProblem: Boolean
)

object StatusMapper {

    // Keyword lists matched against normalized lowercase letters and spaces.
    private val RETURNED_KEYWORDS = listOf(
        "return to sender", "returned", "returning", "send back", "rtos"
    )
    private val UNDELIVERABLE_KEYWORDS = listOf(
        "undeliverable", "not delivered", "unsuccessful", "failed delivery",
        "could not deliver", "cannot deliver", "insufficient address"
    )
    private val REFUSED_KEYWORDS = listOf(
        "refused", "rejected", "declined"
    )
    private val NOT_FOUND_KEYWORDS = listOf(
        "not found", "no record", "no data"
    )
    private val HELD_CUSTOMS_KEYWORDS = listOf(
        "held at customs", "held by customs", "detained", "retained", "customs hold", "held"
    )

    private val DELIVERED_KEYWORDS = listOf(
        "delivered", "delivery completed", "delivery complete", "handed over", "signed by", "final delivery"
    )

    // Checked before generic "delivered" or "customs" so "delivered to customs release" maps cleanly.
    private val CLEARED_CUSTOMS_KEYWORDS = listOf(
        "customs cleared", "delivered to customs release", "customs release",
        "cleared customs", "clear", "released"
    )

    private val CUSTOMS_KEYWORDS = listOf(
        "customs", "custom", "duty", "assessment", "inspection"
    )

    private val OUT_FOR_DELIVERY_KEYWORDS = listOf(
        "out for delivery", "delivery attempt", "attempted delivery",
        "with postman", "with delivery", "ready for delivery"
    )

    private val SORTING_TRANSIT_KEYWORDS = listOf(
        "sorting", "dispatch", "despatch", "forward", "transit", "onward", "sent to", "bagged", "mailbag"
    )

    private val EXCHANGE_OR_AIRPORT_LOCATIONS = listOf(
        "airport", "exchange", "foreign post", "gpo", "isc", "gateway", "dhaka airport", "sorting office"
    )

    private val DELIVERY_OFFICE_KEYWORDS = listOf(
        "delivery office", "sub post", "sub office", "branch", "upazila", "thana", "post office", "po "
    )

    private val ORIGIN_LEFT_KEYWORDS = listOf(
        "left origin", "departed origin", "despatched from origin", "dispatched from origin",
        "origin country", "export", "flight", "airway", "dispatched abroad", "despatched abroad",
        "sent abroad", "accepted", "booked", "posted", "posting", "collected", "picked up"
    )

    fun normalizeStatusText(raw: String): String {
        return raw.lowercase(Locale.US)
            .replace(Regex("[^a-z\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun stripToLowerLetters(raw: String): String {
        return raw.lowercase(Locale.US).replace(Regex("[^a-z]"), "")
    }

    fun map(rawStatus: String, rawLocation: String = ""): MappedStatus {
        val lettersOnly = stripToLowerLetters(rawStatus)
        if (lettersOnly == "incomming" || lettersOnly == "incoming") {
            return result(TrackingStage.INCOMING, DakbhaiReaction.CURIOUS_STAMP)
        }

        val normStatus = normalizeStatusText(rawStatus)
        val normLoc = normalizeStatusText(rawLocation)

        when {
            containsAny(normStatus, RETURNED_KEYWORDS) ->
                return result(TrackingStage.PROBLEM_RETURNED, DakbhaiReaction.WORRIED)
            containsAny(normStatus, UNDELIVERABLE_KEYWORDS) ->
                return result(TrackingStage.PROBLEM_UNDELIVERABLE, DakbhaiReaction.WORRIED)
            containsAny(normStatus, REFUSED_KEYWORDS) ->
                return result(TrackingStage.PROBLEM_REFUSED, DakbhaiReaction.WORRIED)
            containsAny(normStatus, NOT_FOUND_KEYWORDS) ->
                return result(TrackingStage.PROBLEM_NOT_FOUND, DakbhaiReaction.WORRIED)
        }

        if (containsAny(normStatus, CLEARED_CUSTOMS_KEYWORDS)) {
            return result(TrackingStage.CLEARED_CUSTOMS, DakbhaiReaction.THUMBS_UP)
        }

        if (containsAny(normStatus, OUT_FOR_DELIVERY_KEYWORDS)) {
            return result(TrackingStage.OUT_FOR_DELIVERY, DakbhaiReaction.RUNNING_BAG)
        }

        if (containsAny(normStatus, DELIVERED_KEYWORDS)) {
            return result(TrackingStage.DELIVERED, DakbhaiReaction.PARTY)
        }

        if (containsAny(normStatus, HELD_CUSTOMS_KEYWORDS)) {
            return result(TrackingStage.PROBLEM_HELD_CUSTOMS, DakbhaiReaction.WORRIED)
        }

        if (containsAny(normStatus, CUSTOMS_KEYWORDS)) {
            return result(TrackingStage.AT_CUSTOMS, DakbhaiReaction.CURIOUS_STAMP)
        }

        val hasArrivedOrReceived = normStatus.contains("arrived") || normStatus.contains("received")
        val mentionsBangladeshExchange = normStatus.contains("bangladesh") ||
            normStatus.contains("exchange office") ||
            normStatus.contains("office of exchange")

        return when {
            hasArrivedOrReceived && mentionsBangladeshExchange ->
                result(TrackingStage.ARRIVED_IN_BANGLADESH, DakbhaiReaction.HAPPY)

            containsAny(normStatus, listOf("arrived at", "received at")) &&
                containsAny(normLoc, DELIVERY_OFFICE_KEYWORDS) &&
                !containsAny(normLoc, EXCHANGE_OR_AIRPORT_LOCATIONS) ->
                result(TrackingStage.ARRIVED_DELIVERY_OFFICE, DakbhaiReaction.HAPPY)

            normStatus.contains("incomming") || normStatus.contains("incoming") || normStatus.contains("inbound") ->
                result(TrackingStage.INCOMING, DakbhaiReaction.CURIOUS_STAMP)

            containsAny(normStatus, ORIGIN_LEFT_KEYWORDS) ->
                result(TrackingStage.LEFT_ORIGIN, DakbhaiReaction.FLYING)

            containsAny(normStatus, SORTING_TRANSIT_KEYWORDS) ->
                result(TrackingStage.IN_TRANSIT_BD, DakbhaiReaction.HAPPY)

            else ->
                result(TrackingStage.UNKNOWN_UPDATE, DakbhaiReaction.CURIOUS_STAMP)
        }
    }

    fun computeHighestStepperIndex(stages: List<TrackingStage>): Int {
        if (stages.isEmpty()) return 0
        // Once any Bangladesh Post event exists, milestone 0 ("Posted abroad") is complete.
        val computed = stages
            .filter { !it.isProblem && it != TrackingStage.UNKNOWN_UPDATE }
            .maxOfOrNull { it.stepperIndex }
            ?: 1
        return maxOf(1, computed)
    }

    private fun containsAny(haystack: String, keywords: List<String>): Boolean {
        return keywords.any { kw -> haystack.contains(kw) }
    }

    private fun result(stage: TrackingStage, reaction: DakbhaiReaction): MappedStatus {
        return MappedStatus(
            stage = stage,
            reaction = reaction,
            isDelivered = stage.isDelivered,
            isProblem = stage.isProblem
        )
    }
}
