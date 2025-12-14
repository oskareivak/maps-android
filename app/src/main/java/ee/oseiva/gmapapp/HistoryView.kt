package ee.oseiva.gmapapp

import android.location.Location
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ee.oseiva.gmapapp.domain.GpsSession
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import ee.oseiva.gmapapp.domain.GpsLocation
import ee.oseiva.gmapapp.utility.TrackProcessor
import ee.oseiva.gmapapp.utility.TrackProcessor.bitmapDescriptorFromVector
import ee.oseiva.gmapapp.utility.TrackProcessor.processLocations
import ee.oseiva.gmapapp.utility.TrackProcessor.speedToColor
import java.time.Instant
import java.time.temporal.ChronoUnit

private const val PATH_LOCATION_TYPE_ID = "00000000-0000-0000-0000-000000000001"
private const val CHECKPOINT_LOCATION_TYPE_ID = "00000000-0000-0000-0000-000000000003"

@Composable
fun HistoryView(
    vm: HistoryViewModel,
    onNavigateBack: () -> Unit,
    onSessionClick: (GpsSession) -> Unit
) {
    val sessions by vm.getAllSessions().collectAsState()

    val expandedSessionId = vm.expandedSessionId

    val showEditDialog = vm.showEditDialog
    val sessionToEdit = vm.sessionToEdit

    val showTrackView = vm.showTrackView
    val sessionToView = vm.sessionToView

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Button(
            onClick = onNavigateBack,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Home")
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (!showTrackView) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items = sessions, key = { it.id }) { session ->

                    // Determine if this specific card is expanded
                    val isExpanded = expandedSessionId == session.id

                    SessionCard(
                        session = session,
                        isExpanded = isExpanded,
                        onCardClick = {
                            vm.toggleExpandedSession(session.id)
                        },
                        onDeleteClick = { vm.deleteSession(session) },
                        onMapClick = {
                            vm.startTrackView(session)
                        },
                        onEditClick = {
                            vm.startEdit(session)
                        },
                        onExportClick = {
                            // TODO
                        }
                    )
                }
            }
        }

        if (showTrackView && sessionToView != null) {
            TrackView(
                session = sessionToView!!,
                onDismiss = {
                    vm.dismissTrackView()
                },
                vm = vm
            )
        }
    }
    if (showEditDialog && sessionToEdit != null) {
        EditSessionDialog(
            session = sessionToEdit!!,
            onDismiss = {
                vm.dismissEdit()
            },
            onSave = { newName, newDescription ->
                vm.updateSessionDetails(sessionToEdit!!.id, newName, newDescription)
            }
        )
    }
}

@Composable
fun TrackView(session: GpsSession, onDismiss: () -> Unit, vm: HistoryViewModel) {

    val context = LocalContext.current
    val pathLocations =
        vm.getPathLocationsForSession(session.id).collectAsState(initial = emptyList())
    val checkPoints =
        vm.getCPLocationsForSession(session.id).collectAsState(initial = emptyList())

    val mapPoints = processLocations(pathLocations.value)


    val defaultLocation = LatLng(
        pathLocations.value.firstOrNull()?.latitude ?: 59.43696079999999,
        pathLocations.value.firstOrNull()?.longitude ?: 24.7535746
    )

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(defaultLocation, 15f)
    }

    LaunchedEffect(pathLocations.value) {
        if (pathLocations.value.isNotEmpty()) {
            val boundsBuilder = LatLngBounds.builder()
            pathLocations.value.forEach { boundsBuilder.include(LatLng(it.latitude, it.longitude)) }
            val bounds = boundsBuilder.build()

            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngBounds(
                    bounds,
                    100
                )
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
            cameraPositionState = cameraPositionState,
            uiSettings = MapUiSettings(
                myLocationButtonEnabled = false
            )
        ) {
//            val path = pathLocations.value
//            if (path.size > 1) {
//                Polyline(
//                    points = path.map { LatLng(it.latitude, it.longitude) },
//                    color = Color.Blue,
//                    width = 5f
//                )
//            }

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
                val start = mapPoints.firstOrNull()?.latLng
                val finish = mapPoints.lastOrNull()?.latLng
                if (start != null) {
                    Marker(
                        state = MarkerState(position = start),
                        title = "CP",
                        icon = bitmapDescriptorFromVector(context,
                            R.drawable.ic_start_flag)
                    )
                }
                if (finish != null) {
                    Marker(
                        state = MarkerState(position = finish),
                        title = "Finish",
                        icon = bitmapDescriptorFromVector(context,
                            R.drawable.ic_finish_flag)
                    )
                }
            }

            checkPoints.value.forEach { cp ->
                Marker(
                    state = MarkerState(position = LatLng(cp.latitude, cp.longitude)),
                    title = "CP",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
                )
            }
        }

        Button(
            onClick = onDismiss,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        ) {
            Text("Close")
        }
    }
}


@Composable
fun SessionCard(
    session: GpsSession,
    isExpanded: Boolean,
    onCardClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onMapClick: () -> Unit,
    onExportClick: () -> Unit,
    onEditClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
            .clickable { onCardClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${"%.1f".format(session.distance ?: 0.0)} m",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray
                    )
                }

                Button(
                    onClick = onMapClick
                ) {
                    Text("Show Track")
                }
            }

            if (isExpanded) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                DetailRow("Recorded at:", session.recordedAt)
                DetailRow("Duration:", "${session.duration ?: 0} s")
                DetailRow("Speed:", "${"%.2f".format(session.speed ?: 0.0)} m/s")
                DetailRow("Climb:", "${"%.2f".format(session.climb ?: 0.0)} m")
                DetailRow("Descent:", "${"%.2f".format(session.descent ?: 0.0)} m")
                DetailRow("Pace min:", "${"%.2f".format(session.paceMin ?: 0.0)} m/s")
                DetailRow("Pace max:", "${"%.2f".format(session.paceMax ?: 0.0)} m/s")
                DetailRow("Description:", session.description)

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Button(
                        onClick = onDeleteClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Red,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.align(Alignment.CenterVertically)
                    ) {
                        Text("Delete")
                    }
                    Button(
                        onClick = onEditClick
                    ) {
                        Text("Edit")
                    }
                    Button(
                        onClick = onExportClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF673AB7),
                            contentColor = Color.White
                        )
                    ) {
                        Text("Export")
                    }
                }
            }
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
        Text(text = value, style = MaterialTheme.typography.bodySmall, maxLines = 2)
    }
}

@Composable
fun EditSessionDialog(
    session: GpsSession,
    onDismiss: () -> Unit,
    onSave: (newName: String, newDescription: String) -> Unit
) {
    var nameInput by remember { mutableStateOf(session.name) }
    var descriptionInput by remember { mutableStateOf(session.description) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Session Details") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Name") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = descriptionInput,
                    onValueChange = { descriptionInput = it },
                    label = { Text("Description") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(nameInput, descriptionInput)
                onDismiss()
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            Button(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}