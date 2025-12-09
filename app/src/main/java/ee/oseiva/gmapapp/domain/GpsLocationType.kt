package ee.oseiva.gmapapp.domain

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity()
data class GpsLocationType(
    @PrimaryKey
    val id: String, // UUID from backend

    val name: String,       // e.g. "LOC", "CP", "WP"
    val description: String
)