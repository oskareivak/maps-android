package ee.oseiva.gmapapp.domain

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import ee.oseiva.gmapapp.api.DomainId
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
@Entity(
    foreignKeys = [
        ForeignKey(
            entity = GpsSession::class,
            parentColumns = ["localId"],     // The local ID in GpsSession
            childColumns = ["sessionId"], // The local ID reference here
            onDelete = ForeignKey.CASCADE
        )
    ],
    // Indexing sessionId makes loading the map track much faster
    indices = [Index("sessionId")]
)
data class GpsLocation(
    @PrimaryKey(autoGenerate = true)
    @Transient
    val localId: Int = 0,

    override val id: String = "", // Backend GUID

    // Local Session ID
    val sessionId: Int,

    val recordedAt: String,

    val latitude: Double,
    val longitude: Double,
    val accuracy: Double,
    val altitude: Double,
    val verticalAccuracy: Double,

    // Backend TypeId
    val gpsLocationTypeId: String,

    @Transient
    var isSynced: Boolean = false,

    @Transient
    var isDeleted: Boolean = false
) : DomainId