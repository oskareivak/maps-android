package ee.oseiva.gmapapp

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.health.connect.datatypes.ExerciseRoute
import android.location.Location
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import ee.oseiva.gmapapp.MainActivity.Companion.LOCATION_INTENT_ACTION
import ee.oseiva.gmapapp.MainActivity.Companion.LOCATION_INTENT_EXTRA_LOCATION

// Permissions are taken care of (or at least should be) in MainActivity.
@SuppressLint("MissingPermission")
class LocationService : Service() {
    companion object {
        private val TAG = this::class.java.declaringClass!!.simpleName
        const val NOTIFICATION_ID = 1234
    }

    private lateinit var fusedLocationClient: FusedLocationProviderClient

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        activateForegroundService()
        activateLocationUpdates()
        return START_STICKY
    }

    // ========= Location ========= //

    private var prevLocation : Location? = null
    private var distance = 0.0

    private val locationRequestConfiguration = LocationRequest
        .Builder(2000)
        .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
        .setMinUpdateIntervalMillis(1000)
        .setMinUpdateDistanceMeters(1f)
        .build()

    private var locationCallback: LocationCallback = object : LocationCallback() {
        override fun onLocationResult(locationResult: LocationResult) {
            locationResult.locations.forEachIndexed { idx, location ->
                locationReceived(location, idx == locationResult.locations.count() - 1)
            }
        }
    }

    private fun locationReceived(location: Location, updateNotification: Boolean = false) {
        prevLocation?.apply {
            distance += location.distanceTo(this)
        }

        // TODO: broadcast location, etc
        val locationIntent = Intent(LOCATION_INTENT_ACTION)
        locationIntent.putExtra(LOCATION_INTENT_EXTRA_LOCATION, location)
        // TODO: replace LocalBroadcastManager with flow
        LocalBroadcastManager.getInstance(applicationContext)
            .sendBroadcast(locationIntent)

        // TODO: save to DB

        if (updateNotification) {
            val notification = buildNotification(this, "Foreground Service", "Distance: $distance")
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        }

        prevLocation = location
    }

    fun activateLocationUpdates() {
        fusedLocationClient.requestLocationUpdates(
            locationRequestConfiguration,
            locationCallback,
            Looper.myLooper()
        )
    }

    // ========= Foreground Service ========= //

    private fun activateForegroundService() {
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID, //
            buildNotification(this, "Foreground Service", "Foreground Service running"),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        )
    }

    // ========= Notification ========= //
    // TODO: use custom UI
    private fun buildNotification(context: Context, title: String, content: String): Notification {
        val notificationIntent = Intent(
            context,
            MainActivity::class.java
        )
        val pendingIntent = PendingIntent.getActivity(
            context,
            123,
            notificationIntent,
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, MainActivity.NOTIFICATION_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSound(null)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    // ========= NOT USED ========= //

    override fun onBind(intent: Intent): IBinder {
        TODO("Return the communication channel to the service.")
    }
}