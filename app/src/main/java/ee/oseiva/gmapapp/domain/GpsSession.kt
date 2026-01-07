package ee.oseiva.gmapapp.domain

import androidx.room.Entity
import androidx.room.PrimaryKey
import ee.oseiva.gmapapp.api.DomainId
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
@Entity
data class GpsSession (
    @PrimaryKey(autoGenerate = true)
    @Transient // Don't send this to backend
    val localId: Int = 0,

    override val id: String = "", // Backend GUID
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
    @Transient // Don't send this to backend
    var isSynced: Boolean = false,

    @Transient
    var isDeleted: Boolean = false,

    @Transient
    var isFinalSynced: Boolean = false,

    @Transient
    var updateInBackend: Boolean = false,

) : DomainId
