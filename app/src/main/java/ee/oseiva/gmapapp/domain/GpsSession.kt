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

    val duration: Double? = null,
    val speed: Double? = null,
    val distance: Double? = null,
    val climb: Double? = null,
    val descent: Double? = null,

    val paceMin: Double? = null,
    val paceMax: Double? = null,

    // Backend uses Guid, so we store it as a String locally
    val gpsSessionTypeId: String,

    // --- Local Sync Meta-data ---
    var isSynced: Boolean = false
)
