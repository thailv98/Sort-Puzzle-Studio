package com.sortpuzzle.studio.monetization

import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sortpuzzle.studio.data.Entitlements
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyPairGenerator
import java.security.Signature

@RunWith(AndroidJUnit4::class)
class StoreTest {

    @Test fun `owned products map to entitlements and refunds revoke them`() {
        val config = StoreConfig("premium", "")
        assertEquals(Entitlements(), config.entitlementsFor(emptyList()))
        assertEquals(Entitlements(), config.entitlementsFor(listOf("something_else")))
        assertTrue(config.entitlementsFor(listOf("premium")).premium)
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
