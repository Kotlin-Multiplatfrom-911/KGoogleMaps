package io.github.johnsafwat.kgooglemaps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.johnsafwat.kgooglemaps.location.LatLong

/**
 * Modular Compose Multiplatform Google Maps view backed by `maps-compose` on Android and
 * `GMSMapView` (GoogleMaps CocoaPod) on iOS.
 *
 * Supports both:
 * - **Location picker mode:** observe [onCameraChange] / [onCameraIdle] and control the camera via
 *   [controller] (`animateTo` / `moveTo`).
 * - **Markers / store locator mode:** pass [markers], optional [userLocationMarker], [onMarkerClick],
 *   and call `controller.fitBounds(...)`.
 *
 * Automatically checks [KGoogleMaps.isGoogleMapsAvailable] and renders [unavailableContent] if
 * Google Play Services is missing on Android.
 */
@Composable
public fun KGoogleMapView(
    modifier: Modifier = Modifier,
    controller: KMapController = rememberKMapController(),
    markers: List<KMapMarker> = emptyList(),
    userLocationMarker: KMapMarker? = null,
    mapType: KMapType = KMapType.NORMAL,
    uiSettings: KMapUiSettings = KMapUiSettings(),
    isMyLocationEnabled: Boolean = false,
    onCameraChange: ((KMapCameraPosition) -> Unit)? = null,
    onCameraIdle: ((KMapCameraPosition) -> Unit)? = null,
    onMarkerClick: ((KMapMarker) -> Boolean)? = null,
    onMapClick: ((LatLong) -> Unit)? = null,
    unavailableContent: (@Composable () -> Unit)? = null,
) {
    BindLocationPlatformContext()
    val isAvailable = remember { KGoogleMaps.isGoogleMapsAvailable() }

    if (!isAvailable) {
        if (unavailableContent != null) {
            Box(modifier = modifier) {
                unavailableContent()
            }
        } else {
            DefaultUnavailableMapPlaceholder(modifier = modifier)
        }
        return
    }

    PlatformGoogleMapView(
        modifier = modifier,
        controller = controller,
        markers = markers,
        userLocationMarker = userLocationMarker,
        mapType = mapType,
        uiSettings = uiSettings,
        isMyLocationEnabled = isMyLocationEnabled,
        onCameraChange = onCameraChange,
        onCameraIdle = onCameraIdle,
        onMarkerClick = onMarkerClick,
        onMapClick = onMapClick,
    )
}

/**
 * Brand-neutral fallback displayed when Google Maps / Google Play Services is unavailable on the
 * device. Pass a custom [unavailableContent] lambda to [KGoogleMapView] to replace it.
 */
@Composable
public fun DefaultUnavailableMapPlaceholder(
    modifier: Modifier = Modifier,
    title: String = "Maps Unavailable",
    message: String = "Google Play Services is required to display Google Maps on this device.",
) {
    Box(
        modifier = modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
