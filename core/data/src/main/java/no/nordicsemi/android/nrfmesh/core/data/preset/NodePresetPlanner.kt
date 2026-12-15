package no.nordicsemi.android.nrfmesh.core.data.preset

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Settings
import no.nordicsemi.android.nrfmesh.core.data.configurator.ConfigTask
import no.nordicsemi.android.nrfmesh.core.data.configurator.MeshTask
import no.nordicsemi.android.nrfmesh.core.data.configurator.NodeKeyTaskBuilder
import no.nordicsemi.android.nrfmesh.core.data.configurator.TaskStatus
import no.nordicsemi.android.nrfmesh.core.data.configurator.bindTasks
import no.nordicsemi.android.nrfmesh.core.data.configurator.describe
import no.nordicsemi.android.nrfmesh.core.data.configurator.publishTasks
import no.nordicsemi.android.nrfmesh.core.data.configurator.subscribeTasks
import no.nordicsemi.android.nrfmesh.core.data.name
import no.nordicsemi.kotlin.mesh.core.messages.AcknowledgedConfigMessage
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigBeaconSet
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigDefaultTtlSet
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigFriendSet
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigGattProxySet
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigHeartbeatPublicationSet
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigHeartbeatSubscriptionSet
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigNetKeyAdd
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigNetworkTransmitSet
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigRelaySet
import no.nordicsemi.kotlin.mesh.core.model.ApplicationKey
import no.nordicsemi.kotlin.mesh.core.model.FeatureState
import no.nordicsemi.kotlin.mesh.core.model.AllNodes
import no.nordicsemi.kotlin.mesh.core.model.FixedGroupAddress
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import no.nordicsemi.kotlin.mesh.core.model.ModelId
import no.nordicsemi.kotlin.mesh.core.model.SigModelId
import no.nordicsemi.kotlin.mesh.core.model.UnassignedAddress
import no.nordicsemi.kotlin.mesh.core.model.NodeKey
import no.nordicsemi.kotlin.mesh.core.model.Publish
import no.nordicsemi.kotlin.mesh.core.model.Group
import no.nordicsemi.kotlin.mesh.core.model.GroupAddress
import no.nordicsemi.kotlin.mesh.core.model.HasAddress
import no.nordicsemi.kotlin.mesh.core.model.HeartbeatPublication
import no.nordicsemi.kotlin.mesh.core.model.MeshAddress
import no.nordicsemi.kotlin.mesh.core.model.Model
import no.nordicsemi.kotlin.mesh.core.model.Node
import no.nordicsemi.kotlin.mesh.core.model.PublicationAddress
import no.nordicsemi.kotlin.mesh.core.model.SubscriptionAddress
import no.nordicsemi.kotlin.mesh.core.model.VirtualAddress

/** What a [PresetWarning] is about. */
enum class PresetWarningSubject { Element, Model, ApplicationKey, NetworkKey, Group }

/**
 * A part of a preset that cannot be applied to a node.
 *
 * @property subject  What the warning is about.
 * @property message  Description of the problem.
 */
data class PresetWarning(val subject: PresetWarningSubject, val message: String)

/**
 * The result of planning how to apply a [NodePreset] to a node.
 *
 * @property tasks          Tasks to execute, in order.
 * @property createdGroups  Groups that don't exist in the network and have to be created before the
 *                          tasks are executed, see [createGroups]. The network must be saved after.
 * @property warnings       Parts of the preset that cannot be applied to the node, for example a key
 *                          that does not exist in the network or a model the node does not have.
 */
data class NodePresetPlan(
    val tasks: List<MeshTask>,
    val createdGroups: List<Group>,
    val warnings: List<PresetWarning>,
)

/**
 * Plans how to apply this preset to the [node].
 *
 * Keys are matched by index, elements by their position and models by their identifiers. What the
 * node already has is not sent again. Groups that don't exist in the network of the node are to be
 * created with the address of the preset, which is also their name, even when the address is not
 * in the group range of the provisioner. Publications are applied as they are, including the ones to
 * a unicast address.
 *
 * Planning changes nothing, the groups are added to the network by [createGroups]. The Application
 * Keys that don't exist in the network are not planned for, so [createApplicationKeys] is to be
 * called first.
 */
