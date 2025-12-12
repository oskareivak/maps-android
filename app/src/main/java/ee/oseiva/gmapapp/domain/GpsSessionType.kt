package ee.oseiva.gmapapp.domain

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity()
data class GpsSessionType(
    @PrimaryKey
    val id: String,

    val name: String,
    val description: String,
    val paceMin: Int,
    val paceMax: Int
)