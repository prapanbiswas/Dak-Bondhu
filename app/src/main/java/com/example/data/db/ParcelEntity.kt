package com.example.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.data.parser.ParsedTrackingEvent
import com.example.data.parser.StatusMapper
import com.example.data.parser.TrackingStage

enum class FetchState {
    IDLE,
    SUCCESS,
    NO_DATA,
    PARSE_FAILED
}

enum class MailType {
    INTERNATIONAL,
    DOMESTIC
}

@Entity(tableName = "parcels")
data class TrackedParcelEntity(
    @PrimaryKey
    val trackingId: String,
    val nickname: String,
    val sendingCountryCode: String,
    val isDelivered: Boolean = false,
    val trackingStage: String = TrackingStage.UNKNOWN_UPDATE.name,
    val latestStatus: String = "",
    val latestLocation: String = "",
    val latestEventTime: String = "",
    val hasFetchedOnce: Boolean = false,
    val lastUpdatedEpochMs: Long = 0L,
    val lastFetchedAt: Long = 0L,
    val lastNotifiedEventKey: String? = null,
    val fetchState: String = FetchState.IDLE.name,
    val mailType: String = MailType.INTERNATIONAL.name,
    val lastError: String? = null,
    val rawHtml: String? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
) {
    val stage: TrackingStage
        get() = runCatching { TrackingStage.valueOf(trackingStage) }
            .getOrDefault(TrackingStage.UNKNOWN_UPDATE)

    val parsedFetchState: FetchState
        get() = runCatching { FetchState.valueOf(fetchState) }
            .getOrDefault(FetchState.IDLE)

    val parsedMailType: MailType
        get() = runCatching { MailType.valueOf(mailType) }
            .getOrDefault(MailType.INTERNATIONAL)

    val isDomestic: Boolean
        get() = parsedMailType == MailType.DOMESTIC
}

@Entity(
    tableName = "parcel_events",
    primaryKeys = ["trackingId", "eventHash"],
    foreignKeys = [
        ForeignKey(
            entity = TrackedParcelEntity::class,
            parentColumns = ["trackingId"],
            childColumns = ["trackingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["trackingId"]),
        Index(value = ["trackingId", "eventHash"], unique = true)
    ]
)
data class ParcelEventEntity(
    val trackingId: String,
    val eventHash: String,
    val timestampText: String,
    val eventEpochMs: Long = 0L,
    val statusText: String,
    val locationText: String,
    val trackingStage: String = TrackingStage.UNKNOWN_UPDATE.name,
    val sortOrder: Int,
    val discoveredAtEpochMs: Long = System.currentTimeMillis()
) {
    val stage: TrackingStage
        get() = runCatching { TrackingStage.valueOf(trackingStage) }
            .getOrDefault(TrackingStage.UNKNOWN_UPDATE)

    val dedupKey: String
        get() = ParsedTrackingEvent.normalizedKey(eventEpochMs, locationText, statusText)
}

data class ParcelWithEvents(
    @Embedded val parcel: TrackedParcelEntity,
    @Relation(
        parentColumn = "trackingId",
        entityColumn = "trackingId"
    )
    val events: List<ParcelEventEntity>
) {
    val orderedEvents: List<ParcelEventEntity>
        get() = events
            .sortedWith(
                compareByDescending<ParcelEventEntity> { it.eventEpochMs }
                    .thenBy { it.sortOrder }
                    .thenByDescending { it.discoveredAtEpochMs }
            )
            .distinctBy { it.dedupKey }

    val highestStepperIndex: Int
        get() = StatusMapper.computeHighestStepperIndex(orderedEvents.map { it.stage })

    val latestEventEpochMs: Long
        get() = orderedEvents.firstOrNull()?.eventEpochMs ?: 0L
}
