package io.github.johnsafwat.kgooglemaps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.johnsafwat.kgooglemaps.location.LatLong
import io.github.johnsafwat.kgooglemaps.location.LocationError
import io.github.johnsafwat.kgooglemaps.location.LocationPermissionStatus
import io.github.johnsafwat.kgooglemaps.location.LocationRequestConfig

/**
 * Turnkey, fully customizable Google Maps location picker combining:
 * - [KGoogleMapView] (Android `maps-compose` & iOS `GMSMapView`)
 * - Runtime location permission + rationale + GPS resolution via [KLocationPermissionController]
 * - Customizable center pin overlay ([centerPinContent])
 * - Customizable "My Location" button ([myLocationButtonContent])
 * - Customizable rationale UI ([rationaleContent], defaults to [KLocationPermissionRationaleDialog])
 * - Customizable extra overlays ([overlayContent], e.g. search bar or confirm button)
 */
@Composable
public fun KGoogleMapPicker(
    modifier: Modifier = Modifier,
    mapController: KMapController = rememberKMapController(),
    locationController: KLocationPermissionController = rememberKLocationPermissionController(),
    locationRequestConfig: LocationRequestConfig = LocationRequestConfig(),
    autoRequestLocationOnStart: Boolean = true,
    userLocationZoom: Float = 17f,
    markers: List<KMapMarker> = emptyList(),
    mapType: KMapType = KMapType.NORMAL,
    uiSettings: KMapUiSettings = KMapUiSettings(),
    onLocationSelected: ((LatLong) -> Unit)? = null,
    onCameraChange: ((KMapCameraPosition) -> Unit)? = null,
    onMarkerClick: ((KMapMarker) -> Boolean)? = null,
    onLocationError: ((LocationError) -> Unit)? = null,
    centerPinContent: (@Composable () -> Unit)? = { DefaultCenterPin() },
    myLocationButtonContent: (@Composable (isLoading: Boolean, onClick: () -> Unit) -> Unit)? = { isLoading, onClick ->
        DefaultMyLocationButton(isLoading = isLoading, onClick = onClick)
    },
    rationaleContent: (@Composable (status: LocationPermissionStatus?, onOpenSettings: () -> Unit, onDismiss: () -> Unit) -> Unit)? = null,
    unavailableContent: (@Composable () -> Unit)? = null,
    overlayContent: (@Composable BoxScope.() -> Unit)? = null,
) {
    LaunchedEffect(autoRequestLocationOnStart) {
        if (autoRequestLocationOnStart) {
            locationController.requestLocation(
                config = locationRequestConfig,
                onSuccess = { coords ->
                    mapController.animateTo(coords, zoom = userLocationZoom)
                    onLocationSelected?.invoke(coords)
                },
                onError = onLocationError,
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        KGoogleMapView(
            modifier = Modifier.fillMaxSize(),
            controller = mapController,
            markers = markers,
            mapType = mapType,
            uiSettings = uiSettings,
            onCameraChange = onCameraChange,
            onCameraIdle = { camera ->
                onLocationSelected?.invoke(camera.target)
            },
            onMarkerClick = onMarkerClick,
            unavailableContent = unavailableContent,
        )

        if (centerPinContent != null) {
            Box(modifier = Modifier.align(Alignment.Center)) {
                centerPinContent()
            }
        }

        if (myLocationButtonContent != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
            ) {
                myLocationButtonContent(locationController.isLoadingLocation) {
                    locationController.requestLocation(
                        config = locationRequestConfig,
                        onSuccess = { coords ->
                            mapController.animateTo(coords, zoom = userLocationZoom)
                            onLocationSelected?.invoke(coords)
                        },
                        onError = onLocationError,
                    )
                }
            }
        }

        overlayContent?.invoke(this)
    }

    if (locationController.showRationale) {
        if (rationaleContent != null) {
            rationaleContent(
                locationController.rationaleStatus,
                { locationController.openAppSettings() },
                { locationController.dismissRationale() },
            )
        } else {
            KLocationPermissionRationaleDialog(
                visible = true,
                status = locationController.rationaleStatus,
                onOpenSettings = { locationController.openAppSettings() },
                onDismiss = { locationController.dismissRationale() },
            )
        }
    }
}

@Composable
private fun DefaultCenterPin() {
    Box(
        modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
    )
}

@Composable
private fun DefaultMyLocationButton(
    isLoading: Boolean,
    onClick: () -> Unit,
) {
    FloatingActionButton(
        onClick = { if (!isLoading) onClick() },
        shape = CircleShape,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
            )
        } else {
            Text(text = "◎", style = MaterialTheme.typography.titleMedium)
        }
    }
}
