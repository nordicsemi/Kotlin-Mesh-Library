package no.nordicsemi.android.nrfmesh.feature.nodes.node

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeviceHub
import androidx.compose.material.icons.outlined.Timer
import no.nordicsemi.android.nrfmesh.core.data.configurator.ConfigTask
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigCompositionDataGet
import no.nordicsemi.kotlin.mesh.core.messages.foundation.configuration.ConfigDefaultTtlGet
import no.nordicsemi.kotlin.mesh.core.model.Node

/**
 * Returns the tasks that read the data of the node that is still missing, as iOS does: the
 * composition data first, followed by the default TTL.
 *
 * @param node                Node to be read.
 * @param hasCompositionData  True if the composition data of the node was received.
 * @param hasDefaultTtl       True if the default TTL of the node was received.
 * @return the tasks to be executed, empty if the node has both.
 */
internal fun discoveryTasks(
    node: Node,
    hasCompositionData: Boolean = node.isCompositionDataReceived,
    hasDefaultTtl: Boolean = node.defaultTTL != null,
): List<ConfigTask> = buildList {
    if (!hasCompositionData) {
        add(
            ConfigTask(
                icon = Icons.Outlined.DeviceHub,
                label = "Reading composition data",
                message = ConfigCompositionDataGet(page = 0x00u),
                target = node
            )
        )
    }
    if (!hasDefaultTtl) {
        add(
            ConfigTask(
                icon = Icons.Outlined.Timer,
                label = "Reading default TTL",
                message = ConfigDefaultTtlGet(),
                target = node
            )
        )
    }
}
