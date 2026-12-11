@file:OptIn(ExperimentalForeignApi::class)

package io.github.johnsafwat.kgooglemaps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import cocoapods.GoogleMaps.GMSCameraPosition
import cocoapods.GoogleMaps.GMSCameraUpdate
import cocoapods.GoogleMaps.GMSCoordinateBounds
import cocoapods.GoogleMaps.GMSMapView
import cocoapods.GoogleMaps.GMSMapViewDelegateProtocol
import cocoapods.GoogleMaps.GMSMarker
import cocoapods.GoogleMaps.GMSServices
import cocoapods.GoogleMaps.animateToCameraPosition
import cocoapods.GoogleMaps.animateWithCameraUpdate
import cocoapods.GoogleMaps.kGMSTypeHybrid
import cocoapods.GoogleMaps.kGMSTypeNormal
import cocoapods.GoogleMaps.kGMSTypeSatellite
import cocoapods.GoogleMaps.kGMSTypeTerrain
import io.github.johnsafwat.kgooglemaps.location.LatLong
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGRectZero
import platform.CoreGraphics.CGSizeMake
import platform.CoreLocation.CLLocationCoordinate2D
import platform.CoreLocation.CLLocationCoordinate2DMake
import platform.UIKit.UIColor
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImage
import platform.darwin.NSObject
import kotlin.math.roundToInt

public actual object KGoogleMaps {
    public actual fun provideApiKey(apiKey: String) {
        GMSServices.provideAPIKey(apiKey)
    }

    public actual fun isGoogleMapsAvailable(): Boolean = true
}

@Composable
internal actual fun BindLocationPlatformContext() {
    // CoreLocation on iOS does not require an Activity/Context reference.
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
    val latestOnCameraChange = rememberUpdatedState(onCameraChange)
    val latestOnCameraIdle = rememberUpdatedState(onCameraIdle)
    val latestOnMarkerClick = rememberUpdatedState(onMarkerClick)
    val latestOnMapClick = rememberUpdatedState(onMapClick)

    val mapDelegate = remember(controller) {
        object : NSObject(), GMSMapViewDelegateProtocol {
            @ObjCSignatureOverride
            override fun mapView(
                mapView: GMSMapView,
                didChangeCameraPosition: GMSCameraPosition,
            ) {
                val position = didChangeCameraPosition.toKMapCameraPosition()
                controller.onCameraChanged(position, moving = true)
                latestOnCameraChange.value?.invoke(position)
            }

            @ObjCSignatureOverride
            override fun mapView(
                mapView: GMSMapView,
                idleAtCameraPosition: GMSCameraPosition,
            ) {
                val position = idleAtCameraPosition.toKMapCameraPosition()
                controller.onCameraChanged(position, moving = false)
                latestOnCameraIdle.value?.invoke(position)
            }

            override fun mapView(
                mapView: GMSMapView,
                didTapMarker: GMSMarker,
            ): Boolean {
                val marker = didTapMarker.userData as? KMapMarker ?: return false
                return latestOnMarkerClick.value?.invoke(marker) ?: false
            }

            override fun mapView(
                mapView: GMSMapView,
                didTapAtCoordinate: CValue<CLLocationCoordinate2D>,
            ) {
                val latLong = didTapAtCoordinate.useContents { LatLong(latitude, longitude) }
                latestOnMapClick.value?.invoke(latLong)
            }
        }
    }

    val mapView = remember {
        val initialCamera = GMSCameraPosition.cameraWithLatitude(
            latitude = controller.initialCamera.target.latitude,
            longitude = controller.initialCamera.target.longitude,
            zoom = controller.initialCamera.zoom,
            bearing = controller.initialCamera.bearing.toDouble(),
            viewingAngle = controller.initialCamera.tilt.toDouble(),
        )
        GMSMapView.mapWithFrame(CGRectZero.readValue(), initialCamera).apply {
            delegate = mapDelegate
        }
    }

    val iconCache = remember { mutableMapOf<KMapMarkerIcon, UIImage?>() }

    LaunchedEffect(controller, mapView) {
        controller.commands.collect { command ->
            when (command) {
                is KMapCameraCommand.AnimateTo -> {
                    val camera = GMSCameraPosition.cameraWithLatitude(
                        latitude = command.target.latitude,
                        longitude = command.target.longitude,
                        zoom = command.zoom,
                    )
                    mapView.animateToCameraPosition(camera)
                }

                is KMapCameraCommand.MoveTo -> {
                    val camera = GMSCameraPosition.cameraWithLatitude(
                        latitude = command.target.latitude,
                        longitude = command.target.longitude,
                        zoom = command.zoom,
                    )
                    mapView.moveCamera(GMSCameraUpdate.setCamera(camera))
                }

                is KMapCameraCommand.FitBounds -> {
                    if (command.points.size == 1) {
                        val single = command.points.first()
                        val update = GMSCameraUpdate.setTarget(
                            CLLocationCoordinate2DMake(single.latitude, single.longitude),
                            KMapCameraPosition.DEFAULT_ZOOM,
                        )
                        mapView.animateWithCameraUpdate(update)
                    } else if (command.points.size > 1) {
                        var bounds: GMSCoordinateBounds? = null
                        command.points.forEach { point ->
                            val coord = CLLocationCoordinate2DMake(point.latitude, point.longitude)
                            bounds = bounds?.includingCoordinate(coord)
                                ?: GMSCoordinateBounds(coord, coord)
                        }
                        bounds?.let { validBounds ->
                            val update = GMSCameraUpdate.fitBounds(
                                validBounds,
                                command.paddingPx.toDouble(),
                            )
                            mapView.animateWithCameraUpdate(update)
                        }
                    }
                }
            }
        }
    }

    UIKitView(
        factory = { mapView },
        modifier = modifier,
        update = { view ->
            view.mapType = mapType.toGmsMapType()
            view.myLocationEnabled = isMyLocationEnabled
            view.settings.compassButton = uiSettings.compassEnabled
            view.settings.myLocationButton = uiSettings.myLocationButtonEnabled
            view.settings.scrollGestures = uiSettings.scrollGesturesEnabled
            view.settings.zoomGestures = uiSettings.zoomGesturesEnabled
            view.settings.rotateGestures = uiSettings.rotateGesturesEnabled
            view.settings.tiltGestures = uiSettings.tiltGesturesEnabled

            view.clear()

            markers.forEach { marker ->
                addIosMarker(view, marker, iconCache)
            }
            if (userLocationMarker != null) {
                addIosMarker(view, userLocationMarker, iconCache)
            }
        },
        onRelease = { view ->
            view.delegate = null
        },
        properties = UIKitInteropProperties(
            isInteractive = true,
            isNativeAccessibilityEnabled = true,
        ),
    )
}

