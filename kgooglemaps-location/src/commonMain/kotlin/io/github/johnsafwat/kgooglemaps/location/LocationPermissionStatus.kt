package io.github.johnsafwat.kgooglemaps.location

/**
 * Current runtime permission and device location-services state.
 */
public enum class LocationPermissionStatus {
    /** Location permission is granted and location services are available. */
    GRANTED,

    /** User has not been prompted for location permission yet. */
    NOT_DETERMINED,

    /** Permission was denied previously; app should explain why it needs location (rationale). */
    DENIED,

    /** Permission was permanently denied or restricted; user must enable it in system Settings. */
    DENIED_PERMANENTLY,

    /** Device-level GPS / Location Services are switched off. */
    SERVICES_DISABLED,
}