fun NodePreset.plan(node: Node): NodePresetPlan {
    val network = requireNotNull(node.network) { "The node does not belong to a network" }
    val source = this.node
    val warnings = mutableListOf<PresetWarning>()
    val keyBuilder = NodeKeyTaskBuilder(node = node)

    fun appKey(index: Int): ApplicationKey? =
        network.applicationKeys.firstOrNull { it.index.toInt() == index }.also {
            if (it == null) warnings += PresetWarning(
                PresetWarningSubject.ApplicationKey,
                "Application Key $index does not exist in the network"
            )
        }

    // Groups and virtual groups. The ones that don't exist are created by createGroups.
    val createdGroups = mutableListOf<Group>()
    val placedGroups = buildList {
        groups(network = network).groups.forEach { placed ->
            val group = network.groups.firstOrNull { it.address == placed.address }
                ?: Group(_name = placed.address.toPresetAddress(), address = placed.address)
                    .also { createdGroups += it }
            add(placed.address to group)
        }
        source.elements.flatMap { it.models }
            .flatMap { model ->
                model.subscribe + listOfNotNull(model.publish?.takeUnless { it.isCanceled }?.address)
            }
            .filterIsInstance<VirtualAddress>().distinct().forEach { address ->
                network.groups.firstOrNull { it.address == address }?.let { add(address to it) }
            }
    }
    fun groupOf(address: HasAddress): Group? = placedGroups.firstOrNull { it.first == address }?.second

    val tasks = mutableListOf<MeshTask>()
    // Subscriptions of the plan, so the models related to a model that is subscribed are not
    // subscribed again.
    val subscribed = mutableListOf<Pair<Model, HasAddress>>()

    // Keys known to the node. Network Keys without an Application Key are added on their own.
    val netKeyIndexes = source.netKeys.map { it.index.toInt() }
    val appKeyIndexes = source.appKeys.map { it.index.toInt() }
    val netKeys = network.networkKeys.filter { key ->
        key.index.toInt() in netKeyIndexes && !node.knows(key) &&
                appKeyIndexes.none { app -> appKey(app)?.boundNetworkKey?.index == key.index }
    }
    netKeys.forEach {
        tasks += ConfigTask(
            icon = Icons.Outlined.Settings,
            label = "Add ${it.name} to ${node.name}",
            message = ConfigNetKeyAdd(key = it),
            target = node
        )
    }
    netKeyIndexes.filter { index -> network.networkKeys.none { it.index.toInt() == index } }
        .forEach {
            warnings += PresetWarning(
                PresetWarningSubject.NetworkKey,
                "Network Key $it does not exist in the network"
            )
        }
    tasks += keyBuilder.tasksFor(keys = appKeyIndexes.mapNotNull(::appKey))

    tasks += source.settingsTasks(node = node)
    tasks += source.heartbeatTasks(node = node, network = network, knownKeys = netKeyIndexes, warnings = warnings)

    source.elements.forEachIndexed { index, element ->
        val target = node.elements.getOrNull(index)
        if (target == null) {
            if (element.models.any { it.bind.isNotEmpty() || it.subscribe.isNotEmpty() || it.publish != null }) {
                warnings += PresetWarning(PresetWarningSubject.Element, "The node has no element ${index + 1}")
            }
            return@forEachIndexed
        }
        element.models.forEach modelLoop@{ preset ->
            if (preset.bind.isEmpty() && preset.subscribe.none { it !is AllNodes } &&
                preset.publish?.isCanceled != false
            ) return@modelLoop
            val model = target.models.firstOrNull { it.modelId.toHex() == preset.modelId.toHex() }
            if (model == null) {
                warnings += PresetWarning(
                    PresetWarningSubject.Model,
                    "Element $index has no model ${preset.modelId.toHex()}"
                )
                return@modelLoop
            }
            tasks += model.tasks(
                node = node,
                preset = preset,
                keyBuilder = keyBuilder,
                appKey = ::appKey,
                groupOf = ::groupOf,
                network = network,
                subscribed = subscribed
            )
        }
    }
    return NodePresetPlan(tasks = tasks, createdGroups = createdGroups, warnings = warnings)
}

