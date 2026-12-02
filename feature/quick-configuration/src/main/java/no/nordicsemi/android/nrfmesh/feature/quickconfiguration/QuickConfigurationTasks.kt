package no.nordicsemi.android.nrfmesh.feature.quickconfiguration

import no.nordicsemi.android.nrfmesh.core.common.name as fixedGroupName
import no.nordicsemi.android.nrfmesh.core.data.name
import no.nordicsemi.kotlin.mesh.core.model.ApplicationKey
import no.nordicsemi.kotlin.mesh.core.model.FixedGroupAddress
import no.nordicsemi.kotlin.mesh.core.model.Group
import no.nordicsemi.kotlin.mesh.core.model.SubscriptionAddress
import no.nordicsemi.kotlin.mesh.core.model.Model

/** Something that does not have to be configured, as the node already has the configuration. */
internal data class AlreadyConfigured(
    val mode: QuickConfigurationMode,
    val itemName: String,
    val modelName: String,
)

/** The [keys] that are already bound to the [models]. */
internal fun alreadyBound(keys: List<ApplicationKey>, models: List<Model>) =
    models.flatMap { model ->
        keys.filter { it.isBoundTo(model) }.map {
            AlreadyConfigured(QuickConfigurationMode.Bind, itemName = it.name, modelName = model.name())
        }
    }

/** The [groups] that the [models] are already subscribed to. */
internal fun alreadySubscribed(
    groups: List<Group>,
    fixedGroups: List<FixedGroupAddress> = emptyList(),
    models: List<Model>,
) = models.flatMap { model ->
        fixedGroups.filter { model.isSubscribedTo(it as SubscriptionAddress) }.map {
            AlreadyConfigured(
                QuickConfigurationMode.Subscribe,
                itemName = it.fixedGroupName(),
                modelName = model.name()
            )
        } + groups.filter { model.isSubscribedTo(it) }.map {
            AlreadyConfigured(QuickConfigurationMode.Subscribe, itemName = it.name, modelName = model.name())
        }
    }
