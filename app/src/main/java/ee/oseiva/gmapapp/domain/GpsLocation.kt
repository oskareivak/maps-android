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
    // This foreign key ensures if you delete a Session, all its Locations are deleted too.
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
    @Transient // Don't send this to backend
    val localId: Int = 0,

    override val id: String = "", // Backend GUID

    // 2. Link to the Local Session ID
    // We use the LOCAL Session ID here, not the Backend UUID.
    // This allows us to save points before we even sync the Session to the server.
    val sessionId: Int,

    // 3. Data Fields matching Backend
    val recordedAt: String,     // DateTime -> String (ISO 8601)

    val latitude: Double,       // double -> Double
    val longitude: Double,      // double -> Double
    val accuracy: Double,       // double -> Double
    val altitude: Double,       // double -> Double
    val verticalAccuracy: Double, // double -> Double

    // 4. Backend Type ID (UUID as String)
    // This stores the UUID for "LOC", "CP", or "WP"
    val gpsLocationTypeId: String,

    // 5. Sync Status (Local only)
    @Transient // Don't send this to backend
    var isSynced: Boolean = false,

    @Transient
    var isDeleted: Boolean = false
) : DomainId