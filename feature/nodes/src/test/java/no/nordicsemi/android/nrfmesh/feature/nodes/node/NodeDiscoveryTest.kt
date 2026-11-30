package no.nordicsemi.android.nrfmesh.feature.nodes.node

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import no.nordicsemi.kotlin.mesh.core.MeshNetworkManager
import no.nordicsemi.kotlin.mesh.core.SecurePropertiesStorage
import no.nordicsemi.kotlin.mesh.core.Storage
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigCompositionDataGet
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigDefaultTtlGet
import no.nordicsemi.kotlin.mesh.core.model.IvIndex
import no.nordicsemi.kotlin.mesh.core.model.Node
import no.nordicsemi.kotlin.mesh.core.model.UnicastAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.uuid.Uuid

class NodeDiscoveryTest {

    private fun node(): Node = runBlocking {
        val manager = MeshNetworkManager(
            storage = NoStorage,
            secureProperties = NoSecureProperties,
            ioDispatcher = Dispatchers.Unconfined
        )
        requireNotNull(manager.create().provisioners.first().node)
    }

    @Test
    fun testNodeWithoutDataReadsCompositionDataThenDefaultTtl() {
        val tasks = discoveryTasks(
            node = node(),
            hasCompositionData = false,
            hasDefaultTtl = false
        )

        assertEquals(2, tasks.size)
        assertTrue(tasks[0].message is ConfigCompositionDataGet)
        assertTrue(tasks[1].message is ConfigDefaultTtlGet)
    }

    @Test
    fun testNodeWithDefaultTtlReadsOnlyCompositionData() {
        val tasks = discoveryTasks(
            node = node(),
            hasCompositionData = false,
            hasDefaultTtl = true
        )

        assertEquals(1, tasks.size)
        assertTrue(tasks.single().message is ConfigCompositionDataGet)
    }

    @Test
    fun testNodeWithCompositionDataReadsOnlyDefaultTtl() {
        val tasks = discoveryTasks(
            node = node(),
            hasCompositionData = true,
            hasDefaultTtl = false
        )

        assertEquals(1, tasks.size)
        assertTrue(tasks.single().message is ConfigDefaultTtlGet)
    }

    @Test
    fun testNodeWithBothReadsNothing() {
        val tasks = discoveryTasks(
            node = node(),
            hasCompositionData = true,
            hasDefaultTtl = true
        )

        assertTrue(tasks.isEmpty())
    }

    @Test
    fun testTasksTargetTheNode() {
        val node = node()

        discoveryTasks(node = node, hasCompositionData = false, hasDefaultTtl = false)
            .forEach { assertEquals(node, it.target) }
    }

    private object NoStorage : Storage {
        override suspend fun load() = ByteArray(0)
        override suspend fun save(network: ByteArray) = Unit
    }

    private object NoSecureProperties : SecurePropertiesStorage {
        override suspend fun ivIndex(uuid: Uuid): IvIndex = IvIndex()
        override suspend fun storeIvIndex(uuid: Uuid, ivIndex: IvIndex) = Unit
        override suspend fun nextSequenceNumber(uuid: Uuid, address: UnicastAddress): UInt = 0u
        override suspend fun storeNextSequenceNumber(
            uuid: Uuid,
            address: UnicastAddress,
            sequenceNumber: UInt,
        ) = Unit

        override suspend fun resetSequenceNumber(uuid: Uuid, address: UnicastAddress) = Unit
        override suspend fun lastSeqAuthValue(uuid: Uuid, source: UnicastAddress): ULong? = null
        override fun storeLastSeqAuthValue(
            uuid: Uuid,
            source: UnicastAddress,
            lastSeqAuth: ULong,
        ) = Unit

        override suspend fun previousSeqAuthValue(uuid: Uuid, source: UnicastAddress): ULong? = null
        override fun storePreviousSeqAuthValue(
            uuid: Uuid,
            source: UnicastAddress,
            seqAuth: ULong,
        ) = Unit

        override suspend fun storeLocalProvisioner(uuid: Uuid, localProvisionerUuid: Uuid) = Unit
        override suspend fun localProvisioner(uuid: Uuid): String? = null
    }
}
