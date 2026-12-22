package com.sortpuzzle.studio.monetization

import android.app.Activity
import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sortpuzzle.studio.data.Entitlements
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.security.KeyPairGenerator
import java.security.Signature

class InterstitialPolicyTest {
    private fun show(level: Int = 20, wins: Int = 3, since: Long? = null, adFree: Boolean = false) =
        InterstitialPolicy.shouldShow(level, wins, since, adFree)

    @Test fun `shows only after enough wins and time`() {
        assertTrue(show())
        assertFalse(show(wins = 2))
        assertFalse(show(since = 149_999))
        assertTrue(show(since = 150_000))
    }

    @Test fun `beginners and payers see none`() {
        assertFalse(show(level = 5, wins = 10))
        assertFalse(show(adFree = true, wins = 100))
    }
}

@RunWith(AndroidJUnit4::class)
class MonetizationConfigTest {

    @Test fun `ads are off without unit ids`() {
        assertFalse(AdsConfig("", "").enabled)
        assertTrue(AdsConfig("x", "").enabled)
        var result: Boolean? = null
        val activity = Robolectric.buildActivity(Activity::class.java).get()
        DisabledAdsManager.showRewarded(activity) { result = it }
        assertEquals(false, result)
        assertFalse(DisabledAdsManager.rewardedReady.value)
    }

    @Test fun `owned products map to entitlements and refunds revoke them`() {
        val config = StoreConfig("remove_ads", "premium", "")
        assertEquals(Entitlements(), config.entitlementsFor(emptyList()))
        assertTrue(config.entitlementsFor(listOf("remove_ads")).run { adFree && !premium })
        assertTrue(config.entitlementsFor(listOf("premium")).run { adFree && premium })
    }

    @Test fun `purchase signatures are checked`() {
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val key = Base64.encodeToString(pair.public.encoded, Base64.NO_WRAP)
        val data = """{"productId":"premium"}"""
        val signature = Signature.getInstance("SHA1withRSA").run {
            initSign(pair.private); update(data.toByteArray()); Base64.encodeToString(sign(), Base64.NO_WRAP)
        }
        assertTrue(PurchaseVerifier.verify(key, data, signature))
        assertFalse(PurchaseVerifier.verify(key, data.replace("premium", "other"), signature))
        assertFalse(PurchaseVerifier.verify("garbage", data, signature))
        assertFalse(PurchaseVerifier.verify(key, data, "garbage"))
    }
}
