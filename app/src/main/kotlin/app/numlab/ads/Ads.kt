package app.numlab.ads

import android.app.Activity
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/** Gathers ad consent, then starts the AdMob SDK. No ad is requested until [ready] is true. */
object Ads {
    private val initStarted = AtomicBoolean(false)
    private val consentRequested = AtomicBoolean(false)
    @Volatile private var current = WeakReference<Activity>(null)
    private val _ready = MutableStateFlow(false)
    private val _privacyOptionsRequired = MutableStateFlow(false)

    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    /** True when the user must be able to reopen the consent form from Settings. */
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    /**
     * Call from every `onCreate`. The consent update runs once per process, not on every rotation (#27), and
     * the form is shown on the newest live Activity rather than one that may already be destroyed.
     */
    fun start(activity: Activity) {
        current = WeakReference(activity)
        val info = UserMessagingPlatform.getConsentInformation(activity)
        // Consent stored by an earlier session lets ads start without waiting for the update below.
        refresh(activity, info)
        if (!consentRequested.compareAndSet(false, true)) return
        info.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                val live = current.get()?.takeUnless { it.isFinishing || it.isDestroyed }
                if (live == null) {
                    consentRequested.set(false) // ask again on the next onCreate
                } else {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(live) { formError ->
                        // Form failed or its Activity went away (e.g. rotated while open): ask again next time.
                        if (formError != null || live.isDestroyed) consentRequested.set(false)
                        refresh(live, info)
                    }
                }
            },
            {
                consentRequested.set(false) // e.g. offline: retry on the next onCreate instead of never
                refresh(activity, info)
            },
        )
    }

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            refresh(activity, UserMessagingPlatform.getConsentInformation(activity))
        }
    }

    private fun refresh(activity: Activity, info: ConsentInformation) {
        _privacyOptionsRequired.value =
            info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (info.canRequestAds() && initStarted.compareAndSet(false, true)) {
            val app = activity.applicationContext
            // Initialization does disk work, so keep it off the main thread and away from cold start.
            thread(name = "admob-init") { MobileAds.initialize(app) { _ready.value = true } }
        }
    }
}
