package com.example.util

import android.content.Context
import androidx.annotation.StringRes
import com.example.R
import com.example.data.parser.TrackingStage

object TrackingStageLabels {

    @StringRes
    fun titleRes(stage: TrackingStage): Int {
        return when (stage) {
            TrackingStage.LEFT_ORIGIN -> R.string.tstage_in_left_origin
            TrackingStage.INCOMING -> R.string.tstage_incoming
            TrackingStage.ARRIVED_IN_BANGLADESH -> R.string.tstage_in_arrived_bd
            TrackingStage.AT_CUSTOMS -> R.string.tstage_in_at_customs
            TrackingStage.CLEARED_CUSTOMS -> R.string.tstage_in_cleared_customs
            TrackingStage.IN_TRANSIT_BD -> R.string.tstage_in_transit_bd
            TrackingStage.ARRIVED_DELIVERY_OFFICE -> R.string.tstage_in_arrived_delivery_office
            TrackingStage.OUT_FOR_DELIVERY -> R.string.tstage_out_for_delivery
            TrackingStage.DELIVERED -> R.string.tstage_delivered

            TrackingStage.PROBLEM_HELD_CUSTOMS -> R.string.tstage_problem_held_customs
            TrackingStage.PROBLEM_UNDELIVERABLE -> R.string.tstage_problem_undeliverable
            TrackingStage.PROBLEM_RETURNED -> R.string.tstage_problem_returned
            TrackingStage.PROBLEM_REFUSED -> R.string.tstage_problem_refused
            TrackingStage.PROBLEM_NOT_FOUND -> R.string.tstage_problem_not_found
            TrackingStage.UNKNOWN_UPDATE -> R.string.tstage_unknown_update
        }
    }

    fun getTitle(context: Context, stage: TrackingStage, rawStatusFallback: String = ""): String {
        if (stage == TrackingStage.UNKNOWN_UPDATE && rawStatusFallback.isNotBlank()) {
            return rawStatusFallback.trim()
        }
        return context.getString(titleRes(stage))
    }

    fun stepperLabelRes(): List<Int> = listOf(
        R.string.step_posted_abroad,
        R.string.step_incoming,
        R.string.step_in_customs_cleared,
        R.string.step_out_for_delivery,
        R.string.step_delivered
    )
}
