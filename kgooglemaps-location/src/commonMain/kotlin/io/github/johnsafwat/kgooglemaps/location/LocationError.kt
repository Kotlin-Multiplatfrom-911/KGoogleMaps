package io.github.johnsafwat.kgooglemaps.location

/**
 * Typed error hierarchy returned when resolving permissions, GPS settings, or coordinates fails.
 */
public sealed class LocationError(
    public val message: String,
) {
    /** Android [androidx.activity.ComponentActivity] was not initialized or is no longer alive. */
    public data object InvalidContext :
        LocationError("A live ComponentActivity is required to request location permissions.")

    /** Device location services (GPS) are disabled or the user declined enabling them. */
    public data object LocationServicesDisabled :
        LocationError("Location services are disabled.")

    /** Location runtime permission was denied by the user. */
    public data object PermissionDenied :
        LocationError("Location permission was denied.")

    /** Location permission is permanently denied or restricted; open system settings. */
    public data object PermissionDeniedPermanently :
        LocationError("Location permission is permanently denied. Enable it in app settings.")

    /** Permissions and GPS are enabled, but the device could not determine a location fix. */
    public data object LocationUnavailable :
        LocationError("Unable to retrieve the current location.")

    /** Waiting for a location fix exceeded the configured timeout. */
    public data object Timeout :
        LocationError("Location request timed out. Please try again.")

    /** Unexpected platform or system exception. */
    public data class Unknown(
        val detail: String,
        val cause: Throwable? = null,
    ) : LocationError(detail)
}
