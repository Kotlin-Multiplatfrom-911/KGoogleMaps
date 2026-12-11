package io.github.johnsafwat.kgooglemaps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.johnsafwat.kgooglemaps.location.LatLong
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Stateful camera controller for [KGoogleMapView].
 *
 * Allows moving or animating the camera programmatically from ViewModels, Composables, or location
 * permission callbacks without coupling the map to app-specific navigation events.
 */
@Stable
public class KMapController(
    public val initialCamera: KMapCameraPosition = KMapCameraPosition(),
) {
    private val _commands = MutableSharedFlow<KMapCameraCommand>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    internal val commands: SharedFlow<KMapCameraCommand> = _commands.asSharedFlow()

    /** Latest camera position reported by the native Google Map view. */
    public var currentCameraPosition: KMapCameraPosition by mutableStateOf(initialCamera)
        internal set

    /** Returns `true` while the user or an animation is actively moving the map camera. */
    public var isCameraMoving: Boolean by mutableStateOf(false)
        internal set

    /** Smoothly animates the camera to [target] at [zoom]. */
    public fun animateTo(
        target: LatLong,
        zoom: Float = currentCameraPosition.zoom.takeIf { it > 0f } ?: KMapCameraPosition.DEFAULT_ZOOM,
    ) {
        _commands.tryEmit(KMapCameraCommand.AnimateTo(target = target, zoom = zoom))
    }

    /** Immediately moves the camera to [target] at [zoom] without animation. */
    public fun moveTo(
        target: LatLong,
        zoom: Float = currentCameraPosition.zoom.takeIf { it > 0f } ?: KMapCameraPosition.DEFAULT_ZOOM,
    ) {
        _commands.tryEmit(KMapCameraCommand.MoveTo(target = target, zoom = zoom))
    }

    /**
     * Animates the camera to fit all valid, non-zero coordinates in [points] with [paddingPx]
     * screen-edge padding.
     */
    public fun fitBounds(
        points: List<LatLong>,
        paddingPx: Int = 100,
    ) {
        val validPoints = points.filter { it.isValid && !it.isZero }
        if (validPoints.isEmpty()) return
        _commands.tryEmit(
            KMapCameraCommand.FitBounds(
                points = validPoints,
                paddingPx = paddingPx.coerceAtLeast(0),
            ),
        )
    }

    internal fun onCameraChanged(position: KMapCameraPosition, moving: Boolean) {
        currentCameraPosition = position
        isCameraMoving = moving
    }
}

/**
 * Creates and remembers a [KMapController] scoped to the composition.
 */
@Composable
public fun rememberKMapController(
    initialCamera: KMapCameraPosition = KMapCameraPosition(),
): KMapController = remember { KMapController(initialCamera) }