private fun Model.tasks(
    node: Node,
    preset: Model,
    keyBuilder: NodeKeyTaskBuilder,
    appKey: (Int) -> ApplicationKey?,
    groupOf: (HasAddress) -> Group?,
    network: MeshNetwork,
    subscribed: MutableList<Pair<Model, HasAddress>>,
): List<MeshTask> = buildList {
    val publish = preset.publish?.takeUnless { it.isCanceled }
    val publishKey = publish?.let { appKey(it.index.toInt()) }
        ?.takeIf { supportsModelPublication && this@tasks.publish != publish }
    if (supportsApplicationKeyBinding) {
        // Setting the publication binds its key to the model, so it is not bound twice.
        val keys = preset.bind.mapNotNull { appKey(it.toInt()) }.filter { it != publishKey }
        addAll(bindTasks(node = node, keys = keys, models = listOf(this@tasks), keyTaskBuilder = keyBuilder))
    }
    if (supportsModelSubscription) {
        // Models on the primary element are always subscribed to All Nodes.
        val addresses = preset.subscribe.filterNot { it is AllNodes }
        addresses.forEach { address ->
            val group = groupOf(address)
            val fixed = (address as? FixedGroupAddress)?.takeIf { it is SubscriptionAddress }
            if (group == null && fixed == null) return@forEach
            val tasks = subscribeTasks(
                node = node,
                groups = listOfNotNull(group),
                fixedGroups = listOfNotNull(fixed),
                models = listOf(this@tasks)
            )
            // Related models share their subscription list, so a model inherits the subscriptions
            // of the ones that are subscribed before it, or are about to be.
            val effective = address as SubscriptionAddress
            val inheritedFrom = relatedModels.firstOrNull { related ->
                related.isSubscribedTo(effective) ||
                        subscribed.any { it.first === related && it.second == effective }
            }
            subscribed += this@tasks to effective
            addAll(
                if (inheritedFrom == null) tasks else {
                    val via = inheritedFrom.name() + (inheritedFrom.parentElement
                        ?.let { " on Element ${it.index + 1}" } ?: "")
                    tasks.map {
                        (it as ConfigTask).copy(
                            status = TaskStatus.AlreadyApplied("Already subscribed via $via"),
                            alreadyApplied = "Already subscribed via $via"
                        )
                    }
                }
            )
        }
    }
    if (publish != null && publishKey != null) {
        val destination = publish.address
        addAll(
            publishTasks(
                node = node,
                key = publishKey,
                destination = destination,
                destinationName = describe(destination, network),
                ttl = publish.ttl,
                period = publish.period,
                credentials = publish.credentials,
                retransmit = publish.retransmit,
                models = listOf(this@tasks),
                keyTaskBuilder = keyBuilder
            )
        )
    }
}

/**
 * Adds the groups of the plan to the [network], so they exist when the tasks are executed. Groups
 * that can't be added are reported by the warnings that are returned. The network must be saved if
 * a group is added.
 */
fun NodePresetPlan.createGroups(network: MeshNetwork): List<PresetWarning> =
    createdGroups.mapNotNull { group ->
        runCatching { network.add(group = group) }.exceptionOrNull()?.let {
            PresetWarning(PresetWarningSubject.Group, "Could not create group ${group.name}")
        }
    }

/**
 * Creates the Application Keys of this preset that don't exist in the [network], with the same key
 * indexes and new random keys, each bound to the first Network Key of the preset that exists in the
 * network, or else to the first one of the network. Call it before [plan], which then finds the
 * keys. The network must be saved if any key is created.
 *
 * @return the keys that were created.
 */
fun NodePreset.createApplicationKeys(network: MeshNetwork): List<ApplicationKey> {
    val boundKey = node.netKeys
        .firstNotNullOfOrNull { nodeKey -> network.networkKeys.firstOrNull { it.index == nodeKey.index } }
        ?: network.networkKeys.firstOrNull()
        ?: return emptyList()
    return node.appKeys
        .filter { nodeKey -> network.applicationKeys.none { it.index == nodeKey.index } }
        .mapNotNull { nodeKey ->
            runCatching {
                network.add(
                    name = "Application Key ${nodeKey.index.toInt() + 1}",
                    index = nodeKey.index,
                    boundNetworkKey = boundKey
                )
            }.getOrNull()
        }
}

/** Hexadecimal address of a group, or the hexadecimal label of a virtual group. */
private fun HasAddress.toPresetAddress(): String = when (this) {
    is VirtualAddress -> uuid.toHexString().uppercase()
    else -> address.toHexString(format = HexFormat.UpperCase)
}

private fun ModelId.toHex(): String = when (this) {
    is SigModelId -> modelIdentifier.toHexString(format = HexFormat.UpperCase)
    else -> id.toHexString(format = HexFormat.UpperCase)
}

