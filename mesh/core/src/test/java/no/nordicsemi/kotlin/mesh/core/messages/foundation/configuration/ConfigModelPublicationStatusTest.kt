package no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration

import no.nordicsemi.kotlin.mesh.core.model.GroupAddress
import no.nordicsemi.kotlin.mesh.core.model.MasterSecurity
import no.nordicsemi.kotlin.mesh.core.model.Publish
import no.nordicsemi.kotlin.mesh.core.model.PublishPeriod
import no.nordicsemi.kotlin.mesh.core.model.Retransmit
import no.nordicsemi.kotlin.mesh.core.model.UnicastAddress
import kotlin.test.Test
import kotlin.test.assertEquals

class ConfigModelPublicationStatusTest {

    @Test
    fun testRetransmitCountIsEncodedInTheLowBitsOfThePublishRetransmitOctet() {
        val status = ConfigModelPublicationStatus(
            elementAddress = UnicastAddress(address = 0x0003u),
            modelIdentifier = 0x1100u,
            companyIdentifier = null,
            publish = Publish(
                address = GroupAddress(address = 0xC000u),
                index = 1u,
                ttl = 3u,
                period = PublishPeriod.disabled,
                credentials = MasterSecurity,
                retransmit = Retransmit(count = 0b001u, intervalSteps = 0b00010u)
            )
        )

        // Publish Retransmit: count in bits 0-2, interval steps in bits 3-7.
        assertEquals(0b00010_001.toByte(), status.parameters[9])
    }
}
