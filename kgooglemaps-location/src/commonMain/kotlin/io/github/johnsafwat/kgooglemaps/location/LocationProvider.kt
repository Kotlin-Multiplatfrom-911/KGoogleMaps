package io.github.johnsafwat.kgooglemaps.location

/**
 * Cross-platform runtime location permission, rationale, GPS settings resolution, and current
 * location provider.
 */
public interface LocationProvider {
    /** Returns the current [LocationPermissionStatus] without showing any system prompt. */
    public fun checkPermissionStatus(): LocationPermissionStatus

    /** Returns `true` if location permission is currently granted. */
    public fun isLocationPermissionGranted(): Boolean

    /** Returns `true` if device-level location services (GPS) are currently enabled. */
    public fun isLocationServicesEnabled(): Boolean

    /**
     * Opens this app's system settings page so the user can manually grant location permissions.
     *
     * @return `true` if the settings screen was launched successfully.
     */
    public fun openAppSettings(): Boolean

    /**
     * Checks location permission (showing the runtime prompt when appropriate), triggers
     * [LocationResult.PermissionRationale] when rationale is required or permission is denied,
     * resolves Android GPS settings when needed, and fetches the user's current coordinates.
     */
    public suspend fun checkAndRequestLocation(
        config: LocationRequestConfig = LocationRequestConfig(),
    ): LocationResult

    /**
     * Callback-based overload of [checkAndRequestLocation] for convenient imperative integration.
     */
    public suspend fun checkAndRequestLocation(
        onSuccess: (LatLong) -> Unit,
        onPermissionRationale: () -> Unit,
        onError: (LocationError) -> Unit,
        config: LocationRequestConfig = LocationRequestConfig(),
    ) {
        when (val result = checkAndRequestLocation(config)) {
            is LocationResult.Success -> onSuccess(result.location)
            is LocationResult.PermissionRationale -> onPermissionRationale()
            is LocationResult.Failure -> onError(result.error)
        }
    }

    /**
     * Fetches the user's current location **without** showing the runtime permission prompt.
     * Returns [LocationResult.PermissionRationale] if permissions or location services are off.
     */
    public suspend fun getUserLocationWhenAvailable(
        config: LocationRequestConfig = LocationRequestConfig(),
    ): LocationResult

    /**
     * Callback-based overload of [getUserLocationWhenAvailable].
     */
    public suspend fun getUserLocationWhenAvailable(
        onSuccess: (LatLong) -> Unit,
        onPermissionRationale: () -> Unit,
        onError: (LocationError) -> Unit,
        config: LocationRequestConfig = LocationRequestConfig(),
    ) {
        when (val result = getUserLocationWhenAvailable(config)) {
            is LocationResult.Success -> onSuccess(result.location)
            is LocationResult.PermissionRationale -> onPermissionRationale()
            is LocationResult.Failure -> onError(result.error)
        }
    }
}

/**
 * Creates the platform-specific [LocationProvider] (Android FusedLocation + Play Services
 * SettingsClient, or iOS CoreLocation `CLLocationManager`).
 */
public expect fun createLocationProvider(): LocationProvider
