package ee.oseiva.gmapapp

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.rememberCameraPositionState
import ee.oseiva.gmapapp.ui.theme.GMapAppTheme
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import ee.oseiva.gmapapp.dal.AppDatabase
import ee.oseiva.gmapapp.utility.TrackProcessor.processLocations
import ee.oseiva.gmapapp.utility.TrackProcessor.processLocationsLive
import ee.oseiva.gmapapp.utility.TrackProcessor.speedToColor

class MainActivity : ComponentActivity() {
    companion object {
        private val TAG = this::class.java.declaringClass!!.simpleName
        const val NOTIFICATION_CHANNEL_ID = "default channel"
        const val LOCATION_INTENT_ACTION = "ee.taltech.gmapapp.location"
        const val LOCATION_INTENT_EXTRA_LOCATION = "location"
    }

    private val db by lazy {
        AppDatabase.getInstance(applicationContext)
    }

    private val sessionVm by viewModels<SessionViewModel>()
    private val historyVm by viewModels<HistoryViewModel>()


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        createNotificationChannel()
        SessionRepository.setDatabase(db)

        setContent {
            GMapAppTheme {
                val navController = rememberNavController()

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "map", // Start on the Map
                        modifier = Modifier.padding(innerPadding)
                    ) {

                        composable("map") {
                            PermissionCheckView(
                                vm = sessionVm,
                                onOptionsClick = {
                                    // When "Options" is clicked, go to history
                                    navController.navigate("history")
                                }
                            )
                        }

                        composable("history") {
                            HistoryView(
                                vm = historyVm,
                                onNavigateBack = {
                                    navController.popBackStack()
                                },
                                onSessionClick = { session ->
                                    // TODO: Handle session click (open map detail view)
                                    Log.d(TAG, "Clicked session: ${session.id}")
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            "Default channel",
            NotificationManager.IMPORTANCE_LOW
        );
        channel.description = "Default channel for gmap app"
        channel.setSound(null, null)
        var notificationManager: NotificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE)
                    as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun PermissionCheckView(
    vm: SessionViewModel,
    onOptionsClick: () -> Unit,
    modifier: Modifier = Modifier
) {

    val permissionStates = rememberMultiplePermissionsState(
        listOf(
            android.Manifest.permission.INTERNET,
            android.Manifest.permission.ACCESS_NETWORK_STATE,
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
            android.Manifest.permission.FOREGROUND_SERVICE_LOCATION,
            android.Manifest.permission.POST_NOTIFICATIONS,
            android.Manifest.permission.FOREGROUND_SERVICE,

            )
    )

    // TODO: deal with revoked permissions
    if (permissionStates.allPermissionsGranted) {
        // Launch the service, has 5 sec to turn into fg service.
//        val context = LocalContext.current
//        val serviceIntent = Intent(context.applicationContext, LocationService::class.java)
//        context.startForegroundService(serviceIntent)

        MapView(vm, onOptionsClick = onOptionsClick, modifier)
    } else {
        Column(
            modifier = modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("Please grant permissions!")
            Button(onClick = {
                permissionStates.launchMultiplePermissionRequest()
            }) {
                Text("Grant permissions")
            }
        }
    }
}

@Composable
fun CompassView() {
    val context = LocalContext.current
    val sensorManager = remember {
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    }
    val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    var azimuth by remember { mutableStateOf(0f) }

    DisposableEffect(Unit) {
        val listener = object : SensorEventListener {
            val rotationMatrix = FloatArray(9)
            val orientationAngles = FloatArray(3)

            override fun onSensorChanged(event: SensorEvent?) {
                if (event?.sensor?.type == Sensor.TYPE_ROTATION_VECTOR) {
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    SensorManager.getOrientation(rotationMatrix, orientationAngles)
                    val az = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
                    azimuth = (az + 360) % 360
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)

        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    Box(
        modifier = Modifier.size(70.dp),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_compass_circle),
            contentDescription = "Compass background",
            modifier = Modifier
                .fillMaxSize()
        )

        Image(
            painter = painterResource(id = R.drawable.ic_compass_arrow),
            contentDescription = "Compass arrow",
            modifier = Modifier
                .fillMaxSize(0.8f)
                .graphicsLayer(
                    rotationZ = -azimuth
                )
        )
    }
}

@Composable
fun SmallButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .padding(2.dp)
            .height(36.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 8.dp,
            vertical = 0.dp
        )
    ) {
        Text(
            text,
            style = androidx.compose.material3.MaterialTheme.typography.labelSmall
        )
    }
}

@SuppressLint("MissingPermission")
@Composable
fun MapView(vm: SessionViewModel, onOptionsClick: () -> Unit, modifier: Modifier = Modifier) {
    val defaultLocation = LatLng(59.39544842790086, 24.66412190495401)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultLocation, 15f)
    }

    var isMapLoaded by remember { mutableStateOf(false) }

    val isSessionOngoing = vm.sessionOngoing.collectAsState().value

    val context = LocalContext.current
    val fusedLocationClient by remember {
        mutableStateOf(
            LocationServices.getFusedLocationProviderClient(
                context
            )
        )
    }



    if (isMapLoaded) {
        fusedLocationClient.lastLocation.addOnSuccessListener { lastLocation ->
            lastLocation?.let {
                cameraPositionState.move(
                    CameraUpdateFactory.newLatLng(
                        LatLng(
                            lastLocation.latitude,
                            lastLocation.longitude
                        )
                    )
                )
            }
        }
    }

    val location = vm.currentLocation.collectAsState(initial = null)
    if (location.value != null && isMapLoaded) {
        cameraPositionState.move(
            CameraUpdateFactory.newLatLng(
                LatLng(
                    location.value!!.latitude,
                    location.value!!.longitude
                )
            )
        )
    }

    val configuration = LocalConfiguration.current

//    val isTablet = configuration.smallestScreenWidthDp >= 600

    //    =============== LANDSCAPE MODE: ===============
    if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        val insets = WindowInsets.safeDrawing.asPaddingValues()

        Row(modifier = Modifier.fillMaxSize()) { // might have to change to modifier, if Modifier causes problems

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
            ) {
                GoogleMap(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
                    cameraPositionState = cameraPositionState,
                    onMapLoaded = { isMapLoaded = true },
                    properties = MapProperties(
                        isMyLocationEnabled = true
                    ),
                    uiSettings = MapUiSettings(
                        myLocationButtonEnabled = true
                    )
                ) {
                    val mapPoints = processLocationsLive(vm.pathPoints.collectAsState().value)

                    if (mapPoints.size > 1) {
                        // Loop through segments from the second point onwards (i=1)
                        for (i in 1 until mapPoints.size) {
                            val startPoint = mapPoints[i - 1]
                            val endPoint = mapPoints[i]

                            // Calculate color based on speed of the segment end point
                            val segmentColor = speedToColor(endPoint.speedMps)

                            Polyline(
                                points = listOf(startPoint.latLng, endPoint.latLng),
                                color = segmentColor,
                                width = 8f
                            )
                        }
                    }


//                    val path = vm.pathPoints.collectAsState().value
//                    if (path.size > 1) {
//                        Polyline(
//                            points = path.map { LatLng(it.latitude, it.longitude) },
//                            color = Color.Blue,
//                            width = 5f
//                        )
//                    }

                    vm.checkpoints.collectAsState().value.forEach { cp ->
                        Marker(
                            state = MarkerState(position = LatLng(cp.latitude, cp.longitude)),
                            title = "CP",
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
                        )
                    }

                    vm.waypoint.collectAsState().value?.let { wp ->
                        Marker(
                            state = MarkerState(position = LatLng(wp.latitude, wp.longitude)),
                            title = "WP",
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE)
                        )
                    }
                }
                if (!isMapLoaded) {
                    Box(
                        modifier = modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            Column(
                modifier = Modifier
                    .width(300.dp)
                    .fillMaxHeight()
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)
                    .padding(
                        end = insets.calculateRightPadding(LayoutDirection.Ltr)    // ← ADD THIS
                    ),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                )
                {
                    SmallButton(
                        text = "North",
                        onClick = { /* TODO */ })
                    SmallButton(
                        text = "Reset",
                        onClick = { /* TODO */ })
                    SmallButton(
                        text = "Options",
                        onClick = { onOptionsClick() })

                    CompassView()
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Top
                ) {
                    // SECTION 1 - Session / Start / Stop
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!isSessionOngoing) {
                            Button(
                                onClick = {
                                    vm.startSession()
                                    val intent = Intent(context, LocationService::class.java)
                                    intent.action = LocationService.ACTION_START
                                    context.startForegroundService(intent)
                                }
                            ) { Text("Start") }
                        } else {
                            Button(
                                onClick = {
                                    vm.stopSession()
                                    val intent = Intent(context, LocationService::class.java)
                                    intent.action = LocationService.ACTION_STOP
                                    context.startService(intent)
                                }
                            ) { Text("Stop") }
                        }
                        Text("%.1f m".format(vm.totalDistance.collectAsState().value))     // total distance
                        Text(vm.totalSessionDuration.collectAsState().value)      // total time
                        Text(vm.paceSinceSessionStart.collectAsState().value)     // pace
                    }

                    // SECTION 2 - Checkpoint
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Button(onClick = {
                            if (isSessionOngoing && location.value != null) {
                                vm.addCheckpoint()

                                // Tell Service to reset CP distance
                                val intent = Intent(context, LocationService::class.java)
                                intent.action = LocationService.ACTION_ADD_CP
                                context.startService(intent)
                            }
                        }) { Text("CP") }
                        Text("%.1f m".format(vm.distanceFromCP.collectAsState().value))       // distance from CP
                        Text("%.1f m".format(vm.distanceFromCPDirect.collectAsState().value))       // direct line distance from CP
                        Text(vm.paceSinceCP.collectAsState().value)
                    }

