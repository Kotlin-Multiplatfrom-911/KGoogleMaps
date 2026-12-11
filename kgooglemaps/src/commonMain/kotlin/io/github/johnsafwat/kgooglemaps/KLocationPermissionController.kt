package io.github.johnsafwat.kgooglemaps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import io.github.johnsafwat.kgooglemaps.location.LatLong
import io.github.johnsafwat.kgooglemaps.location.LocationError
import io.github.johnsafwat.kgooglemaps.location.LocationPermissionStatus
import io.github.johnsafwat.kgooglemaps.location.LocationProvider
import io.github.johnsafwat.kgooglemaps.location.LocationRequestConfig
import io.github.johnsafwat.kgooglemaps.location.LocationResult
import io.github.johnsafwat.kgooglemaps.location.createLocationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Compose-friendly controller managing runtime location permission requests, permission rationale
 * presentation state, GPS resolution, and location fetching.
 */
@Stable
public class KLocationPermissionController(
    private val locationProvider: LocationProvider,
    private val scope: CoroutineScope,
) {
    private var activeJob: Job? = null

    /** `true` while a runtime permission or GPS location request is currently in progress. */
    public var isLoadingLocation: Boolean by mutableStateOf(false)
        private set

    /** Most recently resolved device location, or `null` if none has been fetched yet. */
    public var currentLocation: LatLong? by mutableStateOf(null)
        private set

    /** Latest observed [LocationPermissionStatus]. */
    public var permissionStatus: LocationPermissionStatus by mutableStateOf(
        locationProvider.checkPermissionStatus(),
    )
        private set

    /**
     * `true` when the app should present a permission rationale dialog or bottom sheet (for
     * example, when the user previously denied permission or location services are disabled).
     */
    public var showRationale: Boolean by mutableStateOf(false)
        private set

    /** Specific [LocationPermissionStatus] explaining why [showRationale] was triggered. */
    public var rationaleStatus: LocationPermissionStatus? by mutableStateOf(null)
        private set

    /** Most recent [LocationError], cleared when a new request begins or succeeds. */
    public var lastError: LocationError? by mutableStateOf(null)
        private set

    /** Refreshes [permissionStatus] from the platform provider. */
    public fun refreshPermissionStatus(): LocationPermissionStatus {
        val status = locationProvider.checkPermissionStatus()
        permissionStatus = status
        return status
    }

    /**
     * Checks & requests runtime location permission (showing the OS prompt when allowed), prompts
     * GPS settings resolution on Android, and resolves the user's current coordinates.
     *
     * Automatically sets [showRationale] to `true` when rationale is required.
     */
    public fun requestLocation(
        config: LocationRequestConfig = LocationRequestConfig(),
        onSuccess: ((LatLong) -> Unit)? = null,
        onPermissionRationale: ((LocationPermissionStatus) -> Unit)? = null,
        onError: ((LocationError) -> Unit)? = null,
    ) {
        launchLocationOperation(
            operation = { locationProvider.checkAndRequestLocation(config) },
            onSuccess = onSuccess,
            onPermissionRationale = onPermissionRationale,
            onError = onError,
        )
    }

    /**
     * Fetches the user's location only if permission and location services are already enabled
     * (does not trigger the OS runtime permission dialog).
     */
    public fun fetchLocationWhenAvailable(
        config: LocationRequestConfig = LocationRequestConfig(),
        onSuccess: ((LatLong) -> Unit)? = null,
        onPermissionRationale: ((LocationPermissionStatus) -> Unit)? = null,
        onError: ((LocationError) -> Unit)? = null,
    ) {
        launchLocationOperation(
            operation = { locationProvider.getUserLocationWhenAvailable(config) },
            onSuccess = onSuccess,
            onPermissionRationale = onPermissionRationale,
            onError = onError,
        )
    }

    /**
     * Opens the app's system settings page and dismisses any visible rationale state.
     */
    public fun openAppSettings(): Boolean {
        dismissRationale()
        return locationProvider.openAppSettings()
    }

    /** Dismisses the active permission rationale UI state. */
    public fun dismissRationale() {
        showRationale = false
    }

    /** Clears [lastError]. */
    public fun clearError() {
        lastError = null
    }

    private fun launchLocationOperation(
        operation: suspend () -> LocationResult,
        onSuccess: ((LatLong) -> Unit)?,
        onPermissionRationale: ((LocationPermissionStatus) -> Unit)?,
        onError: ((LocationError) -> Unit)?,
    ) {
        activeJob?.cancel()
        activeJob = scope.launch {
            isLoadingLocation = true
            lastError = null
            try {
                when (val result = operation()) {
                    is LocationResult.Success -> {
                        currentLocation = result.location
                        permissionStatus = LocationPermissionStatus.GRANTED
                        showRationale = false
                        rationaleStatus = null
                        onSuccess?.invoke(result.location)
                    }

                    is LocationResult.PermissionRationale -> {
                        permissionStatus = result.status
                        rationaleStatus = result.status
                        showRationale = true
                        onPermissionRationale?.invoke(result.status)
                    }

                    is LocationResult.Failure -> {
                        permissionStatus = locationProvider.checkPermissionStatus()
                        lastError = result.error
                        onError?.invoke(result.error)
                    }
                }
            } finally {
                isLoadingLocation = false
            }
        }
    }
}

/**
 * Remembers a [KLocationPermissionController] and automatically binds the hosting Android
 * `ComponentActivity` from Compose's `LocalContext` (no manual `MainActivity` setup required when
 * used inside Compose).
 */
@Composable
public fun rememberKLocationPermissionController(
    locationProvider: LocationProvider? = null,
): KLocationPermissionController {
    BindLocationPlatformContext()
    val provider = remember(locationProvider) { locationProvider ?: createLocationProvider() }
    val scope = rememberCoroutineScope()
    return remember(provider, scope) {
        KLocationPermissionController(
            locationProvider = provider,
            scope = scope,
        )
    }
}
