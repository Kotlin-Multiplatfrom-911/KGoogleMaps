package io.github.johnsafwat.kgooglemaps

import android.content.Context
import android.graphics.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import io.github.johnsafwat.kgooglemaps.location.KLocationAndroid
import io.github.johnsafwat.kgooglemaps.location.LatLong
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

public actual object KGoogleMaps {
    public actual fun provideApiKey(apiKey: String) {
        // Android reads com.google.android.geo.API_KEY from AndroidManifest.xml.
    }

    public actual fun isGoogleMapsAvailable(): Boolean {
        val context = KLocationAndroid.applicationContext() ?: return true
        val status = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
        return status == ConnectionResult.SUCCESS
    }
}

@Composable
internal actual fun BindLocationPlatformContext() {
    val context = LocalContext.current
    remember(context) {
        KLocationAndroid.attachContext(context)
        true
    }
}

@Composable
internal actual fun PlatformGoogleMapView(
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
) {
    val context = LocalContext.current
    val latestOnCameraChange = rememberUpdatedState(onCameraChange)
    val latestOnCameraIdle = rememberUpdatedState(onCameraIdle)
    val latestOnMarkerClick = rememberUpdatedState(onMarkerClick)
    val latestOnMapClick = rememberUpdatedState(onMapClick)

    val cameraPositionState = rememberCameraPositionState {
        position = controller.initialCamera.toGoogleCameraPosition()
    }

    LaunchedEffect(cameraPositionState) {
        snapshotFlow { cameraPositionState.position }
            .distinctUntilChanged()
            .collect { position ->
                val mapped = position.toKMapCameraPosition()
                controller.onCameraChanged(mapped, moving = cameraPositionState.isMoving)
                latestOnCameraChange.value?.invoke(mapped)
            }
    }

    LaunchedEffect(cameraPositionState.isMoving) {
        val mapped = cameraPositionState.position.toKMapCameraPosition()
        controller.onCameraChanged(mapped, moving = cameraPositionState.isMoving)
        if (!cameraPositionState.isMoving) {
            latestOnCameraIdle.value?.invoke(mapped)
        }
    }

    LaunchedEffect(controller) {
        controller.commands.collect { command ->
            when (command) {
                is KMapCameraCommand.AnimateTo -> {
                    cameraPositionState.animate(
                        CameraUpdateFactory.newLatLngZoom(
                            LatLng(command.target.latitude, command.target.longitude),
                            command.zoom,
                        ),
                    )
                }

                is KMapCameraCommand.MoveTo -> {
                    cameraPositionState.move(
                        CameraUpdateFactory.newLatLngZoom(
                            LatLng(command.target.latitude, command.target.longitude),
                            command.zoom,
                        ),
                    )
                }

                is KMapCameraCommand.FitBounds -> {
                    if (command.points.size == 1) {
                        val single = command.points.first()
                        cameraPositionState.animate(
                            CameraUpdateFactory.newLatLngZoom(
                                LatLng(single.latitude, single.longitude),
                                KMapCameraPosition.DEFAULT_ZOOM,
                            ),
                        )
                    } else if (command.points.size > 1) {
                        val builder = LatLngBounds.Builder()
                        command.points.forEach { point ->
                            builder.include(LatLng(point.latitude, point.longitude))
                        }
                        runCatching {
                            cameraPositionState.animate(
                                CameraUpdateFactory.newLatLngBounds(builder.build(), command.paddingPx),
                            )
                        }
                    }
                }
            }
        }
    }

    val androidProperties = remember(mapType, isMyLocationEnabled) {
        MapProperties(
            mapType = mapType.toAndroidMapType(),
            isMyLocationEnabled = isMyLocationEnabled,
        )
    }

    val androidUiSettings = remember(uiSettings) {
        MapUiSettings(
            compassEnabled = uiSettings.compassEnabled,
            mapToolbarEnabled = uiSettings.mapToolbarEnabled,
            zoomControlsEnabled = uiSettings.zoomControlsEnabled,
            myLocationButtonEnabled = uiSettings.myLocationButtonEnabled,
            scrollGesturesEnabled = uiSettings.scrollGesturesEnabled,
            zoomGesturesEnabled = uiSettings.zoomGesturesEnabled,
            rotationGesturesEnabled = uiSettings.rotateGesturesEnabled,
            tiltGesturesEnabled = uiSettings.tiltGesturesEnabled,
        )
    }

    GoogleMap(
        modifier = modifier,
        cameraPositionState = cameraPositionState,
        properties = androidProperties,
        uiSettings = androidUiSettings,
        onMapClick = { latLng ->
            latestOnMapClick.value?.invoke(LatLong(latLng.latitude, latLng.longitude))
        },
    ) {
        markers.forEach { marker ->
            RenderAndroidMarker(
                context = context,
                marker = marker,
                onClick = { latestOnMarkerClick.value?.invoke(marker) ?: false },
            )
        }

        if (userLocationMarker != null) {
            RenderAndroidMarker(
                context = context,
                marker = userLocationMarker,
                onClick = { latestOnMarkerClick.value?.invoke(userLocationMarker) ?: false },
            )
        }
    }
}

