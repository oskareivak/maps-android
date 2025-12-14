package ee.oseiva.gmapapp.utility

import com.google.android.gms.maps.model.LatLng

data class MapPoint(
    val latLng: LatLng,
    val speedMps: Double? = null, // Speed of the segment ENDING at this point
    val isCheckpoint: Boolean = false // TODO: currently unused
)