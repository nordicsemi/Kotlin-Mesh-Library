# R8 is enabled for release builds by the Nordic application convention plugin.
# Keep the stack traces readable once uploaded mapping.txt is used to retrace them.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Stored in the saved navigation back stack and (de)serialized by name.
-keep class no.nordicsemi.android.nrfmesh.core.navigation.ClickableSetting { *; }

# HealthFault.label() derives the text shown to the user from the simple name of the fault
# class, so the names of the HealthFault subclasses must survive obfuscation.
-keepnames class * extends no.nordicsemi.kotlin.mesh.core.messages.health.HealthFault