@Composable
private fun RenderAndroidMarker(
    context: Context,
    marker: KMapMarker,
    onClick: () -> Boolean,
) {
    val position = LatLng(marker.position.latitude, marker.position.longitude)
    val markerState = remember(marker.id) { MarkerState(position = position) }
    LaunchedEffect(position) {
        markerState.position = position
    }
    val descriptor = remember(marker.icon, context) {
        resolveAndroidMarkerIcon(context, marker.icon)
    }

    Marker(
        state = markerState,
        title = marker.title,
        snippet = marker.snippet,
        icon = descriptor,
        zIndex = marker.zIndex,
        onClick = { onClick() },
    )
}

private fun resolveAndroidMarkerIcon(
    context: Context,
    icon: KMapMarkerIcon,
): BitmapDescriptor? = when (icon) {
    KMapMarkerIcon.Default -> null
    is KMapMarkerIcon.Tinted -> BitmapDescriptorFactory.defaultMarker(icon.hue)
    is KMapMarkerIcon.Named -> bitmapDescriptorFromDrawableName(
        context = context,
        name = icon.name,
        widthDp = icon.widthDp,
        heightDp = icon.heightDp,
    )
}

private fun bitmapDescriptorFromDrawableName(
    context: Context,
    name: String,
    widthDp: Int?,
    heightDp: Int?,
): BitmapDescriptor? {
    val resId = context.resources.getIdentifier(name, "drawable", context.packageName)
    if (resId == 0) return null
    val drawable = ContextCompat.getDrawable(context, resId) ?: return null

    val density = context.resources.displayMetrics.density
    val widthPx = widthDp?.let { (it * density).roundToInt() }
        ?: drawable.intrinsicWidth.takeIf { it > 0 }
        ?: (32 * density).roundToInt()
    val heightPx = heightDp?.let { (it * density).roundToInt() }
        ?: drawable.intrinsicHeight.takeIf { it > 0 }
        ?: (32 * density).roundToInt()

    val bitmap = createBitmap(widthPx.coerceAtLeast(1), heightPx.coerceAtLeast(1))
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return BitmapDescriptorFactory.fromBitmap(bitmap)
}

private fun KMapCameraPosition.toGoogleCameraPosition(): CameraPosition =
    CameraPosition.Builder()
        .target(LatLng(target.latitude, target.longitude))
        .zoom(zoom)
        .bearing(bearing)
        .tilt(tilt)
        .build()

private fun CameraPosition.toKMapCameraPosition(): KMapCameraPosition =
    KMapCameraPosition(
        target = LatLong(target.latitude, target.longitude),
        zoom = zoom,
        bearing = bearing,
        tilt = tilt,
    )

private fun KMapType.toAndroidMapType(): MapType = when (this) {
    KMapType.NORMAL -> MapType.NORMAL
    KMapType.SATELLITE -> MapType.SATELLITE
    KMapType.TERRAIN -> MapType.TERRAIN
    KMapType.HYBRID -> MapType.HYBRID
}
