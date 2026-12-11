package io.github.johnsafwat.kgooglemaps

import io.github.johnsafwat.kgooglemaps.location.LatLong
import io.github.johnsafwat.kgooglemaps.location.LocationError
import io.github.johnsafwat.kgooglemaps.location.LocationPermissionStatus
import io.github.johnsafwat.kgooglemaps.location.LocationProvider
import io.github.johnsafwat.kgooglemaps.location.LocationRequestConfig
import io.github.johnsafwat.kgooglemaps.location.LocationResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class KMapControllerTest {
    @Test
    fun mapControllerEmitsAnimateMoveAndFitBoundsCommands() = runTest {
        val initial = KMapCameraPosition(target = LatLong(30.0444, 31.2357), zoom = 16f)
        val controller = KMapController(initial)
        assertEquals(initial, controller.currentCameraPosition)

        val received = mutableListOf<KMapCameraCommand>()
        val job = launch {
            received += controller.commands.first()
        }
        advanceUntilIdle()

        val giza = LatLong(29.9792, 31.1342)
        controller.animateTo(giza, zoom = 17f)
        advanceUntilIdle()
        job.join()

        assertEquals(listOf<KMapCameraCommand>(KMapCameraCommand.AnimateTo(giza, 17f)), received)

        // fitBounds filters out zero/invalid points
        val fitJob = launch {
            received += controller.commands.first()
        }
        advanceUntilIdle()

        controller.fitBounds(
            points = listOf(LatLong.ZERO, LatLong(999.0, 0.0), giza),
            paddingPx = 80,
        )
        advanceUntilIdle()
        fitJob.join()

        assertEquals(
            KMapCameraCommand.FitBounds(points = listOf(giza), paddingPx = 80),
            received.last(),
        )
    }

    @Test
    fun locationPermissionControllerManagesRationaleAndSuccessStates() = runTest {
        val fakeProvider = FakeLocationProvider()
        val controller = KLocationPermissionController(fakeProvider, this)

        // 1. Permission rationale triggers showRationale = true
        fakeProvider.nextResult = LocationResult.PermissionRationale(LocationPermissionStatus.DENIED)
        var rationaleStatus: LocationPermissionStatus? = null
        controller.requestLocation(
            onPermissionRationale = { rationaleStatus = it },
        )
        advanceUntilIdle()

        assertTrue(controller.showRationale)
        assertEquals(LocationPermissionStatus.DENIED, controller.rationaleStatus)
        assertEquals(LocationPermissionStatus.DENIED, rationaleStatus)
        assertFalse(controller.isLoadingLocation)

        // 2. openAppSettings dismisses rationale and delegates to provider
        assertTrue(controller.openAppSettings())
        assertFalse(controller.showRationale)
        assertEquals(1, fakeProvider.openSettingsCount)

        // 3. Success updates currentLocation & clears rationale/errors
        val cairo = LatLong(30.0444, 31.2357)
        fakeProvider.nextResult = LocationResult.Success(cairo)
        controller.requestLocation()
        advanceUntilIdle()

        assertEquals(cairo, controller.currentLocation)
        assertEquals(LocationPermissionStatus.GRANTED, controller.permissionStatus)
        assertFalse(controller.showRationale)
        assertNull(controller.lastError)

        // 4. Failure records lastError
        fakeProvider.nextResult = LocationResult.Failure(LocationError.LocationServicesDisabled)
        controller.fetchLocationWhenAvailable()
        advanceUntilIdle()

        assertEquals(LocationError.LocationServicesDisabled, controller.lastError)
    }

    private class FakeLocationProvider : LocationProvider {
        var nextResult: LocationResult = LocationResult.Failure(LocationError.LocationUnavailable)
        var openSettingsCount: Int = 0

        override fun checkPermissionStatus(): LocationPermissionStatus =
            LocationPermissionStatus.NOT_DETERMINED

        override fun isLocationPermissionGranted(): Boolean = false

        override fun isLocationServicesEnabled(): Boolean = true

        override fun openAppSettings(): Boolean {
            openSettingsCount++
            return true
        }

        override suspend fun checkAndRequestLocation(config: LocationRequestConfig): LocationResult =
            nextResult

        override suspend fun getUserLocationWhenAvailable(config: LocationRequestConfig): LocationResult =
            nextResult
    }
}
