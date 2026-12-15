# Bouncy Castle registers its JCA algorithms by class name (strings), so R8 cannot see that the
# mapping classes and the classes they register are in use. Only the pieces the Crypto object
# depends on are kept, so the rest of the library (PQC, other curves, ciphers, etc.) can be
# shrunk and obfuscated.

# The provider that is installed by Crypto and the registry of the algorithm mappings it loads.
-keep class org.bouncycastle.jce.provider.BouncyCastleProvider { *; }
-keep class org.bouncycastle.jcajce.provider.config.** { *; }

# KeyAgreement/KeyFactory/KeyPairGenerator "ECDH" and the EC key classes, which are all
# instantiated by the provider using their names.
-keep class org.bouncycastle.jcajce.provider.asymmetric.EC$Mappings { *; }
-keep class org.bouncycastle.jcajce.provider.asymmetric.ec.** { *; }

# AES/ECB used by Crypto.calculateECB
-keep class org.bouncycastle.jcajce.provider.symmetric.AES$Mappings { *; }
-keep class org.bouncycastle.jcajce.provider.symmetric.AES$ECB { *; }

-dontwarn org.bouncycastle.**
