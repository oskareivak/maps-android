package ee.oseiva.gmapapp

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ee.oseiva.gmapapp.dal.AppDatabase
import ee.oseiva.gmapapp.domain.GpsSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(application: Application) : AndroidViewModel(application) { // androidViewModel is in use to get access to 'application' context

    private val dao = AppDatabase.getInstance(application).gpsSessionDao

    val getAllSessions: StateFlow<List<GpsSession>> = dao.getAll()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun deleteSession(session: GpsSession) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.delete(session)
        }
    }
}