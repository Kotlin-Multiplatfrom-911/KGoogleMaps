@file:OptIn(ExperimentalForeignApi::class)

package io.github.johnsafwat.kgooglemaps.location

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusDenied
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLAuthorizationStatusRestricted
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.CoreLocation.kCLLocationAccuracyHundredMeters
import platform.Foundation.NSError
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.darwin.NSObject
import kotlin.coroutines.resume

public class IosLocationProvider : LocationProvider {
    private val locationDelegate = LocationDelegate()

    private val locationManager: CLLocationManager by lazy {
        CLLocationManager().apply {
            delegate = locationDelegate
            desiredAccuracy = kCLLocationAccuracyHundredMeters
        }
    }

    override fun checkPermissionStatus(): LocationPermissionStatus {
        if (!isLocationServicesEnabled()) {
            return LocationPermissionStatus.SERVICES_DISABLED
        }
        return when (locationManager.authorizationStatus) {
            kCLAuthorizationStatusAuthorizedAlways,
            kCLAuthorizationStatusAuthorizedWhenInUse,
            -> LocationPermissionStatus.GRANTED

            kCLAuthorizationStatusNotDetermined -> LocationPermissionStatus.NOT_DETERMINED

            kCLAuthorizationStatusDenied,
            kCLAuthorizationStatusRestricted,
            -> LocationPermissionStatus.DENIED_PERMANENTLY

            else -> LocationPermissionStatus.DENIED
        }
    }

    override fun isLocationPermissionGranted(): Boolean {
        val status = locationManager.authorizationStatus
        return status == kCLAuthorizationStatusAuthorizedAlways ||
            status == kCLAuthorizationStatusAuthorizedWhenInUse
    }

    override fun isLocationServicesEnabled(): Boolean =
        CLLocationManager.locationServicesEnabled()

    override fun openAppSettings(): Boolean {
        val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return false
        val app = UIApplication.sharedApplication
        if (!app.canOpenURL(url)) return false
        app.openURL(url, options = emptyMap<Any?, Any?>(), completionHandler = null)
        return true
    }

    override suspend fun checkAndRequestLocation(config: LocationRequestConfig): LocationResult =
        withContext(Dispatchers.Main) {
            if (!isLocationServicesEnabled()) {
                return@withContext LocationResult.PermissionRationale(
                    LocationPermissionStatus.SERVICES_DISABLED,
                )
            }

            when (locationManager.authorizationStatus) {
                kCLAuthorizationStatusNotDetermined -> {
                    val granted = requestWhenInUseAuthorizationAwait()
                    if (granted) {
                        attemptLocationRequest(config)
                    } else {
                        LocationResult.PermissionRationale(LocationPermissionStatus.DENIED_PERMANENTLY)
                    }
                }

                kCLAuthorizationStatusAuthorizedAlways,
                kCLAuthorizationStatusAuthorizedWhenInUse,
                -> attemptLocationRequest(config)

                kCLAuthorizationStatusDenied,
                kCLAuthorizationStatusRestricted,
                -> LocationResult.PermissionRationale(LocationPermissionStatus.DENIED_PERMANENTLY)

                else -> LocationResult.Failure(
                    LocationError.Unknown("Unknown CoreLocation authorization status."),
                )
            }
        }

    override suspend fun getUserLocationWhenAvailable(config: LocationRequestConfig): LocationResult =
        withContext(Dispatchers.Main) {
            if (!isLocationServicesEnabled()) {
                return@withContext LocationResult.PermissionRationale(
                    LocationPermissionStatus.SERVICES_DISABLED,
                )
            }
            if (!isLocationPermissionGranted()) {
                return@withContext LocationResult.PermissionRationale(checkPermissionStatus())
            }
            attemptLocationRequest(config)
        }

    private suspend fun requestWhenInUseAuthorizationAwait(): Boolean =
        suspendCancellableCoroutine { continuation ->
            locationDelegate.onPermissionResult = { isGranted ->
                if (continuation.isActive) {
                    continuation.resume(isGranted)
                }
            }
            continuation.invokeOnCancellation {
                locationDelegate.onPermissionResult = null
            }
            locationManager.requestWhenInUseAuthorization()
        }

    private suspend fun attemptLocationRequest(config: LocationRequestConfig): LocationResult {
        locationManager.desiredAccuracy = if (config.requirePreciseLocation) {
            kCLLocationAccuracyBest
        } else {
            kCLLocationAccuracyHundredMeters
        }

        if (config.useLastKnownLocation) {
            locationManager.location?.toLatLong()?.let { cached ->
                return LocationResult.Success(cached)
            }
        }

        return try {
            withTimeout(config.timeoutMillis) {
                suspendCancellableCoroutine { continuation ->
                    locationDelegate.onLocationUpdate = { location ->
                        if (continuation.isActive) {
                            continuation.resume(LocationResult.Success(location.toLatLong()))
                        }
                    }

                    locationDelegate.onLocationError = { error ->
                        if (continuation.isActive) {
                            val fallback = locationManager.location?.toLatLong()
                            if (fallback != null) {
                                continuation.resume(LocationResult.Success(fallback))
                            } else {
                                val detail = error?.localizedDescription
                                    ?: "Unable to retrieve the current location."
                                continuation.resume(
                                    LocationResult.Failure(LocationError.Unknown(detail)),
                                )
                            }
                        }
                    }

                    continuation.invokeOnCancellation {
                        locationDelegate.onLocationUpdate = null
                        locationDelegate.onLocationError = null
                    }

                    locationManager.requestLocation()
                }
            }
        } catch (_: TimeoutCancellationException) {
            val fallback = locationManager.location?.toLatLong()
            if (fallback != null) {
                LocationResult.Success(fallback)
            } else {
                LocationResult.Failure(LocationError.Timeout)
            }
        } catch (e: Exception) {
            LocationResult.Failure(
                LocationError.Unknown(e.message ?: "Failed to retrieve location.", e),
            )
        }
    }

    private fun CLLocation.toLatLong(): LatLong =
        coordinate.useContents { LatLong(latitude, longitude) }

    private class LocationDelegate :
        NSObject(),
        CLLocationManagerDelegateProtocol {
        var onPermissionResult: ((Boolean) -> Unit)? = null
        var onLocationUpdate: ((CLLocation) -> Unit)? = null
        var onLocationError: ((NSError?) -> Unit)? = null

        override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
            handleAuthorizationChange(manager.authorizationStatus)
        }

        override fun locationManager(
            manager: CLLocationManager,
            didChangeAuthorizationStatus: Int,
        ) {
            handleAuthorizationChange(didChangeAuthorizationStatus)
        }

        private fun handleAuthorizationChange(status: Int) {
            if (status != kCLAuthorizationStatusNotDetermined) {
                val isGranted = status == kCLAuthorizationStatusAuthorizedWhenInUse ||
                    status == kCLAuthorizationStatusAuthorizedAlways
                val callback = onPermissionResult
                onPermissionResult = null
                callback?.invoke(isGranted)
            }
        }

        override fun locationManager(
            manager: CLLocationManager,
            didUpdateLocations: List<*>,
        ) {
            val location = didUpdateLocations.lastOrNull() as? CLLocation ?: return
            val callback = onLocationUpdate
            onLocationUpdate = null
            onLocationError = null
            callback?.invoke(location)
        }

        override fun locationManager(
            manager: CLLocationManager,
            didFailWithError: NSError,
        ) {
            val callback = onLocationError
            onLocationUpdate = null
            onLocationError = null
            callback?.invoke(didFailWithError)
        }
    }
}

public actual fun createLocationProvider(): LocationProvider = IosLocationProvider()
