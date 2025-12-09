package ee.oseiva.gmapapp.domain

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity()
data class GpsSessionType(
    @PrimaryKey
    val id: String, // UUID from backend (e.g. "0000...001")

    val name: String,
    val description: String,
    val paceMin: Int, // e.g., 360 (seconds/km)
    val paceMax: Int  // e.g., 600
)