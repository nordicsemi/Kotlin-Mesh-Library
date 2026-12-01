# Crypto BOM: Bluetooth Mesh Crypto Library (`mesh/crypto`)

Scope: the `no.nordicsemi.kotlin.mesh.crypto` module of the Kotlin Mesh Library. It is a host-side (provisioner/client) library for Bluetooth Mesh Protocol 1.1 and contains no firmware, bootloader or secure-boot code.
Basis: static inspection of `Crypto.kt`, `Algorithms.kt`, `KeyDerivatives.kt`, `SecurityCredentials.kt`, `SecurityMaterial.kt` and `Utils.kt` on 2026-12-01. Line numbers refer to `Crypto.kt` unless stated.
The callers in `mesh/core` and `mesh/provisioning` choose the MIC sizes, keys and nonces. They are listed where they matter.

## 1. Components

| Component | Version | Used for | Source |
|---|---|---|---|
| Bouncy Castle `bcprov-jdk18on` (not the FIPS `bc-fips` build) | 1.86 | AES, CMAC, CCM, HMAC, SHA-256, EC key pair generation, ECDH, `AES/ECB/NoPadding` | `build.gradle.kts:20` |
| JCA (`java.security`, `javax.crypto`) | JDK / ART | `SecureRandom`, `KeyAgreement`, `KeyFactory`, `Cipher` (resolved through the Bouncy Castle provider) | `Crypto.kt:24-34` |

There are no hardware crypto blocks, no TLS or HTTPS crypto and no signature or verification primitives. The only asymmetric primitive is ECDH. The library does not use Android Keystore or any other key store: keys are plain byte arrays handled by the caller.
`Crypto` installs `BouncyCastleProvider` at position 0 of the process-wide JCA provider list when it is first used, after removing any provider with the same name (`Crypto.kt:58-66`).

## 2. Algorithms

| # | Algorithm and parameters | Implementation | Function | Where |
|---|---|---|---|---|
| 1 | ECDH, NIST P-256 (secp256r1). Private key 256-bit, public key 64 bytes (X \|\| Y, uncompressed, no prefix) | `KeyPairGeneratorSpi.ECDH` (`initialize(256)`), `KeyFactory("ECDH")`, `KeyAgreement`, curve `secp256r1`, provider Bouncy Castle | Provisioning key pair and shared secret | `generateKeyPair` (94), `calculateSharedSecret` (130), `calculateDeviceEcPublicKey` (146) |
| 2 | AES-128-CMAC (RFC 4493), 128-bit key | `CMac(AESEngine)` | s1, k1, k2, k3, k4, provisioning confirmation (algorithm 0x00), Secure Network Beacon authentication (first 8 bytes), virtual address hash | `calculateCmac` (612) |
| 3 | HMAC-SHA-256 (RFC 2104), 256-bit output | `HMac(SHA256Digest)` | s2, k5, provisioning confirmation (algorithm 0x01) | `calculateHmac256` (635) |
| 4 | SHA-256 | `SHA256Digest`, only inside HMAC | Hash of the HMAC. No standalone hashing | `calculateHmac256` (635) |
| 5 | AES-128-CCM (RFC 3610), 128-bit key, nonce as given by the caller (13 bytes), MIC of `micSize` bytes, optional additional data | `CCMBlockCipher(AESEngine)` | Encrypt and authenticate, or decrypt and verify, network PDUs, upper transport PDUs and provisioning data | `encrypt` (272), `decrypt` (299), `calculateCCM` (662) |
| 6 | AES-128-ECB, no padding, single 16-byte block | `Cipher.getInstance("AES/ECB/NoPadding")` | Network PDU header obfuscation (privacy key), Node Identity and Network Identity hash, and the block cipher steps of the Private Beacon obfuscation and authentication | `calculateECB` (415), `obfuscate` (331), `calculateHash` (445), `decodeAndAuthenticate` (379) |
| 7 | CSPRNG | `java.security.SecureRandom` (default provider) | 128-bit keys and random values of 128 or 256 bits | `generateRandomKey` (71), `generateRandom` (83) |

