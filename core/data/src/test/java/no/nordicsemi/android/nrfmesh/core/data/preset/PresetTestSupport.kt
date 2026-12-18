package no.nordicsemi.android.nrfmesh.core.data.preset

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import no.nordicsemi.kotlin.mesh.core.MeshNetworkManager
import no.nordicsemi.kotlin.mesh.core.SecurePropertiesStorage
import no.nordicsemi.kotlin.mesh.core.Storage
import no.nordicsemi.kotlin.mesh.core.model.IvIndex
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import no.nordicsemi.kotlin.mesh.core.model.UnicastAddress
import kotlin.uuid.Uuid

/** A manager with the network of the test fixture, which has no bearer to send anything. */
internal fun testManager(): MeshNetworkManager = runBlocking {
    MeshNetworkManager(
        storage = NoStorage,
        secureProperties = NoSecureProperties,
        ioDispatcher = Dispatchers.Unconfined
    ).also {
        val _ = it.import(
            checkNotNull(NoStorage.javaClass.classLoader?.getResourceAsStream("cdb_json.json")).readBytes()
        )
    }
}

/** The network of the test fixture. */
internal fun testNetwork(): MeshNetwork = checkNotNull(testManager().network)

internal object NoStorage : Storage {
    override suspend fun load() = ByteArray(0)
    override suspend fun save(network: ByteArray) = Unit
}

internal object NoSecureProperties : SecurePropertiesStorage {
    override suspend fun ivIndex(uuid: Uuid): IvIndex = TODO()
    override suspend fun storeIvIndex(uuid: Uuid, ivIndex: IvIndex) = Unit
    override suspend fun nextSequenceNumber(uuid: Uuid, address: UnicastAddress): UInt = 0u
    override suspend fun storeNextSequenceNumber(uuid: Uuid, address: UnicastAddress, sequenceNumber: UInt) = Unit
    override suspend fun resetSequenceNumber(uuid: Uuid, address: UnicastAddress) = Unit
    override suspend fun lastSeqAuthValue(uuid: Uuid, source: UnicastAddress): ULong? = null
    override fun storeLastSeqAuthValue(uuid: Uuid, source: UnicastAddress, lastSeqAuth: ULong) = Unit
    override suspend fun previousSeqAuthValue(uuid: Uuid, source: UnicastAddress): ULong? = null
    override fun storePreviousSeqAuthValue(uuid: Uuid, source: UnicastAddress, seqAuth: ULong) = Unit
    override suspend fun storeLocalProvisioner(uuid: Uuid, localProvisionerUuid: Uuid) = Unit
    override suspend fun localProvisioner(uuid: Uuid): String? = null
}
