package no.nordicsemi.android.nrfmesh.core.data.preset

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import no.nordicsemi.kotlin.mesh.core.model.GroupAddress
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork

/**
 * The presets that come with the app, based on the nRF Connect SDK Light and Light switch samples.
 *
 * They are made when they are asked for, so the group they use is the first address of the group
 * range of the provisioner, so they are inside it. [FALLBACK_GROUP] is used when the provisioner
 * has no group range. Both use Network Key 0 and Application Key 1, as the samples do.
 */
internal object DefaultPresets {

    const val LIGHT = "Mesh Light"
    const val CONTROL = "Mesh Control"

    /** Group used when the provisioner has no group range, which is the first address of the groups. */
    const val FALLBACK_GROUP = 0xC000

    private const val APPLICATION_KEY_INDEX = 1
    private const val GENERIC_ON_OFF_SERVER = "1000"
    private const val GENERIC_ON_OFF_CLIENT = "1001"
    private const val ELEMENTS = 4

    /** The group the presets use in the [network]: the first address of the group range of the provisioner. */
    fun groupOf(network: MeshNetwork?): GroupAddress = network?.localProvisioner
        ?.allocatedGroupRanges?.firstOrNull()
        ?.let { GroupAddress(address = it.low.toInt()) }
        ?: GroupAddress(address = FALLBACK_GROUP)

    /** The presets, which use the given [group]. */
    fun create(group: GroupAddress): List<NodePreset> = listOf(LIGHT, CONTROL).map { name ->
        NodePreset(
            id = "${NodePresetStore.DEFAULT_PREFIX}$name",
            node = NodeConfiguration.decode(json(name = name, group = group)),
            isDefault = true
        )
    }

    /**
     * The JSON of the preset with the given [name], which is [LIGHT] or [CONTROL]. Every element of
     * the light has a Generic OnOff Server that subscribes to the [group]. Every element of the
     * control has a Generic OnOff Client that publishes to it.
     */
    fun json(name: String, group: GroupAddress): String {
        val address = group.address.toHexString(format = HexFormat.UpperCase)
        val light = name == LIGHT
        val node = buildJsonObject {
            put("UUID", if (light) "6F1F0C6A-5A3B-4E0B-9C57-1E0A5D3B7A01" else "6F1F0C6A-5A3B-4E0B-9C57-1E0A5D3B7A02")
            put("name", name)
            put("unicastAddress", "0001")
            put("security", "secure")
            put("cid", "0059")
            put("pid", "0000")
            put("vid", "0000")
            put("crpl", "0020")
            putJsonObject("features") {
                put("relay", 2)
                put("proxy", 2)
                put("friend", 2)
                put("lowPower", 2)
            }
            put("configComplete", true)
            putJsonArray("netKeys") { add(buildJsonObject { put("index", 0); put("updated", false) }) }
            putJsonArray("appKeys") {
                add(buildJsonObject { put("index", APPLICATION_KEY_INDEX); put("updated", false) })
            }
            put("elements", JsonArray((0 until ELEMENTS).map { index ->
                element(index = index, light = light, address = address)
            }))
            put("excluded", false)
        }
        return node.toString()
    }

    private fun element(index: Int, light: Boolean, address: String): JsonElement = buildJsonObject {
        put("index", index)
        put("location", "0000")
        // The first element also has the models every node has, which are not configured.
        put("models", JsonArray(buildList {
            if (index == 0) {
                add(model(id = "0000"))
                add(model(id = "0002"))
            }
            add(if (light) lightModel(address) else controlModel(address))
        }))
    }

    private fun model(id: String): JsonObject = buildJsonObject {
        put("modelId", id)
        putJsonArray("bind") { }
        putJsonArray("subscribe") { }
    }

    private fun lightModel(address: String): JsonObject = buildJsonObject {
        put("modelId", GENERIC_ON_OFF_SERVER)
        putJsonArray("bind") { add(JsonPrimitive(APPLICATION_KEY_INDEX)) }
        putJsonArray("subscribe") { add(JsonPrimitive(address)) }
    }

    private fun controlModel(address: String): JsonObject = buildJsonObject {
        put("modelId", GENERIC_ON_OFF_CLIENT)
        putJsonObject("publish") {
            put("address", address)
            put("index", APPLICATION_KEY_INDEX)
            put("ttl", 7)
            putJsonObject("period") {
                put("numberOfSteps", 0)
                put("resolution", 100)
            }
            putJsonObject("retransmit") {
                put("count", 0)
                put("interval", 50)
            }
            put("credentials", 0)
        }
        putJsonArray("bind") { add(JsonPrimitive(APPLICATION_KEY_INDEX)) }
        putJsonArray("subscribe") { }
    }
}
