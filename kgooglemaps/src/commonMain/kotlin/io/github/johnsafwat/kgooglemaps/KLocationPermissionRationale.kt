package io.github.johnsafwat.kgooglemaps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.johnsafwat.kgooglemaps.location.LocationPermissionStatus

/**
 * Brand-neutral Material 3 rationale layout usable inside a bottom sheet, card, or screen when
 * location permission or device location services must be enabled.
 */
@Composable
public fun KLocationPermissionRationaleContent(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    status: LocationPermissionStatus? = null,
    title: String = defaultRationaleTitle(status),
    message: String = defaultRationaleMessage(status),
    confirmButtonText: String = "Open Settings",
    dismissButtonText: String = "Cancel",
    headerContent: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        headerContent?.invoke()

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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            ) {
                Text(text = dismissButtonText)
            }
            Spacer(modifier = Modifier.width(0.dp))
            Button(
                onClick = onOpenSettings,
                modifier = Modifier.weight(1f),
            ) {
                Text(text = confirmButtonText)
            }
        }
    }
}

/**
 * Brand-neutral Material 3 dialog explaining why location permission is needed and linking
 * directly to the app's system Settings screen.
 */
@Composable
public fun KLocationPermissionRationaleDialog(
    visible: Boolean,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    status: LocationPermissionStatus? = null,
    title: String = defaultRationaleTitle(status),
    message: String = defaultRationaleMessage(status),
    confirmButtonText: String = "Open Settings",
    dismissButtonText: String = "Cancel",
) {
    if (!visible) return

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = { Text(text = message) },
        confirmButton = {
            Button(onClick = onOpenSettings) {
                Text(text = confirmButtonText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = dismissButtonText)
            }
        },
    )
}

private fun defaultRationaleTitle(status: LocationPermissionStatus?): String = when (status) {
    LocationPermissionStatus.SERVICES_DISABLED -> "Location Services Disabled"
    else -> "Location Permission Required"
}

private fun defaultRationaleMessage(status: LocationPermissionStatus?): String = when (status) {
    LocationPermissionStatus.SERVICES_DISABLED ->
        "Please enable device Location Services (GPS) so we can find your current location on the map."

    else ->
        "We need location permission to find your current position on the map. Please enable it in app settings."
}
