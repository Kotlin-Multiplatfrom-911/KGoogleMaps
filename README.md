# KGoogleMaps

Modular **Compose Multiplatform Google Maps** and **runtime location permission + rationale** packages for **Android and iOS**, designed to drop cleanly into any Kotlin Multiplatform app with zero DI or brand lock-in.

---

## Modules

| Module | Maven Coordinates | What It Provides |
| --- | --- | --- |
| **`:kgooglemaps-location`** | `io.github.john-safwat:kgooglemaps-location:0.1.0` | Pure KMP (zero Compose, zero CocoaPods) runtime location permissions, `shouldShowRequestPermissionRationale` / iOS denial rationale flow, Android GPS `SettingsClient` resolution, `FusedLocationProviderClient` & iOS `CLLocationManager`, `openAppSettings()`, and `LatLong.distanceTo()`. |
| **`:kgooglemaps`** | `io.github.john-safwat:kgooglemaps:0.1.0` | Compose Multiplatform `KGoogleMapView` (Android `maps-compose` + iOS `GMSMapView` via CocoaPods), `KMapController` (`animateTo`, `moveTo`, `fitBounds`), custom markers, `KGoogleMapPicker`, `KLocationPermissionController`, brand-neutral rationale dialog/sheet UI, and `KGoogleMaps.isGoogleMapsAvailable()`. Transitive `api` on `:kgooglemaps-location`. |

You can adopt **both** via `:kgooglemaps`, or depend on **`:kgooglemaps-location`** alone if you only need runtime location permissions + rationale + GPS fetching.

---

## Installation

### 1. Gradle Dependencies

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            // Full Compose Google Maps + runtime location & rationale
            implementation("io.github.john-safwat:kgooglemaps:0.1.0")

            // Or location + runtime permissions + rationale only (zero Compose/CocoaPods)
            // implementation("io.github.john-safwat:kgooglemaps-location:0.1.0")
        }
    }
}
```

### 2. Platform Setup

#### Android
1. Add your Google Maps API key and location permissions to `AndroidManifest.xml`:
   ```xml
   <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
   <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />

   <application ...>
       <meta-data
           android:name="com.google.android.geo.API_KEY"
           android:value="YOUR_ANDROID_MAPS_API_KEY" />
   </application>
   ```
2. When using `:kgooglemaps` inside Compose, the hosting `ComponentActivity` is bound automatically via `LocalContext`. If you use `:kgooglemaps-location` outside Compose (e.g., in a ViewModel before Compose mounts), call once in `MainActivity.onCreate`:
   ```kotlin
   KLocationAndroid.init(this)
   ```

#### iOS
1. Add `pod 'GoogleMaps', '9.4.0'` (or compatible `9.x`) to your `iosApp/Podfile` and run `pod install`.
2. Add `NSLocationWhenInUseUsageDescription` to your `Info.plist`.
3. Provide your iOS Google Maps API key before displaying `KGoogleMapView`:
   ```kotlin
   KGoogleMaps.provideApiKey("YOUR_IOS_MAPS_API_KEY")
   ```

---

## Usage Examples

### 1. Turnkey Location Picker with Runtime Permission & Rationale

```kotlin
import io.github.johnsafwat.kgooglemaps.KGoogleMapPicker
import io.github.johnsafwat.kgooglemaps.KMapCameraPosition
import io.github.johnsafwat.kgooglemaps.rememberKMapController
import io.github.johnsafwat.kgooglemaps.location.LatLong

@Composable
fun PickAddressScreen(onConfirm: (LatLong) -> Unit) {
    val mapController = rememberKMapController(
        initialCamera = KMapCameraPosition(target = LatLong(30.0444, 31.2357), zoom = 16f),
    )

    KGoogleMapPicker(
        mapController = mapController,
        autoRequestLocationOnStart = true,
        onLocationSelected = { coords ->
            // Updated whenever user drags map or taps "My Location"
        },
        // Optionally override centerPinContent, myLocationButtonContent,
        // rationaleContent (e.g. a bottom sheet), or unavailableContent
    )
}
```

### 2. Multi-Marker Store / Branch Locator with `fitBounds`

```kotlin
val mapController = rememberKMapController()

LaunchedEffect(stores, userLocation) {
    val allPoints = stores.map { it.coordinates } + listOfNotNull(userLocation)
    mapController.fitBounds(allPoints, paddingPx = 100)
}

KGoogleMapView(
    modifier = Modifier.fillMaxSize(),
    controller = mapController,
    markers = stores.map { store ->
        KMapMarker(
            id = store.id,
            position = store.coordinates,
            title = store.name,
            snippet = store.address,
            icon = KMapMarkerIcon.Named("ic_store_pin", widthDp = 24, heightDp = 24),
            tag = store,
        )
    },
    userLocationMarker = userLocation?.let {
        KMapMarker(
            id = "user",
            position = it,
            title = "My Location",
            icon = KMapMarkerIcon.Tinted(hue = 210f),
            zIndex = 1f,
        )
    },
    onMarkerClick = { marker ->
        // Access your attached domain object cleanly
        val clickedStore = marker.tag
        true
    },
)
```

### 3. Standalone Runtime Location & Rationale (`:kgooglemaps-location`)

```kotlin
val locationProvider = createLocationProvider()

// Callback API (with explicit rationale callback)
locationProvider.checkAndRequestLocation(
    onSuccess = { latLong -> /* got coordinates */ },
    onPermissionRationale = {
        // Show your rationale dialog / bottom sheet, then call:
        // locationProvider.openAppSettings()
    },
    onError = { error -> /* handle LocationError */ },
)

// Or structured sealed LocationResult API
when (val result = locationProvider.checkAndRequestLocation()) {
    is LocationResult.Success -> use(result.location)
    is LocationResult.PermissionRationale -> showRationale(result.status)
    is LocationResult.Failure -> handleError(result.error)
}
```

---

## Development & Verification

```bash
# Run Android host and iOS Simulator unit tests
./gradlew :kgooglemaps-location:testAndroidHostTest :kgooglemaps-location:iosSimulatorArm64Test :kgooglemaps:testAndroidHostTest

# Compile all Android & iOS targets (including GoogleMaps CocoaPods cinterop)
./gradlew :kgooglemaps-location:compileAndroidMain :kgooglemaps-location:compileKotlinIosArm64 :kgooglemaps-location:compileKotlinIosSimulatorArm64 :kgooglemaps-location:compileKotlinIosX64 :kgooglemaps:compileAndroidMain :kgooglemaps:compileKotlinIosArm64 :kgooglemaps:compileKotlinIosSimulatorArm64

# Verify Maven Local publications
./gradlew :kgooglemaps-location:publishToMavenLocal :kgooglemaps:publishToMavenLocal
```

See [PUBLISHING.md](./PUBLISHING.md) for Maven Central and **klibs.io** release instructions.

## License

Licensed under the [Apache License, Version 2.0](./LICENSE).
