package no.nordicsemi.android.nrfmesh.feature.proxy

import no.nordicsemi.kotlin.mesh.core.model.AllNodes
import no.nordicsemi.kotlin.mesh.core.model.ProxyFilterAddress
import no.nordicsemi.kotlin.mesh.core.model.UnicastAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The proxy filter is listed only while the app is connected to the proxy that holds it. */
class ProxyFilterAddressesTest {

    private val addresses: List<ProxyFilterAddress> = listOf(UnicastAddress(0x0001u), AllNodes)

    @Test
    fun addressesAreListedWhenConnected() {
        assertEquals(addresses, visibleFilterAddresses(isConnected = true, addresses = addresses))
    }

    @Test
    fun nothingIsListedWhenDisconnected() {
        assertTrue(visibleFilterAddresses(isConnected = false, addresses = addresses).isEmpty())
    }
}
