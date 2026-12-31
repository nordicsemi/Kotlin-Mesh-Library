package no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration

import no.nordicsemi.kotlin.mesh.core.messages.ConfigMessageStatus
import no.nordicsemi.kotlin.mesh.core.model.UnicastAddress
import no.nordicsemi.kotlin.mesh.core.model.VendorModelId
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ConfigVendorModelSubscriptionMessagesTest {

    private val elementAddress = UnicastAddress(address = 0x0102u)
    private val modelId = VendorModelId(companyIdentifier = 0x0059u, modelIdentifier = 0x1234u)

    @Test
    fun testGetContainsTheCompanyIdentifier() {
        val message = ConfigVendorModelSubscriptionGet(
            elementAddress = elementAddress,
            modelId = modelId
        )

        assertContentEquals(
            byteArrayOf(0x02, 0x01, 0x59, 0x00, 0x34, 0x12),
            message.parameters
        )
        val parsed = assertNotNull(ConfigVendorModelSubscriptionGet.init(message.parameters))
        assertEquals(elementAddress, parsed.elementAddress)
        assertEquals(modelId, parsed.modelId)
    }

    @Test
    fun testGetIsAnsweredWithTheVendorModelList() {
        val message = ConfigVendorModelSubscriptionGet(
            elementAddress = elementAddress,
            modelId = modelId
        )

        assertEquals(ConfigVendorModelSubscriptionList.opCode, message.responseOpCode)
    }

    @Test
    fun testListContainsTheCompanyIdentifier() {
        val message = ConfigVendorModelSubscriptionList(
            status = ConfigMessageStatus.SUCCESS,
            elementAddress = elementAddress,
            modelId = modelId,
            addresses = listOf(0xC001u.toUShort())
        )

        assertContentEquals(
            byteArrayOf(0x00, 0x02, 0x01, 0x59, 0x00, 0x34, 0x12, 0x01, 0xC0.toByte()),
            message.parameters
        )
        val parsed = assertNotNull(ConfigVendorModelSubscriptionList.init(message.parameters))
        assertEquals(modelId, parsed.modelId)
        assertEquals(listOf(0xC001u.toUShort()), parsed.addresses)
    }
}
