package no.nordicsemi.android.nrfmesh.core.data.configurator

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.DeviceHub
import androidx.compose.material.icons.outlined.GroupWork
import androidx.compose.material.icons.outlined.Publish
import no.nordicsemi.android.nrfmesh.core.common.name as fixedGroupName
import no.nordicsemi.android.nrfmesh.core.data.name
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigCompositionDataGet
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigModelAppBind
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigModelPublicationSet
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigModelPublicationVirtualAddressSet
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigModelSubscriptionAdd
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigModelSubscriptionVirtualAddressAdd
import no.nordicsemi.kotlin.mesh.core.model.ApplicationKey
import no.nordicsemi.kotlin.mesh.core.model.Credentials
import no.nordicsemi.kotlin.mesh.core.model.FixedGroupAddress
import no.nordicsemi.kotlin.mesh.core.model.Group
import no.nordicsemi.kotlin.mesh.core.model.MasterSecurity
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import no.nordicsemi.kotlin.mesh.core.model.Model
import no.nordicsemi.kotlin.mesh.core.model.Node
import no.nordicsemi.kotlin.mesh.core.model.PublicationAddress
import no.nordicsemi.kotlin.mesh.core.model.Publish
import no.nordicsemi.kotlin.mesh.core.model.PublishPeriod
import no.nordicsemi.kotlin.mesh.core.model.Retransmit
import no.nordicsemi.kotlin.mesh.core.model.SubscriptionAddress
import no.nordicsemi.kotlin.mesh.core.model.UnicastAddress
import no.nordicsemi.kotlin.mesh.core.model.VirtualAddress

/**
 * Builds the tasks required to send the given keys to the [node], if it does not know them yet.
 *
 * The bound Network Key is sent before the Application Key.
 */
private fun keyTasks(
    node: Node,
    keys: List<ApplicationKey>,
    keyTaskBuilder: NodeKeyTaskBuilder,
): List<MeshTask> = keyTaskBuilder.tasksFor(keys = keys)

/** Binds each of the [keys] to each of the [models] of the [node]. */
fun bindTasks(
    node: Node,
    keys: List<ApplicationKey>,
    models: List<Model>,
    keyTaskBuilder: NodeKeyTaskBuilder = NodeKeyTaskBuilder(node = node),
): List<MeshTask> =
    keyTasks(node = node, keys = keys, keyTaskBuilder = keyTaskBuilder) + models.flatMap { model ->
        // A key the node does not know cannot be bound on it, whatever the local database says,
        // e.g. after importing a network.
        keys.filter { !node.knows(it) || !it.isBoundTo(model) }.map { key ->
            ConfigTask(
                icon = Icons.Outlined.AddLink,
                label = "Bind ${key.name} to ${model.name()}",
                message = ConfigModelAppBind(model = model, applicationKey = key),
                target = node
            )
        }
    }

/** Subscribes each of the [models] of the [node] to each of the [groups]. */
fun subscribeTasks(
    node: Node,
    groups: List<Group>,
    fixedGroups: List<FixedGroupAddress> = emptyList(),
    models: List<Model>,
): List<MeshTask> = models.flatMap { model ->
        fixedGroups.filterNot { model.isSubscribedTo(it as SubscriptionAddress) }.map { address ->
            ConfigTask(
                icon = Icons.Outlined.GroupWork,
                label = "Subscribe ${model.name()} to ${address.fixedGroupName()}",
                message = ConfigModelSubscriptionAdd(
                    address = address as SubscriptionAddress,
                    model = model
                ),
                target = node
            )
        } + groups.filterNot { model.isSubscribedTo(it) }.map { group ->
            ConfigTask(
                icon = Icons.Outlined.GroupWork,
                label = "Subscribe ${model.name()} to ${group.name}",
                // Groups with a virtual label require the virtual address variant of the message.
                message = when (group.address) {
                    is VirtualAddress -> ConfigModelSubscriptionVirtualAddressAdd(
                        group = group,
                        model = model
                    )

                    else -> ConfigModelSubscriptionAdd(group = group, model = model)
                },
                target = node
            )
        }
    }

/**
 * Sets the publication of each of the [models] of the [node] to the [destination] using the [key].
 * The key is sent and bound to the models if required. Pass the same [keyTaskBuilder] to every call
 * that builds tasks for the same node to avoid sending a key more than once.
 */
fun publishTasks(
    node: Node,
    key: ApplicationKey,
    destination: PublicationAddress,
    destinationName: String,
    ttl: UByte = DEFAULT_PUBLISH_TTL,
    period: PublishPeriod = PublishPeriod.disabled,
    credentials: Credentials = MasterSecurity,
    retransmit: Retransmit = Retransmit.disabled,
    models: List<Model>,
    keyTaskBuilder: NodeKeyTaskBuilder = NodeKeyTaskBuilder(node = node),
): List<MeshTask> = bindTasks(
    node = node,
    keys = listOf(key),
    models = models,
    keyTaskBuilder = keyTaskBuilder
) +
        models.map { model ->
            ConfigTask(
                icon = Icons.Outlined.Publish,
                label = "Publish ${model.name()} to $destinationName",
                message = Publish(
                    address = destination,
                    index = key.index,
                    ttl = ttl,
                    period = period,
                    credentials = credentials,
                    retransmit = retransmit
                ).let { publish ->
                    when (publish.address) {
                        is VirtualAddress ->
                            ConfigModelPublicationVirtualAddressSet(publish = publish, model = model)

                        else -> ConfigModelPublicationSet(publish = publish, model = model)
                    }
                },
                target = node
            )
        }

/** A readable name of the publication [address], as known in the [network]. */
fun describe(address: PublicationAddress, network: MeshNetwork?): String = when (address) {
    is UnicastAddress -> network?.node(address = address.address)?.name
    is FixedGroupAddress -> address.fixedGroupName()
    else -> network?.groups?.firstOrNull { it.address == address }?.name
} ?: address.toHexString()

/** TTL 255 makes the node use its Default TTL. */
private const val DEFAULT_PUBLISH_TTL: UByte = 0xFFu

/**
 * The task that reads the composition data of the [node], which tells its elements and models. A
 * node whose composition data has not been received has no elements.
 */
fun compositionDataTask(node: Node) = ConfigTask(
    icon = Icons.Outlined.DeviceHub,
    label = "Reading composition data",
    message = ConfigCompositionDataGet(page = 0x00u),
    target = node
)
