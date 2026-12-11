package io.github.johnsafwat.kgooglemaps.location

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocationModelsTest {
    @Test
    fun latLongValidationAndZeroCheck() {
        assertTrue(LatLong(30.0444, 31.2357).isValid)
        assertTrue(LatLong.ZERO.isZero)
        assertFalse(LatLong(30.0444, 31.2357).isZero)
        assertFalse(LatLong(95.0, 31.0).isValid)
        assertFalse(LatLong(30.0, -181.0).isValid)
    }

    @Test
    fun latLongDistanceToComputesHaversineMeters() {
        val cairo = LatLong(30.0444, 31.2357)
        val gizaPyramids = LatLong(29.9792, 31.1342)
        val distanceMeters = cairo.distanceTo(gizaPyramids)

        // Expected ~12.2 km between downtown Cairo and Giza Pyramids
        assertTrue(distanceMeters in 11_500.0..13_000.0, "Unexpected distance: $distanceMeters")
        assertEquals(0.0, cairo.distanceTo(cairo), 0.001)
    }

    @Test
    fun locationRequestConfigValidatesBounds() {
        assertFailsWith<IllegalArgumentException> {
            LocationRequestConfig(timeoutMillis = 0L)
        }
        assertFailsWith<IllegalArgumentException> {
            LocationRequestConfig(gpsWarmupDelayMillis = -1L)
        }
    }

    @Test
    fun locationProviderCallbackOverloadsRouteAllResultVariants() = runTest {
        val target = LatLong(30.0444, 31.2357)
        val fake = FakeLocationProvider()

        // 1. Success
        fake.nextResult = LocationResult.Success(target)
        var received: LatLong? = null
        fake.checkAndRequestLocation(
            onSuccess = { received = it },
            onPermissionRationale = { error("Unexpected rationale") },
            onError = { error("Unexpected error: $it") },
        )
        assertEquals(target, received)

        // 2. PermissionRationale
        fake.nextResult = LocationResult.PermissionRationale(LocationPermissionStatus.DENIED)
        var rationaleCalled = false
        fake.checkAndRequestLocation(
            onSuccess = { error("Unexpected success") },
            onPermissionRationale = { rationaleCalled = true },
            onError = { error("Unexpected error: $it") },
        )
        assertTrue(rationaleCalled)

        // 3. Failure
        fake.nextResult = LocationResult.Failure(LocationError.LocationServicesDisabled)
        var receivedError: LocationError? = null
        fake.getUserLocationWhenAvailable(
            onSuccess = { error("Unexpected success") },
            onPermissionRationale = { error("Unexpected rationale") },
            onError = { receivedError = it },
        )
        assertEquals(LocationError.LocationServicesDisabled, receivedError)
    }

    private class FakeLocationProvider : LocationProvider {
        var nextResult: LocationResult = LocationResult.Failure(LocationError.LocationUnavailable)

        override fun checkPermissionStatus(): LocationPermissionStatus =
            LocationPermissionStatus.NOT_DETERMINED

        override fun isLocationPermissionGranted(): Boolean = false

        override fun isLocationServicesEnabled(): Boolean = true

        override fun openAppSettings(): Boolean = true

        override suspend fun checkAndRequestLocation(config: LocationRequestConfig): LocationResult =
            nextResult

        override suspend fun getUserLocationWhenAvailable(config: LocationRequestConfig): LocationResult =
            nextResult
    }
}
