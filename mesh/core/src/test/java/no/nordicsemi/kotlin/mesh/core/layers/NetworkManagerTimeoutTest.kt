package no.nordicsemi.kotlin.mesh.core.layers

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import no.nordicsemi.kotlin.mesh.core.MeshNetworkManager
import no.nordicsemi.kotlin.mesh.core.SecurePropertiesStorage
import no.nordicsemi.kotlin.mesh.core.Storage
import no.nordicsemi.kotlin.mesh.core.layers.access.Timeout
import no.nordicsemi.kotlin.mesh.core.messages.health.HealthAttentionStatus
import no.nordicsemi.kotlin.mesh.core.model.IvIndex
import no.nordicsemi.kotlin.mesh.core.model.UnicastAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid

/**
 * Waiting for the response of an acknowledged message.
 *
 * A response that does not arrive in time is reported as a [Timeout], like iOS does, and not as a
 * cancellation, which would be mistaken for the caller being cancelled.
 */
class NetworkManagerTimeoutTest {

    private val source = UnicastAddress(0x0002u)
    private val opCode = HealthAttentionStatus.Initializer.opCode

    private suspend fun networkManager(): NetworkManager {
        val manager = MeshNetworkManager(
            storage = NoStorage,
            secureProperties = NoSecureProperties,
            ioDispatcher = Dispatchers.Unconfined
        )
        manager.create()
        return assertNotNull(manager.networkManager)
    }

    @Test
    fun testMissingResponseIsReportedAsTimeout() = runBlocking {
        val networkManager = networkManager()

        assertFailsWith<Timeout> {
            networkManager.awaitMeshMessageResponse(
                destination = source,
                responseOpcode = opCode,
                timeout = 50.milliseconds,
                send = {}
            )
        }
        Unit
    }

    @Test
    fun testTimeoutIsNotACancellation() = runBlocking {
        val networkManager = networkManager()

        val error = runCatching {
            networkManager.awaitMeshMessageResponse(
                destination = source,
                responseOpcode = opCode,
                timeout = 50.milliseconds,
                send = {}
            )
        }.exceptionOrNull()

        assertIs<Timeout>(error)
        assert(error !is CancellationException)
    }

    @Test
    fun testResponseFromAnotherNodeIsIgnoredAndTimesOut() = runBlocking {
        val networkManager = networkManager()

        assertFailsWith<Timeout> {
            networkManager.awaitMeshMessageResponse(
                destination = source,
                responseOpcode = opCode,
                timeout = 50.milliseconds,
                send = {
                    networkManager._incomingMeshMessages.emit(
                        ReceivedMessage(
                            source = UnicastAddress(0x0003u),
                            destination = UnicastAddress(0x0001u),
                            message = HealthAttentionStatus(attentionTimer = 5u)
                        )
                    )
                }
            )
        }
        Unit
    }

    @Test
    fun testResponseIsReturnedBeforeTheTimeout() = runBlocking {
        val networkManager = networkManager()

        val response = networkManager.awaitMeshMessageResponse(
            destination = source,
            responseOpcode = opCode,
            timeout = 5.seconds,
            send = {
                networkManager._incomingMeshMessages.emit(
                    ReceivedMessage(
                        source = source,
                        destination = UnicastAddress(0x0001u),
                        message = HealthAttentionStatus(attentionTimer = 5u)
                    )
                )
            }
        )

        val status = assertIs<HealthAttentionStatus>(assertNotNull(response).message)
        assertEquals(expected = 5u, actual = status.attentionTimer)
    }

    @Test
    fun testCancellingTheCallerIsStillACancellation() = runBlocking {
        val networkManager = networkManager()
        val sent = CompletableDeferred<Unit>()

        val request = async {
            networkManager.awaitMeshMessageResponse(
                destination = source,
                responseOpcode = opCode,
                timeout = 30.seconds,
                send = { sent.complete(Unit) }
            )
        }
        sent.await()
        request.cancelAndJoin()

        assert(request.isCancelled)
        assertNull(request.getCompletionExceptionOrNull() as? Timeout)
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
