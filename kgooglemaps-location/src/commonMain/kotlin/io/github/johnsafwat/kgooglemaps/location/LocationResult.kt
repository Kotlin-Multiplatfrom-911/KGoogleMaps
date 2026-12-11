package io.github.johnsafwat.kgooglemaps.location

/**
 * Structured outcome for location requests with explicit permission-rationale support.
 */
public sealed interface LocationResult {
    /** Current device coordinates were retrieved successfully. */
    public data class Success(val location: LatLong) : LocationResult

    /**
     * The app should present a permission rationale UI (and offer to open app settings when
     * [status] is [LocationPermissionStatus.DENIED_PERMANENTLY] or
     * [LocationPermissionStatus.SERVICES_DISABLED]).
     */
    public data class PermissionRationale(val status: LocationPermissionStatus) : LocationResult

    /** Retrieving location failed with a typed [LocationError]. */
    public data class Failure(val error: LocationError) : LocationResult
}
