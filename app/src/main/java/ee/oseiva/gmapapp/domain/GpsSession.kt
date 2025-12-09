package ee.oseiva.gmapapp.domain

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class GpsSession (
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    var backendId: String? = null,
    val name: String,
    var description: String,
    val recordedAt: String,

    val duration: Double,      // in seconds
    val speed: Double,         // in seconds per kilometer (pace)
    val distance: Double,      // in meters
    val climb: Double,         // total climb in meters
    val descent: Double,       // total descent in meters

    val paceMin: Double,       // seconds per kilometer
    val paceMax: Double,       // seconds per kilometer

    // Backend uses Guid, so we store it as a String locally
    val gpsSessionTypeId: String,

    // --- Local Sync Meta-data ---
    var isSynced: Boolean = false
)