private fun addIosMarker(
    mapView: GMSMapView,
    marker: KMapMarker,
    iconCache: MutableMap<KMapMarkerIcon, UIImage?>,
) {
    val gmsMarker = GMSMarker().apply {
        position = CLLocationCoordinate2DMake(marker.position.latitude, marker.position.longitude)
        title = marker.title
        snippet = marker.snippet
        zIndex = marker.zIndex.roundToInt()
        userData = marker
        icon = resolveIosMarkerIcon(marker.icon, iconCache)
        map = mapView
    }
    gmsMarker.map = mapView
}

private fun resolveIosMarkerIcon(
    icon: KMapMarkerIcon,
    cache: MutableMap<KMapMarkerIcon, UIImage?>,
): UIImage? {
    if (icon is KMapMarkerIcon.Default) return null
    return cache.getOrPut(icon) {
        when (icon) {
            KMapMarkerIcon.Default -> null
            is KMapMarkerIcon.Tinted -> {
                val normalizedHue = ((icon.hue % 360f) + 360f) % 360f / 360.0
                val color = UIColor.colorWithHue(
                    hue = normalizedHue,
                    saturation = 0.85,
                    brightness = 0.9,
                    alpha = 1.0,
                )
                GMSMarker.markerImageWithColor(color)
            }

            is KMapMarkerIcon.Named -> {
                val original = UIImage.imageNamed(icon.name) ?: return@getOrPut null
                val w = icon.widthDp?.toDouble()
                val h = icon.heightDp?.toDouble()
                if (w != null && h != null) {
                    resizeUiImage(original, w, h)
                } else {
                    original
                }
            }
        }
    }
}

private fun resizeUiImage(
    image: UIImage,
    newWidth: Double,
    newHeight: Double,
): UIImage? {
    val newSize = CGSizeMake(newWidth, newHeight)
    UIGraphicsBeginImageContextWithOptions(newSize, false, 0.0)
    image.drawInRect(CGRectMake(0.0, 0.0, newWidth, newHeight))
    val resized = UIGraphicsGetImageFromCurrentImageContext()
    UIGraphicsEndImageContext()
    return resized
}

private fun GMSCameraPosition.toKMapCameraPosition(): KMapCameraPosition {
    val latLong = target.useContents { LatLong(latitude, longitude) }
    return KMapCameraPosition(
        target = latLong,
        zoom = zoom,
        bearing = bearing.toFloat(),
        tilt = viewingAngle.toFloat(),
    )
}

private fun KMapType.toGmsMapType(): ULong = when (this) {
    KMapType.NORMAL -> kGMSTypeNormal
    KMapType.SATELLITE -> kGMSTypeSatellite
    KMapType.TERRAIN -> kGMSTypeTerrain
    KMapType.HYBRID -> kGMSTypeHybrid
}
