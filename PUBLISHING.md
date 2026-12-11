# Publishing KGoogleMaps to Maven Central & klibs.io

Both modules are pre-configured for **Sonatype Central Portal** (`com.vanniktech.maven.publish:0.37.0`) and **klibs.io** indexing (`org.jetbrains.kotlin.klibs-io-notifier:0.0.1`):

- `io.github.john-safwat:kgooglemaps-location:0.1.0`
- `io.github.john-safwat:kgooglemaps:0.1.0`

---

## 1. Pre-Publish Checklist

1. Create the **public** GitHub repository and verify `githubRepoUrl` in `gradle.properties` matches its exact URL (`https://github.com/Kotlin-Multiplatfrom-911/KGoogleMaps`).
2. Ensure CocoaPods (`pod`) and Xcode are installed on macOS so `:kgooglemaps` builds the `GoogleMaps` cinterop klibs for `iosArm64`, `iosSimulatorArm64`, and `iosX64`.
3. Verify local publications first:
   ```bash
   ./gradlew :kgooglemaps-location:publishToMavenLocal :kgooglemaps:publishToMavenLocal
   ```

---

## 2. Publish to Maven Central

```bash
./gradlew \
  :kgooglemaps-location:publishToMavenCentral \
  :kgooglemaps:publishToMavenCentral \
  --no-configuration-cache
```

## 3. Verify Indexing on klibs.io

- `https://klibs.io/package/io.github.john-safwat/kgooglemaps-location/0.1.0/status`
- `https://klibs.io/package/io.github.john-safwat/kgooglemaps/0.1.0/status`
