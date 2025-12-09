package ee.oseiva.gmapapp.dal

import androidx.room.Database
import androidx.room.RoomDatabase
import ee.oseiva.gmapapp.domain.GpsLocation
import ee.oseiva.gmapapp.domain.GpsLocationType
import ee.oseiva.gmapapp.domain.GpsSession
import ee.oseiva.gmapapp.domain.GpsSessionType

@Database(
    entities = [
        GpsSession::class,
        GpsLocation::class,
        GpsSessionType::class,
        GpsLocationType::class]
    , version = 1
)
abstract class AppDatabase : RoomDatabase() {
    abstract val gpsLocationDao: GpsLocationDao
    abstract val gpsLocationTypeDao: GpsLocationTypeDao
    abstract val gpsSessionDao: GpsSessionDao
    abstract val gpsSessionTypeDao: GpsSessionTypeDao
}