package ee.oseiva.gmapapp.domain

import androidx.room.Entity
import androidx.room.PrimaryKey
import ee.oseiva.gmapapp.api.DomainId
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
@Entity()
data class GpsSessionType(
    @PrimaryKey(autoGenerate = true)
    @Transient // Don't send this to backend
    val localId: Int = 0,

    override val id: String = "",

    val name: String,
    val description: String,
    val paceMin: Int,
    val paceMax: Int
) : DomainId