                    // SECTION 3 - Waypoint (replaces previous)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Button(onClick = {
                            if (isSessionOngoing && location.value != null) {
                                vm.addWaypoint()

                                // Tell Service to reset WP distance
                                val intent = Intent(context, LocationService::class.java)
                                intent.action = LocationService.ACTION_ADD_WP
                                context.startService(intent)
                            }
                        }) { Text("WP") }
                        Text("%.1f m".format(vm.distanceFromWP.collectAsState().value))       // distance from WP
                        Text("%.1f m".format(vm.distanceFromWPDirect.collectAsState().value))        // direct line distance from WP
                        Text(vm.paceSinceWP.collectAsState().value)     // pace since WP
                    }
                }
            }

        }
    }
//    =============== PORTRAIT MODE: ===============
    else {
        Column(modifier = modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            )
            {
                Button(
                    onClick = {
                        // TODO
                    }
                ) {
                    Text("North-Up")
                }
                Button(
                    onClick = {
                        // TODO
                    }
                ) {
                    Text("Reset")
                }
                Button(
                    onClick = {
                        onOptionsClick()
                    }
                ) {
                    Text("Options")
                }
                CompassView()

            }
            Box(modifier = Modifier.weight(1f)) {
                GoogleMap(
                    modifier = modifier.fillMaxSize(),
                    cameraPositionState = cameraPositionState,
                    onMapLoaded = { isMapLoaded = true },
                    properties = MapProperties(
                        isMyLocationEnabled = true
                    ),
                    uiSettings = MapUiSettings(
                        myLocationButtonEnabled = true
                    )
                ) {
//                    val path = vm.pathPoints.collectAsState().value
//                    if (path.size > 1) {
//                        Polyline(
//                            points = path.map { LatLng(it.latitude, it.longitude) },
//                            color = Color.Blue,
//                            width = 5f
//                        )
//                    }

                    val mapPoints = processLocationsLive(vm.pathPoints.collectAsState().value)

                    if (mapPoints.size > 1) {
                        // Loop through segments from the second point onwards (i=1)
                        for (i in 1 until mapPoints.size) {
                            val startPoint = mapPoints[i - 1]
                            val endPoint = mapPoints[i]

                            // Calculate color based on speed of the segment end point
                            val segmentColor = speedToColor(endPoint.speedMps)

                            Polyline(
                                points = listOf(startPoint.latLng, endPoint.latLng),
                                color = segmentColor,
                                width = 8f
                            )
                        }
                    }

                    vm.checkpoints.collectAsState().value.forEach { cp ->
                        Marker(
                            state = MarkerState(position = LatLng(cp.latitude, cp.longitude)),
                            title = "CP",
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
                        )
                    }

                    vm.waypoint.collectAsState().value?.let { wp ->
                        Marker(
                            state = MarkerState(position = LatLng(wp.latitude, wp.longitude)),
                            title = "WP",
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE)
                        )
                    }
                }
                if (!isMapLoaded) {
                    Box(
                        modifier = modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            Row(
                modifier = Modifier
                    .padding(
                        start = 12.dp,
                        end = 12.dp,
                        top = 0.dp,
                        bottom = 12.dp
                    )
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // SECTION 1 - Session / Start / Stop
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!isSessionOngoing) {
                        Button(
                            onClick = {
                                vm.startSession()
                                val intent = Intent(context, LocationService::class.java)
                                intent.action = LocationService.ACTION_START
                                context.startForegroundService(intent)
                            }
                        ) { Text("Start") }
                    } else {
                        Button(
                            onClick = {
                                vm.stopSession()
                                val intent = Intent(context, LocationService::class.java)
                                intent.action = LocationService.ACTION_STOP
                                context.startService(intent)
                            }
                        ) { Text("Stop") }
                    }
                    Text("%.1f m".format(vm.totalDistance.collectAsState().value))     // total distance
                    Text(vm.totalSessionDuration.collectAsState().value)      // total time
                    Text(vm.paceSinceSessionStart.collectAsState().value)     // pace
                }

                // SECTION 2 - Checkpoint
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Button(onClick = {
                        if (isSessionOngoing && location.value != null) {
                            vm.addCheckpoint()

                            // Tell Service to reset CP distance
                            val intent = Intent(context, LocationService::class.java)
                            intent.action = LocationService.ACTION_ADD_CP
                            context.startService(intent)
                        }
                    }) { Text("CP") }
                    Text("%.1f m".format(vm.distanceFromCP.collectAsState().value))       // distance from CP
                    Text("%.1f m".format(vm.distanceFromCPDirect.collectAsState().value))       // direct line distance from CP
                    Text(vm.paceSinceCP.collectAsState().value)     // pace since CP
                }

                // SECTION 3 - Waypoint (replaces previous)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Button(onClick = {
                        if (isSessionOngoing && location.value != null) {
                            vm.addWaypoint()

                            // Tell Service to reset WP distance
                            val intent = Intent(context, LocationService::class.java)
                            intent.action = LocationService.ACTION_ADD_WP
                            context.startService(intent)
                        }
                    }) { Text("WP") }
                    Text("%.1f m".format(vm.distanceFromWP.collectAsState().value))       // distance from WP
                    Text("%.1f m".format(vm.distanceFromWPDirect.collectAsState().value))        // direct line distance from WP
                    Text(vm.paceSinceWP.collectAsState().value)     // pace since WP
                }
            }
        }
    }


}

//@Preview(showBackground = true)
//@Composable
//fun GreetingPreview() {
//    GMapAppTheme {
//        Greeting("Android")
//    }
//}