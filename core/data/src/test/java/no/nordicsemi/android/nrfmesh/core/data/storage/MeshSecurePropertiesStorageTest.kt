package no.nordicsemi.android.nrfmesh.core.data.storage

import androidx.datastore.core.DataStoreFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import no.nordicsemi.kotlin.mesh.core.model.UnicastAddress
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.uuid.Uuid

/**
 * Tests [MeshSecurePropertiesStorage] against a real Proto DataStore backed by a temporary file.
 */
class MeshSecurePropertiesStorageTest {
    private val directory = File.createTempFile("secure_properties", "").apply {
        delete()
        mkdirs()
    }
    private val storage = MeshSecurePropertiesStorage(
        securePropertiesStore = DataStoreFactory.create(
            serializer = ProtoSecurePropertiesMapSerializer,
            produceFile = { File(directory, "secure_properties.pb") }
        ),
        ioDispatcher = Dispatchers.IO
    )
    private val network = Uuid.parse("11111111-1111-1111-1111-111111111111")
    private val address = UnicastAddress(0x1990u)

    @AfterTest
    fun tearDown() {
        directory.deleteRecursively()
    }

    @Test
    fun testSequenceNumbersIncrease() = runBlocking {
        val numbers = List(5) { storage.nextSequenceNumber(network, address) }
        assertEquals(listOf(0u, 1u, 2u, 3u, 4u), numbers)
    }

    @Test
    fun testConcurrentSequenceNumbersAreUnique() = runBlocking {
        val numbers = List(200) {
            async(Dispatchers.IO) { storage.nextSequenceNumber(network, address) }
        }.awaitAll()
        assertEquals(200, numbers.toSet().size)
        assertEquals(200u, storage.nextSequenceNumber(network, address))
    }

    @Test
    fun testSequenceNumbersAreIndependentPerAddress() = runBlocking {
        val _ = storage.nextSequenceNumber(network, address)
        val _ = storage.nextSequenceNumber(network, address)
        assertEquals(0u, storage.nextSequenceNumber(network, UnicastAddress(0x0002u)))
        assertEquals(2u, storage.nextSequenceNumber(network, address))
    }
}
