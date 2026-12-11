package io.github.johnsafwat.kgooglemaps

import androidx.compose.runtime.Immutable
import io.github.johnsafwat.kgooglemaps.location.LatLong

/**
 * Map tile rendering style supported on both Android and iOS Google Maps.
 */
public enum class KMapType {
    NORMAL,
    SATELLITE,
    TERRAIN,
    HYBRID,
}

/**
 * Snapshot of the Google Map camera position.
 */
@Immutable
public data class KMapCameraPosition(
    val target: LatLong = LatLong.ZERO,
    val zoom: Float = DEFAULT_ZOOM,
    val bearing: Float = 0f,
    val tilt: Float = 0f,
) {
    public companion object {
        public const val DEFAULT_ZOOM: Float = 15f
    }
}

/**
 * Interactive UI & gesture controls for [KGoogleMapView].
 */
@Immutable
public data class KMapUiSettings(
    val compassEnabled: Boolean = false,
    val mapToolbarEnabled: Boolean = false,
    val zoomControlsEnabled: Boolean = false,
    val myLocationButtonEnabled: Boolean = false,
    val scrollGesturesEnabled: Boolean = true,
    val zoomGesturesEnabled: Boolean = true,
    val rotateGesturesEnabled: Boolean = true,
    val tiltGesturesEnabled: Boolean = true,
)

/**
 * Cross-platform marker icon specification.
 */
@Immutable
public sealed interface KMapMarkerIcon {
    /** Standard Google Maps red pin. */
    public data object Default : KMapMarkerIcon

    /**
     * Platform-named drawable/asset icon:
     * - **Android:** resolved from `drawable/<name>` (supports VectorDrawable and BitmapDrawable).
     * - **iOS:** resolved via `UIImage.imageNamed(name)` and optionally resized to [widthDp] x [heightDp].
     */
    public data class Named(
        val name: String,
        val widthDp: Int? = null,
        val heightDp: Int? = null,
    ) : KMapMarkerIcon

    /** Standard Google Maps pin tinted by hue angle (`0f..360f`, e.g. `210f` for azure). */
    public data class Tinted(
        val hue: Float,
    ) : KMapMarkerIcon
}

/**
 * Declarative map marker model usable for store locators, pins, or user location indicators.
 */
@Immutable
public data class KMapMarker(
    val id: String,
    val position: LatLong,
    val title: String? = null,
    val snippet: String? = null,
    val icon: KMapMarkerIcon = KMapMarkerIcon.Default,
    val zIndex: Float = 0f,
    val tag: Any? = null,
)

/**
 * Imperative camera commands dispatched through [KMapController].
 */
public sealed interface KMapCameraCommand {
    public data class AnimateTo(
        val target: LatLong,
        val zoom: Float = KMapCameraPosition.DEFAULT_ZOOM,
    ) : KMapCameraCommand

    public data class MoveTo(
        val target: LatLong,
        val zoom: Float = KMapCameraPosition.DEFAULT_ZOOM,
    ) : KMapCameraCommand

    public data class FitBounds(
        val points: List<LatLong>,
        val paddingPx: Int = 100,
    ) : KMapCameraCommand
}
