package ee.oseiva.gmapapp.utility

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.location.Location
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import ee.oseiva.gmapapp.MapPoint
import ee.oseiva.gmapapp.domain.GpsLocation
import java.time.Instant
import java.time.temporal.ChronoUnit

private val SLOW_COLOR = Color(0xFFE53935) // Red
private val FAST_COLOR = Color(0xFF43A047) // Green
private const val MAX_SPEED_FOR_COLOR = 6.0

object TrackProcessor {
//    fun speedToColor(speed: Double?): Color {
//        if (speed == null) return Color.Gray
//        val clampedSpeed = speed.coerceIn(0.0, MAX_SPEED_FOR_COLOR)
//        val ratio = (clampedSpeed / MAX_SPEED_FOR_COLOR).toFloat()
//
//        // Linear interpolation implementation (ensures smooth color transition)
//        return Color(
//            red = SLOW_COLOR.red + (FAST_COLOR.red - SLOW_COLOR.red) * ratio,
//            green = SLOW_COLOR.green + (FAST_COLOR.green - SLOW_COLOR.green) * ratio,
//            blue = SLOW_COLOR.blue + (FAST_COLOR.blue - SLOW_COLOR.blue) * ratio,
//            alpha = SLOW_COLOR.alpha + (FAST_COLOR.alpha - SLOW_COLOR.alpha) * ratio
//        )
//    }

    fun speedToColor(speed: Double?): Color {
        if (speed == null) return Color.Gray

        // Define the color stop points for a smoother gradient
        // 0.0 m/s (Red) -> 3.0 m/s (Yellow/Orange) -> 6.0 m/s (Green)
        val LOW_SPEED_STOP = 0.0 // m/s
        val MID_SPEED_STOP = 3.0 // m/s (Approx fast walking/slow running)
        val HIGH_SPEED_STOP = MAX_SPEED_FOR_COLOR // 6.0 m/s (Running)

        val YELLOW_COLOR = Color(0xFFFFC107) // Yellow/Amber for intermediate speed

        val clampedSpeed = speed.coerceIn(LOW_SPEED_STOP, HIGH_SPEED_STOP)

        val color: Color

        if (clampedSpeed <= MID_SPEED_STOP) {
            // Segment 1: Red to Yellow
            val range = MID_SPEED_STOP - LOW_SPEED_STOP
            val ratio = if (range > 0) ((clampedSpeed - LOW_SPEED_STOP) / range).toFloat() else 0f
            color = lerp(SLOW_COLOR, YELLOW_COLOR, ratio)
        } else {
            // Segment 2: Yellow to Green
            val range = HIGH_SPEED_STOP - MID_SPEED_STOP
            val ratio = if (range > 0) ((clampedSpeed - MID_SPEED_STOP) / range).toFloat() else 0f
            color = lerp(YELLOW_COLOR, FAST_COLOR, ratio)
        }
        return color
    }

    private fun lerp(start: Color, end: Color, fraction: Float): Color {
        return Color(
            red = start.red + (end.red - start.red) * fraction,
            green = start.green + (end.green - start.green) * fraction,
            blue = start.blue + (end.blue - start.blue) * fraction,
            alpha = start.alpha + (end.alpha - start.alpha) * fraction
        )
    }

    /**
     * Converts raw GpsLocation data into structured MapPoint data with calculated speeds.
     */
    fun processLocations(locations: List<GpsLocation>): List<MapPoint> {
        if (locations.isEmpty()) return emptyList()

        val mapPoints = mutableListOf<MapPoint>()

        // Add the first point with null speed
        val firstLocation = locations.first()
        mapPoints.add(
            MapPoint(
                latLng = LatLng(firstLocation.latitude, firstLocation.longitude),
            )
        )

        for (i in 1 until locations.size) {
            val prev = locations[i - 1]
            val curr = locations[i]

            val prevTime = Instant.parse(prev.recordedAt)
            val currTime = Instant.parse(curr.recordedAt)

            // 1. Calculate Time Difference (seconds)
            val timeDiffSeconds = ChronoUnit.MILLIS.between(prevTime, currTime) / 1000.0

            // 2. Calculate Distance (meters)
            val results = FloatArray(1)
            Location.distanceBetween(
                prev.latitude, prev.longitude,
                curr.latitude, curr.longitude,
                results
            )
            val distanceMeters = results[0].toDouble()

            // 3. Calculate Speed (meters/second)
            // Avoid division by zero (or very short time intervals)
            val speedMps = if (timeDiffSeconds > 0.1) {
                distanceMeters / timeDiffSeconds
            } else {
                0.0
            }

            // Add the current point with the speed of the segment ending here
            mapPoints.add(
                MapPoint(
                    latLng = LatLng(curr.latitude, curr.longitude),
                    speedMps = speedMps,
                )
            )
        }

        return mapPoints
    }

    /**
     * NEW: Processes a list of live Android Location objects.
     * Calculates speed using Android Location's built-in time (milliseconds).
     */
    fun processLocationsLive(locations: List<Location>): List<MapPoint> {
        if (locations.isEmpty()) return emptyList()

        val mapPoints = mutableListOf<MapPoint>()

        // 1. Add the first point with null speed
        val firstLocation = locations.first()
        mapPoints.add(
            MapPoint(
                latLng = LatLng(firstLocation.latitude, firstLocation.longitude),
            )
        )

        for (i in 1 until locations.size) {
            val prev = locations[i - 1]
            val curr = locations[i]

            // Calculate Time Difference (seconds)
            // Location.time is milliseconds since epoch
            val timeDiffMillis = curr.time - prev.time
            val timeDiffSeconds = timeDiffMillis / 1000.0

            // Calculate Distance (meters)
            val distanceMeters = prev.distanceTo(curr).toDouble() // Use built-in distance calculation

            // Calculate Speed (meters/second)
            // Use the speed property if available and accurate, otherwise calculate.
            val speedMps = if (timeDiffSeconds > 0.1) {
                distanceMeters / timeDiffSeconds
            } else {
                0.0
            }

            // Add the current point with the speed of the segment ending here
            mapPoints.add(
                MapPoint(
                    latLng = LatLng(curr.latitude, curr.longitude),
                    speedMps = speedMps,
                )
            )
        }

        return mapPoints
    }

    fun bitmapDescriptorFromVector(
        context: Context,
        @DrawableRes vectorResId: Int
    ): BitmapDescriptor {
        val drawable = ContextCompat.getDrawable(context, vectorResId)
            ?: error("Drawable not found")

        drawable.setBounds(
            0,
            0,
            drawable.intrinsicWidth,
            drawable.intrinsicHeight
        )

        val bitmap = Bitmap.createBitmap(
            drawable.intrinsicWidth,
            drawable.intrinsicHeight,
            Bitmap.Config.ARGB_8888
        )

        val canvas = Canvas(bitmap)
        drawable.draw(canvas)

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }
}