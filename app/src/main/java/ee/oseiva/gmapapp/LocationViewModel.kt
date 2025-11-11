package ee.oseiva.gmapapp

import android.location.Location
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.Flow

class LocationViewModel(
    private val sharedLocationManager: SharedLocationManager
) : ViewModel() {

    fun getLocation() : Flow<Location> {
        return sharedLocationManager.locationFlow()
    }

}