package io.github.johnsafwat.kgooglemaps.location

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Geographic coordinate pair in decimal degrees.
 */
public data class LatLong(
    val latitude: Double,
    val longitude: Double,
) {
    /** Returns `true` when [latitude] is within `[-90, 90]` and [longitude] is within `[-180, 180]`. */
    public val isValid: Boolean
        get() = latitude in -90.0..90.0 && longitude in -180.0..180.0

    /** Returns `true` when both coordinates are `0.0`. */
    public val isZero: Boolean
        get() = latitude == 0.0 && longitude == 0.0

    /**
     * Computes the great-circle distance in **meters** to [other] using the Haversine formula.
     */
    public fun distanceTo(other: LatLong): Double {
        val dLat = (other.latitude - this.latitude).toRadians()
        val dLon = (other.longitude - this.longitude).toRadians()

        val lat1 = this.latitude.toRadians()
        val lat2 = other.latitude.toRadians()

        val a =
            sin(dLat / 2).pow(2) +
                sin(dLon / 2).pow(2) * cos(lat1) * cos(lat2)
        val c = 2 * atan2(sqrt(a), sqrt(1.0 - a))

        return EARTH_RADIUS_METERS * c
    }

    public companion object {
        private const val EARTH_RADIUS_METERS: Double = 6_371_000.0

        public val ZERO: LatLong = LatLong(0.0, 0.0)
    }
}

private fun Double.toRadians(): Double = this * PI / 180.0
