package io.github.johnsafwat.kgooglemaps.location

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.UUID
import kotlin.coroutines.resume

private enum class GpsSettingsResolution {
    DIRECTLY_AVAILABLE,
    AVAILABLE_AFTER_REQUEST,
    NOT_AVAILABLE,
}

public class AndroidLocationProvider(
    private val activityProvider: () -> ComponentActivity? = { KLocationAndroid.currentActivity() },
    private val contextProvider: () -> Context? = { KLocationAndroid.applicationContext() },
) : LocationProvider {
    override fun checkPermissionStatus(): LocationPermissionStatus {
        if (!isLocationPermissionGranted()) {
            val activity = activityProvider()
            return if (activity != null &&
                activity.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
            ) {
                LocationPermissionStatus.DENIED
            } else {
                LocationPermissionStatus.NOT_DETERMINED
            }
        }
        return if (isLocationServicesEnabled()) {
            LocationPermissionStatus.GRANTED
        } else {
            LocationPermissionStatus.SERVICES_DISABLED
        }
    }

    override fun isLocationPermissionGranted(): Boolean =
        isLocationPermissionGranted(requirePrecise = false)

    private fun isLocationPermissionGranted(requirePrecise: Boolean): Boolean {
        val context = contextProvider() ?: return false
        val fineGranted =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED

        if (requirePrecise) return fineGranted

        val coarseGranted =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED

        return fineGranted || coarseGranted
    }

    override fun isLocationServicesEnabled(): Boolean {
        val context = contextProvider() ?: return false
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return LocationManagerCompat.isLocationEnabled(locationManager)
    }

    override fun openAppSettings(): Boolean {
        val context = activityProvider() ?: contextProvider() ?: return false
        return runCatching {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    override suspend fun checkAndRequestLocation(config: LocationRequestConfig): LocationResult {
        val activity = activityProvider() ?: return LocationResult.Failure(LocationError.InvalidContext)
        val permissions = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )

        if (isLocationPermissionGranted(config.requirePreciseLocation)) {
            return resolveGpsAndFetch(activity, config)
        }

        if (activity.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) {
            return LocationResult.PermissionRationale(LocationPermissionStatus.DENIED)
        }

        val resultMap = requestPermissionsAwait(activity, permissions)
        val granted = if (config.requirePreciseLocation) {
            resultMap[Manifest.permission.ACCESS_FINE_LOCATION] == true
        } else {
            resultMap[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                resultMap[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        }

        return if (granted) {
            resolveGpsAndFetch(activity, config)
        } else {
            val canShowRationale =
                activity.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
            val status = if (canShowRationale) {
                LocationPermissionStatus.DENIED
            } else {
                LocationPermissionStatus.DENIED_PERMANENTLY
            }
            LocationResult.PermissionRationale(status)
        }
    }

    override suspend fun getUserLocationWhenAvailable(config: LocationRequestConfig): LocationResult {
        val context = contextProvider() ?: return LocationResult.Failure(LocationError.InvalidContext)
        if (!isLocationPermissionGranted(config.requirePreciseLocation)) {
            return LocationResult.PermissionRationale(checkPermissionStatus())
        }
        if (!isLocationServicesEnabled()) {
            return LocationResult.PermissionRationale(LocationPermissionStatus.SERVICES_DISABLED)
        }
        return fetchCurrentLocation(context, config)
    }

    private suspend fun requestPermissionsAwait(
        activity: ComponentActivity,
        permissions: Array<String>,
    ): Map<String, Boolean> = withContext(Dispatchers.Main.immediate) {
        suspendCancellableCoroutine { continuation ->
            val key = "kgooglemaps_location_perm_${UUID.randomUUID()}"
            var launcher: ActivityResultLauncher<Array<String>>? = null
            launcher = activity.activityResultRegistry.register(
                key,
                ActivityResultContracts.RequestMultiplePermissions(),
            ) { result ->
                runCatching { launcher?.unregister() }
                if (continuation.isActive) {
                    continuation.resume(result)
                }
            }
            continuation.invokeOnCancellation {
                runCatching { launcher.unregister() }
            }
            launcher.launch(permissions)
        }
    }

    private suspend fun resolveGpsAndFetch(
        activity: ComponentActivity,
        config: LocationRequestConfig,
    ): LocationResult {
        val resolution = enableLocationSettingsAwait(activity)
        return when (resolution) {
            GpsSettingsResolution.DIRECTLY_AVAILABLE -> fetchCurrentLocation(activity, config)

            GpsSettingsResolution.AVAILABLE_AFTER_REQUEST -> {
                if (config.gpsWarmupDelayMillis > 0L) {
                    delay(config.gpsWarmupDelayMillis)
                }
                fetchCurrentLocation(activity, config)
            }

            GpsSettingsResolution.NOT_AVAILABLE -> {
                LocationResult.Failure(LocationError.LocationServicesDisabled)
            }
        }
    }

    private suspend fun enableLocationSettingsAwait(
        activity: ComponentActivity,
    ): GpsSettingsResolution {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L).build()
        val settingsRequest = LocationSettingsRequest.Builder()
            .addLocationRequest(locationRequest)
            .build()
        val client = LocationServices.getSettingsClient(activity)

        return try {
            client.checkLocationSettings(settingsRequest).await()
            GpsSettingsResolution.DIRECTLY_AVAILABLE
        } catch (exception: Exception) {
            if (exception is ResolvableApiException) {
                startResolutionAwait(activity, exception)
            } else {
                GpsSettingsResolution.NOT_AVAILABLE
            }
        }
    }

    private suspend fun startResolutionAwait(
        activity: ComponentActivity,
        exception: ResolvableApiException,
    ): GpsSettingsResolution = withContext(Dispatchers.Main.immediate) {
        suspendCancellableCoroutine { continuation ->
            val key = "kgooglemaps_location_resolution_${UUID.randomUUID()}"
            var launcher: ActivityResultLauncher<IntentSenderRequest>? = null
            launcher = activity.activityResultRegistry.register(
                key,
                ActivityResultContracts.StartIntentSenderForResult(),
            ) { result ->
                runCatching { launcher?.unregister() }
                if (continuation.isActive) {
                    val outcome = if (result.resultCode == Activity.RESULT_OK) {
                        GpsSettingsResolution.AVAILABLE_AFTER_REQUEST
                    } else {
                        GpsSettingsResolution.NOT_AVAILABLE
                    }
                    continuation.resume(outcome)
                }
            }
            continuation.invokeOnCancellation {
                runCatching { launcher.unregister() }
            }
            try {
                val request = IntentSenderRequest.Builder(exception.resolution).build()
                launcher.launch(request)
            } catch (_: Exception) {
                runCatching { launcher.unregister() }
                if (continuation.isActive) {
                    continuation.resume(GpsSettingsResolution.NOT_AVAILABLE)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchCurrentLocation(
        context: Context,
        config: LocationRequestConfig,
    ): LocationResult {
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        return try {
            withTimeout(config.timeoutMillis) {
                if (config.useLastKnownLocation) {
                    val lastKnown = runCatching { fusedClient.lastLocation.await() }.getOrNull()
                    if (lastKnown != null) {
                        return@withTimeout LocationResult.Success(
                            LatLong(lastKnown.latitude, lastKnown.longitude),
                        )
                    }
                }

                val cancellationTokenSource = CancellationTokenSource()
                try {
                    val fresh = fusedClient
                        .getCurrentLocation(
                            Priority.PRIORITY_HIGH_ACCURACY,
                            cancellationTokenSource.token,
                        )
                        .await()

                    if (fresh != null) {
                        LocationResult.Success(LatLong(fresh.latitude, fresh.longitude))
                    } else {
                        LocationResult.Failure(LocationError.LocationUnavailable)
                    }
                } finally {
                    cancellationTokenSource.cancel()
                }
            }
        } catch (_: TimeoutCancellationException) {
            LocationResult.Failure(LocationError.Timeout)
        } catch (e: Exception) {
            LocationResult.Failure(
                LocationError.Unknown(e.message ?: "Failed to retrieve location.", e),
            )
        }
    }
}

public actual fun createLocationProvider(): LocationProvider = AndroidLocationProvider()
