package no.nordicsemi.android.nrfmesh.feature.quickconfiguration

/** The pages of the Quick Configuration screen. */
internal enum class QuickConfigurationStep {
    Type,
    Selection,
    Models,

    /** Tells what applying a preset does, before it is applied. */
    Review,
    Configuration;

    companion object {
        /** The last step, which executes the tasks. */
        val last = entries.last()
    }
}
