package com.tumbil.app

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import com.tumbil.app.ui.AppLockGate
import com.tumbil.app.ui.onboarding.OnboardingScreen
import com.tumbil.app.ui.TumbilApp
import com.tumbil.app.ui.theme.TumbilTheme
import com.tumbil.core.model.Money
import com.tumbil.core.rules.DeepLinkRules
import com.tumbil.core.rules.MarketplaceRules

/** The single activity hosting the Compose application. */
class MainActivity : FragmentActivity() {

    private val container: AppContainer
        get() = (application as TumbilApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        container.deviceSettings.refresh()
        handleShare(intent)
        handleDeepLink(intent)
        setContent {
            val lockEnabled by container.deviceSettings.appLockEnabled.collectAsState()
            val blockShots by container.deviceSettings.blockScreenshots.collectAsState()
            LaunchedEffect(blockShots) {
                if (blockShots) {
                    window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
            val relockKey by container.deviceSettings.relockKey.collectAsState()
            val onboardingSeen by container.deviceSettings.onboardingSeen.collectAsState()
            TumbilTheme {
                AppLockGate(
                    activity = this@MainActivity,
                    enabled = lockEnabled,
                    relockKey = relockKey,
                ) {
                    if (onboardingSeen) {
                        TumbilApp(container)
                    } else {
                        OnboardingScreen(container)
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        container.deviceSettings.maybeRelock(container.clock.now())
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShare(intent)
        handleDeepLink(intent)
    }

    /** Opens a `tumbil://` record link and consumes it. */
    private fun handleDeepLink(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data?.toString() ?: return
        val link = DeepLinkRules.parse(uri) ?: return
        container.deepLinkIntent.open(link)
        intent.data = null
    }

    override fun onStop() {
        container.deviceSettings.recordBackground(container.clock.now())
        container.flush()
        super.onStop()
    }

    /**
     * Turns a shared Marketplace listing into stock.
     *
     * The share itself is the user's action, so this creates the draft
     * directly and consumes the intent so a rotation cannot repeat it.
     */
    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val listing = MarketplaceRules.listingFromSharedText(text) ?: return
        val item = container.stock.add(
            name = listing.title,
            purchaseCost = Money.ZERO,
            category = MarketplaceRules.categoryFromTitle(listing.title),
            salePrice = listing.price,
            sourceListingUrl = listing.url,
        )
        Toast.makeText(this, "Imported ${item.name}", Toast.LENGTH_SHORT).show()
        intent.action = null
        intent.removeExtra(Intent.EXTRA_TEXT)
    }
}