MIC sizes passed by the callers: network layer 4 or 8 bytes (`NetworkPdu.kt`, the type's `netMicSize`), upper transport 4 or 8 bytes (`UpperTransportPdu.kt`, `transportMicSize`), provisioning data 8 bytes (`ProvisioningData.kt:97`).
The Private Beacon code builds its authentication tag from `calculateECB` calls (B0, C0, T0 to T2) instead of calling `calculateCCM`.

## 3. Provisioning algorithms

`Algorithm` (`Algorithms.kt`) selects what is used during provisioning:

| Value | Name | Confirmation | Random and auth value |
|---|---|---|---|
| 0x00 | `BTM_ECDH_P256_CMAC_AES128_AES_CCM` (and the deprecated alias `FIPS_P256_ELLIPTIC_CURVE`) | CMAC. Salt s1 over the confirmation inputs, key k1 with `prck`, CMAC over the device random and the auth value | 128-bit |
| 0x01 | `BTM_ECDH_P256_HMAC_SHA256_AES_CCM` | HMAC-SHA-256. Salt s2, key k5 with `prck256`, HMAC over the device random | 256-bit |

Both use P-256 ECDH and AES-128-CCM for the provisioning data. `calculateKeys` (688) derives the Session Key (`prsk`), Session Nonce (`prsn`, last 13 bytes) and Device Key (`prdk`) with k1 and a provisioning salt from s1, for both algorithms.
`strongest()` picks 0x01 when the device supports it, otherwise 0x00.

## 4. Key derivation functions

| Function | Built from | Output | Used for |
|---|---|---|---|
| s1 | AES-CMAC with a zero key | 128-bit salt | k1, k2, k3, k4 salts, the provisioning salt |
| s2 | HMAC-SHA-256 with a zero 256-bit key | 256-bit salt | Algorithm 0x01 confirmation salt |
| k1 | CMAC | 128-bit | Identity Key, Beacon Key, Private Beacon Key, provisioning keys |
| k2 | CMAC, three rounds | NID (7 bits), Encryption Key, Privacy Key | Network and friendship credentials |
| k3 | CMAC | 64-bit | Network ID |
| k4 | CMAC | 6-bit | Application key identifier (AID) |
| k5 | HMAC-SHA-256 | 256-bit | Algorithm 0x01 confirmation key |

Derivation strings used as inputs: `smk2`, `smk3`, `smk4`, `id64`, `id6`, `id128`, `nkik`, `nkbk`, `nkpk`, `vtad`, `prck`, `prck256`, `prsk`, `prsn`, `prdk`.
`calculateKeyDerivatives` (237) returns a `KeyDerivatives` with NID, Encryption Key, Privacy Key, Network ID, Identity Key, Beacon Key and Private Beacon Key from a Network Key and the credentials' `P`.

## 5. Key material handled

Network Key, Application Key and Device Key (128-bit); derived Encryption, Privacy, Identity, Beacon and Private Beacon Keys (128-bit); Session Key (128-bit) and Session Nonce; provisioning ECDH shared secret (256-bit) and the 256-bit confirmation key of algorithm 0x01. The library holds keys in memory only, as `ByteArray` and `KeyPair` values, and never stores or exports them.

## 6. Notes

- **Fixed by the specification:** algorithm choice, parameters and key sizes come from Bluetooth Mesh Protocol 1.1. Changing them breaks interoperability with deployed nodes.
- **Updateable:** the Bouncy Castle version (`build.gradle.kts`) and the library code. Everything is software. The platform may use hardware underneath `SecureRandom` and the JCA provider, which is outside this library.
- **Not FIPS-validated:** `FIPS_P256_ELLIPTIC_CURVE` is only the old spec name of algorithm 0x00. Bouncy Castle is the standard `bcprov` jar, not `bc-fips`.
- **Short MIC:** 4-byte MICs are used for network and transport messages where the specification allows them. Provisioning data uses 8.
- **Constant-time:** the library makes no constant-time claim of its own. It relies on Bouncy Castle.
- **Process-wide provider:** installing Bouncy Castle at position 0 affects other code in the same JVM that uses JCA by name.