/** Tasks that change the settings of the [node] that differ from the ones of this node. */
private fun Node.settingsTasks(node: Node): List<MeshTask> = buildList {
    fun add(label: String, message: AcknowledgedConfigMessage) {
        add(ConfigTask(icon = Icons.Outlined.Settings, label = label, message = message, target = node))
    }
    defaultTTL?.takeIf { it != node.defaultTTL }?.let {
        add("Set default TTL to $it", ConfigDefaultTtlSet(ttl = it))
    }
    secureNetworkBeacon?.takeIf { it != node.secureNetworkBeacon }?.let {
        add("${if (it) "Enable" else "Disable"} Secure Network Beacon", ConfigBeaconSet(enable = it))
    }
    networkTransmit
        ?.takeIf { it.count != node.networkTransmit?.count || it.interval != node.networkTransmit?.interval }
        ?.let {
            add(
                "Set network transmit to ${it.count} x ${it.interval} ms",
                ConfigNetworkTransmitSet(count = it.count, interval = it.interval)
            )
        }
    features.relay?.state?.takeIf { it != FeatureState.Unsupported }?.let { wanted ->
        val current = node.features.relay?.state
        val supported = current != null && current != FeatureState.Unsupported
        val enabled = wanted == FeatureState.Enabled
        val same = current == wanted && (!enabled ||
                relayRetransmit?.let { it.count to it.interval } ==
                node.relayRetransmit?.let { it.count to it.interval })
        if (supported && !same) {
            val retransmit = relayRetransmit ?: node.relayRetransmit
            if (!enabled) add("Disable relay", ConfigRelaySet())
            else if (retransmit != null) add(
                "Enable relay with ${retransmit.count} x ${retransmit.interval} ms",
                ConfigRelaySet(count = retransmit.count, interval = retransmit.interval)
            )
        }
    }
    features.proxy?.state.toEnabled()
        ?.takeIf { node.features.proxy?.state.canChangeTo(it) }?.let {
            add("${if (it) "Enable" else "Disable"} GATT Proxy", ConfigGattProxySet(enable = it))
        }
    features.friend?.state.toEnabled()
        ?.takeIf { node.features.friend?.state.canChangeTo(it) }?.let {
            add("${if (it) "Enable" else "Disable"} Friend", ConfigFriendSet(enable = it))
        }
}

/** True if enabled, false if disabled and null if it is not supported or not known. */
private fun FeatureState?.toEnabled(): Boolean? = when (this) {
    FeatureState.Enabled -> true
    FeatureState.Disabled -> false
    else -> null
}

/** True if the feature is supported and not already in the requested state. */
private fun FeatureState?.canChangeTo(enabled: Boolean) = when (this) {
    null, FeatureState.Unsupported -> false
    FeatureState.Enabled -> !enabled
    FeatureState.Disabled -> enabled
}

/** Period of heartbeat subscriptions set by a preset, which the database does not store. */
private const val HEARTBEAT_SUBSCRIPTION_PERIOD_LOG: UByte = 0x11u

/** Tasks that set the heartbeat publication and subscription of the [node] to the ones of this node. */
private fun Node.heartbeatTasks(
    node: Node,
    network: MeshNetwork,
    knownKeys: List<Int>,
    warnings: MutableList<PresetWarning>,
): List<MeshTask> = buildList {
    heartbeatPublication?.takeIf { it.isEnabled && it != node.heartbeatPublication }?.let { pub ->
        val key = network.networkKeys.firstOrNull { it.index == pub.index }
        when {
            key == null -> warnings += PresetWarning(
                PresetWarningSubject.NetworkKey,
                "Network Key ${pub.index} of the heartbeat publication does not exist in the network"
            )

            !node.knows(key) && pub.index.toInt() !in knownKeys -> warnings += PresetWarning(
                PresetWarningSubject.NetworkKey,
                "The node does not know Network Key ${pub.index} of the heartbeat publication"
            )

            else -> add(
                ConfigTask(
                    icon = Icons.Outlined.MonitorHeart,
                    label = "Set heartbeat publication to 0x${
                        pub.address.address.toHexString(format = HexFormat.UpperCase)
                    }",
                    message = ConfigHeartbeatPublicationSet(
                        networkKeyIndex = pub.index,
                        destination = pub.address,
                        // Publish indefinitely, if it is periodic.
                        countLog = if (pub.periodLog > 0u) 0xFFu else 0u,
                        periodLog = pub.periodLog,
                        ttl = pub.ttl,
                        features = pub.features
                    ),
                    target = node
                )
            )
        }
    }
    heartbeatSubscription?.takeIf { sub ->
        sub.source !is UnassignedAddress && sub.destination !is UnassignedAddress &&
                (sub.source != node.heartbeatSubscription?.source ||
                        sub.destination != node.heartbeatSubscription?.destination)
    }?.let { sub ->
        add(
            ConfigTask(
                icon = Icons.Outlined.MonitorHeart,
                label = "Subscribe to heartbeats from 0x${
                    sub.source.address.toHexString(format = HexFormat.UpperCase)
                } to 0x${sub.destination.address.toHexString(format = HexFormat.UpperCase)}",
                message = ConfigHeartbeatSubscriptionSet(
                    source = sub.source,
                    destination = sub.destination,
                    periodLog = HEARTBEAT_SUBSCRIPTION_PERIOD_LOG
                ),
                target = node
            )
        )
    }
}
