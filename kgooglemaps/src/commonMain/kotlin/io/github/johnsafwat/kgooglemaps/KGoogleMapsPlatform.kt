package io.github.johnsafwat.kgooglemaps

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.johnsafwat.kgooglemaps.location.LatLong

/**
 * Platform entry points for Google Maps SDK setup and availability checks.
 */
public expect object KGoogleMaps {
    /**
     * Registers the Google Maps API key on iOS (`GMSServices.provideAPIKey(apiKey)`).
     * On Android this is a no-op because the API key is supplied in `AndroidManifest.xml`.
     */
    public fun provideApiKey(apiKey: String)

    /**
     * Checks whether Google Maps can render on the current device (verifies Google Play Services
     * availability on Android; returns `true` on iOS).
     */
    public fun isGoogleMapsAvailable(): Boolean
}

@Composable
internal expect fun BindLocationPlatformContext()

@Composable
internal expect fun PlatformGoogleMapView(
    modifier: Modifier,
    controller: KMapController,
    markers: List<KMapMarker>,
    userLocationMarker: KMapMarker?,
    mapType: KMapType,
    uiSettings: KMapUiSettings,
    isMyLocationEnabled: Boolean,
    onCameraChange: ((KMapCameraPosition) -> Unit)?,
    onCameraIdle: ((KMapCameraPosition) -> Unit)?,
    onMarkerClick: ((KMapMarker) -> Boolean)?,
    onMapClick: ((LatLong) -> Unit)?,
)
