package no.nordicsemi.android.nrfmesh.feature.quickconfiguration

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import no.nordicsemi.kotlin.mesh.core.MeshNetworkManager
import no.nordicsemi.kotlin.mesh.core.model.ApplicationKey
import no.nordicsemi.kotlin.mesh.core.model.MeshNetwork
import no.nordicsemi.kotlin.mesh.core.model.Model
import no.nordicsemi.kotlin.mesh.core.model.Node
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What a node already has is marked, so it cannot be selected again. */
class QuickConfigurationConfiguredTest {

    private val network: MeshNetwork = runBlocking {
        MeshNetworkManager(
            storage = NoStorage,
            secureProperties = NoSecureProperties,
            ioDispatcher = Dispatchers.Unconfined
        ).import(
            checkNotNull(javaClass.classLoader?.getResourceAsStream("cdb_json.json")).readBytes()
        )
    }

    private val node: Node get() = network.nodes.first { it.name == "Bedroom Light" }
    private fun key(index: Int): ApplicationKey =
        network.applicationKeys.first { it.index.toInt() == index }

    private fun binding(selected: Set<ApplicationKey>) = QuickConfigurationUiState(
        nodes = listOf(node),
        applicationKeys = network.applicationKeys,
        mode = QuickConfigurationMode.Bind,
        selectedKeys = selected
    )

    @Test
    fun modelIsConfiguredWhenBoundToAllTheSelectedKeys() {
        val state = binding(selected = setOf(key(0)))
        state.models.forEach { model ->
            assertEquals(key(0).isBoundTo(model), state.isConfigured(model))
        }
    }

    @Test
    fun nothingIsConfiguredWithoutASelection() {
        val state = binding(selected = emptySet())
        assertTrue(state.models.none { state.isConfigured(it) })
        assertEquals(state.models, state.selectableModels)
    }

    @Test
    fun configuredModelsCannotBeSelected() {
        val state = binding(selected = setOf(key(0)))
        assertTrue(state.selectableModels.none { state.isConfigured(it) })
        assertEquals(state.models.size, state.selectableModels.size + state.models.count { state.isConfigured(it) })
    }

    @Test
    fun keyIsConfiguredOnlyWhenEveryModelIsBoundToIt() {
        val state = binding(selected = emptySet())
        val models: List<Model> = state.models
        network.applicationKeys.forEach { key ->
            assertEquals(models.isNotEmpty() && models.all { key.isBoundTo(it) }, state.isConfigured(key))
        }
    }

    @Test
    fun groupIsConfiguredOnlyWhenEveryModelIsSubscribedToIt() {
        val state = QuickConfigurationUiState(
            nodes = listOf(node),
            groups = network.groups,
            mode = QuickConfigurationMode.Subscribe
        )
        network.groups.forEach { group ->
            assertEquals(
                state.models.isNotEmpty() && state.models.all { it.isSubscribedTo(group) },
                state.isConfigured(group)
            )
        }
    }

    @Test
    fun publishingNeverMarksAModelAsConfigured() {
        val state = binding(selected = setOf(key(0))).copy(mode = QuickConfigurationMode.Publish)
        assertFalse(state.models.any { state.isConfigured(it) })
    }

    @Test
    fun modelsOfTheSameKindOnSeveralNodesAreSelectedTogether() {
        val state = QuickConfigurationUiState(
            nodes = network.nodes,
            applicationKeys = network.applicationKeys,
            mode = QuickConfigurationMode.Bind
        )
        val groups = state.modelGroups
        // Every model is in exactly one group and a group holds models of one kind.
        assertEquals(state.models.size, groups.sumOf { it.models.size })
        assertTrue(groups.all { group -> group.models.all { it.modelId == group.first.modelId } })
        // The same kind of model is not listed twice.
        assertEquals(groups.size, groups.map { it.first.modelId }.distinct().size)
        // The nodes of the fixture share models, so there are fewer groups than models.
        assertTrue(groups.size < state.models.size)
    }

    @Test
    fun groupIsConfiguredOnlyWhenAllItsModelsAre() {
        val state = QuickConfigurationUiState(
            nodes = network.nodes,
            applicationKeys = network.applicationKeys,
            mode = QuickConfigurationMode.Bind,
            selectedKeys = setOf(key(0))
        )
        state.modelGroups.forEach { group ->
            assertEquals(group.models.all { state.isConfigured(it) }, state.isConfigured(group))
        }
    }
}
