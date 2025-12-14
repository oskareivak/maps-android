package ee.oseiva.gmapapp

import android.app.Application
import android.location.Location
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import ee.oseiva.gmapapp.dal.AppDatabase
import ee.oseiva.gmapapp.domain.GpsLocation
import ee.oseiva.gmapapp.domain.GpsSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.temporal.ChronoUnit

class HistoryViewModel(application: Application) :
    AndroidViewModel(application) { // androidViewModel is in use to get access to 'application' context

    private val sessionDao = AppDatabase.getInstance(application).gpsSessionDao
    private val locationDao = AppDatabase.getInstance(application).gpsLocationDao

    var expandedSessionId by mutableStateOf<Int?>(null)
    var showEditDialog by mutableStateOf(false)
    var sessionToEdit by mutableStateOf<GpsSession?>(null)
    var showTrackView by mutableStateOf(false)
    var sessionToView by mutableStateOf<GpsSession?>(null)

    fun toggleExpandedSession(sessionId: Int) {
        expandedSessionId = if (expandedSessionId == sessionId) null else sessionId
    }

    fun startEdit(session: GpsSession) {
        sessionToEdit = session
        showEditDialog = true
    }
    fun dismissEdit() {
        showEditDialog = false
        sessionToEdit = null
    }

    fun startTrackView(session: GpsSession) {
        sessionToView = session
        showTrackView = true
    }
    fun dismissTrackView() {
        showTrackView = false
        sessionToView = null
    }

    // Sessions
    fun getAllSessions(): StateFlow<List<GpsSession>> {
        return sessionDao.getAll()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )
    }

    fun updateSessionDetails(sessionId: Int, newName: String, newDescription: String) {
        viewModelScope.launch(Dispatchers.IO) {
            sessionDao.updateNameAndDescription(sessionId, newName, newDescription)
        }
    }

    fun deleteSession(session: GpsSession) {
        viewModelScope.launch(Dispatchers.IO) {
            sessionDao.delete(session)
        }
    }

    // Locations
    fun getPathLocationsForSession(id: Int): Flow<List<GpsLocation>> {
        return locationDao.getPathLocationsForSession(id)
    }

    fun getCPLocationsForSession(sessionId: Int): Flow<List<GpsLocation>> {
        return locationDao.getCPLocationsForSession(sessionId)
    }
}