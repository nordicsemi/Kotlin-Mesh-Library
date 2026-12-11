package no.nordicsemi.android.nrfmesh.core.data.di

import android.content.Context
import android.os.Build
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import no.nordicsemi.android.nrfmesh.core.data.preset.AssetPresetStorage
import no.nordicsemi.android.nrfmesh.core.data.preset.DirectoryPresetStorage
import no.nordicsemi.android.nrfmesh.core.data.preset.MediaStorePresetStorage
import no.nordicsemi.android.nrfmesh.core.data.preset.NodePresetStore
import java.io.File
import javax.inject.Singleton

@InstallIn(SingletonComponent::class)
@Module
object NodePresetStoreModule {
    @Singleton
    @Provides
    fun provideNodePresetStore(@ApplicationContext context: Context) = NodePresetStore(
        storage = when {
            // Documents/nRF Mesh/presets, outside of the private storage of the app.
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                MediaStorePresetStorage(resolver = context.contentResolver)
            // Older versions need a permission for that, so the files stay with the app.
            else -> DirectoryPresetStorage(
                directory = File(context.getExternalFilesDir(null) ?: context.filesDir, "presets")
            )
        },
        defaults = AssetPresetStorage(assets = context.assets)
    )
}
