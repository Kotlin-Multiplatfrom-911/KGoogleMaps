package io.github.johnsafwat.kgooglemaps.location

/**
 * Tuning options for runtime location requests.
 *
 * @property timeoutMillis Maximum time in milliseconds to wait for a GPS fix before timing out.
 * @property useLastKnownLocation When `true`, returns a cached/last-known fix immediately if
 *   available before requesting a fresh high-accuracy fix.
 * @property gpsWarmupDelayMillis Short delay on Android after the user enables GPS through the
 *   system resolution dialog so location hardware can warm up.
 * @property requirePreciseLocation When `true`, requires `ACCESS_FINE_LOCATION` on Android instead
 *   of accepting either fine or coarse location.
 */
public data class LocationRequestConfig(
    val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
    val useLastKnownLocation: Boolean = true,
    val gpsWarmupDelayMillis: Long = DEFAULT_GPS_WARMUP_DELAY_MILLIS,
    val requirePreciseLocation: Boolean = false,
) {
    init {
        require(timeoutMillis > 0L) { "timeoutMillis must be positive, was $timeoutMillis" }
        require(gpsWarmupDelayMillis >= 0L) {
            "gpsWarmupDelayMillis must be non-negative, was $gpsWarmupDelayMillis"
        }
    }

    public companion object {
        public const val DEFAULT_TIMEOUT_MILLIS: Long = 30_000L
        public const val DEFAULT_GPS_WARMUP_DELAY_MILLIS: Long = 1_000L
    }
}
