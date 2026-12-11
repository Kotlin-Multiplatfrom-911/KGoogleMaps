package io.github.johnsafwat.kgooglemaps.location

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.lang.ref.WeakReference

/**
 * Leak-free Android host holder for [AndroidLocationProvider].
 *
 * Call [init] in your launcher `Activity.onCreate` (or let `rememberKLocationPermissionController`
 * bind automatically when using `:kgooglemaps` in Compose):
 * ```kotlin
 * override fun onCreate(savedInstanceState: Bundle?) {
 *     super.onCreate(savedInstanceState)
 *     KLocationAndroid.init(this)
 * }
 * ```
 */
public object KLocationAndroid {
    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var activityRef: WeakReference<ComponentActivity>? = null

    /**
     * Attaches the active [ComponentActivity] via a [WeakReference] and automatically clears it
     * when the activity is destroyed.
     */
    public fun init(activity: ComponentActivity) {
        appContext = activity.applicationContext
        activityRef = WeakReference(activity)
        activity.lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_DESTROY && activityRef?.get() === activity) {
                    activityRef = null
                }
            },
        )
    }

    /**
     * Attaches an Android [Context], unwrapping [ContextWrapper] chains to find a hosting
     * [ComponentActivity] if present.
     */
    public fun attachContext(context: Context) {
        appContext = context.applicationContext
        val activity = context.findComponentActivity()
        if (activity != null && activityRef?.get() !== activity) {
            init(activity)
        }
    }

    public fun currentActivity(): ComponentActivity? =
        activityRef?.get()?.takeUnless { it.isFinishing || it.isDestroyed }

    public fun applicationContext(): Context? = appContext ?: currentActivity()?.applicationContext

    internal fun Context.findComponentActivity(): ComponentActivity? {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is ComponentActivity) return current
            current = current.baseContext
        }
        return current as? ComponentActivity
    }
}

/**
 * Convenience extension for [KLocationAndroid.init].
 */
public fun ComponentActivity.initKLocation() {
    KLocationAndroid.init(this)
}
