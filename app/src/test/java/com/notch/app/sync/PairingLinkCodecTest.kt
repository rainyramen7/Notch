package com.notch.app.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PairingLinkCodecTest {

    @Test
    fun roundTripsWebAppUrlAndSpecialCharPassphrase() {
        val url = "https://script.google.com/macros/s/AKfycbExampleDeploymentId123/exec"
        val secret = "maple-tree 42 & coffee+rain!"

        val link = PairingLinkCodec.encode(url, secret)
        val decoded = PairingLinkCodec.decode(link)

        assertNotNull(decoded)
        assertEquals(url, decoded!!.webAppUrl)
        assertEquals(secret, decoded.secret)
    }

    @Test
    fun rejectsMalformedOrIncompleteLinks() {
        assertNull(PairingLinkCodec.decode("https://example.com"))
        assertNull(PairingLinkCodec.decode("notch://pair?url=https://script.google.com/exec"))
        assertNull(PairingLinkCodec.decode("notch://pair?secret=onlysecret"))
        assertNull(PairingLinkCodec.decode(""))
    }
}
