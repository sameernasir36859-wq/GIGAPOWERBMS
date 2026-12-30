package com.solarwatch.bmspro.update

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.MGF1ParameterSpec
import java.security.spec.PSSParameterSpec
import java.util.Locale

data class CertificateDigest(
    val sha256Hex: String,
    val sha1Hex: String
)

/**
 * Pure-JVM signing-certificate verification and cryptographic APK Signature Scheme v2/v3 verifier.
 *
 * Zero Android dependencies so fingerprint normalization, certificate comparison, and APK Signature
 * Block verification are directly unit-testable on the JVM.
 */
object SigningCertificateVerifier {
    // Public fingerprints of the original GIGAPOWERBMS release signing certificate (never secrets).
    const val TRUSTED_ORIGINAL_CERT_SHA256 =
        "A904C821C7E980D4C2E0830D6CD63E7DB0AE40B4BD453DA1B1D623CE30864F28"
    const val TRUSTED_ORIGINAL_CERT_SHA1 =
        "31257D8ED389EBA809EE6CDCA99F4CDC18D063D8"

    private const val ZIP_EOCD_SIGNATURE = 0x06054B50L
    private const val ZIP_EOCD_MIN_SIZE = 22
    private const val ZIP_EOCD_MAX_COMMENT_SIZE = 65535
    private const val ZIP_EOCD_CENTRAL_DIR_OFFSET_POS = 16
    private const val ZIP_ZIP64_SENTINEL = 0xFFFFFFFFL

    private const val APK_SIG_BLOCK_MIN_SIZE = 32L
    private val APK_SIG_BLOCK_MAGIC = "APK Sig Block 42".toByteArray(Charsets.US_ASCII)
    private const val APK_SIGNATURE_SCHEME_V2_BLOCK_ID = 0x7109871AL
    private const val APK_SIGNATURE_SCHEME_V3_BLOCK_ID = 0xF05368C0L

    private const val CONTENT_DIGEST_CHUNK_SIZE = 1024 * 1024
    private const val CHUNK_PREFIX_BYTE: Byte = 0xA5.toByte()
    private const val TOP_LEVEL_PREFIX_BYTE: Byte = 0x5A.toByte()

    private const val SIG_RSA_PSS_SHA256 = 0x0101L
    private const val SIG_RSA_PSS_SHA512 = 0x0102L
    private const val SIG_RSA_PKCS1_SHA256 = 0x0103L
    private const val SIG_RSA_PKCS1_SHA512 = 0x0104L
    private const val SIG_ECDSA_SHA256 = 0x0201L
    private const val SIG_ECDSA_SHA512 = 0x0202L

    private val SHA256_REGEX = Regex("^[0-9a-f]{64}$")
    private val SHA1_REGEX = Regex("^[0-9a-f]{40}$")

    fun normalizeFingerprint(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.replace(":", "")
            .replace(Regex("\\s+"), "")
            .lowercase(Locale.US)
    }

    fun formatFingerprint(raw: String): String {
        val norm = normalizeFingerprint(raw).uppercase(Locale.US)
        if (norm.isEmpty()) return ""
        return norm.chunked(2).joinToString(":")
    }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun sha1Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }

    fun digestCertificateDer(certDerBytes: ByteArray): CertificateDigest {
        return CertificateDigest(
            sha256Hex = sha256Hex(certDerBytes),
            sha1Hex = sha1Hex(certDerBytes)
        )
    }

    /**
     * Strictly verifies that:
     * 1. Both the downloaded APK and installed app yielded at least one signing certificate digest.
     * 2. The downloaded APK contains a signer matching BOTH the pinned trusted original SHA-256
     *    and SHA-1 fingerprints.
     * 3. That exact trusted signer matches the installed app's active signing certificate.
     *
     * Returns null when valid, or an explicit user-facing error message when verification fails.
     */
    fun verifySignerDigests(
        installedDigests: Set<CertificateDigest>,
        archiveDigests: Set<CertificateDigest>,
        expectedSha256: String = TRUSTED_ORIGINAL_CERT_SHA256,
        expectedSha1: String = TRUSTED_ORIGINAL_CERT_SHA1
    ): String? {
        if (archiveDigests.isEmpty()) {
            return "Unable to verify APK signing certificate: no valid signer found in downloaded APK."
        }
        if (installedDigests.isEmpty()) {
            return "Unable to verify APK signing certificate: unable to read installed app signing certificate."
        }

        val normExpected256 = normalizeFingerprint(expectedSha256)
        val normExpected1 = normalizeFingerprint(expectedSha1)
        if (!SHA256_REGEX.matches(normExpected256) || !SHA1_REGEX.matches(normExpected1)) {
            return "Unable to verify APK signing certificate: invalid trusted fingerprint configuration."
        }

        val normalizedArchive = archiveDigests.map {
            CertificateDigest(normalizeFingerprint(it.sha256Hex), normalizeFingerprint(it.sha1Hex))
        }.toSet()
        val normalizedInstalled = installedDigests.map {
            CertificateDigest(normalizeFingerprint(it.sha256Hex), normalizeFingerprint(it.sha1Hex))
        }.toSet()

        val trustedArchiveMatches = normalizedArchive.filter {
            it.sha256Hex == normExpected256 && it.sha1Hex == normExpected1
        }.toSet()

        if (trustedArchiveMatches.isEmpty()) {
            val actualSample = normalizedArchive.first().sha256Hex
            return "Incompatible APK signing certificate: expected SHA-256 ${formatFingerprint(normExpected256)}, " +
                "got ${formatFingerprint(actualSample)}. Refusing APK to protect your Firebase session and local data."
        }

        if (normalizedInstalled.intersect(trustedArchiveMatches).isEmpty()) {
            return "Incompatible signing certificate: downloaded APK does not match the installed app certificate. " +
                "Refusing APK to protect your Firebase session and local data."
        }

        return null
    }

    /**
     * Cryptographically verifies an APK Signature Scheme v3 (preferred) or v2 block inside [apkFile]
     * using standard `java.security` APIs (public key identity, `Signature.verify()`, and chunked
     * Merkle-style APK content digest). Returns the DER-encoded bytes of each verified signer leaf
     * certificate, or an empty list if no valid v2/v3 signature can be verified.
     */
    fun extractVerifiedSignerCertsFromApk(
        apkFile: File,
        runtimeSdkInt: Int? = null
    ): List<ByteArray> {
        if (!apkFile.exists() || !apkFile.isFile || !apkFile.canRead()) return emptyList()
        return try {
            RandomAccessFile(apkFile, "r").use { raf ->
                val fileSize = raf.length()
                val eocdOffset = findEocdOffset(raf, fileSize) ?: return emptyList()
                val centralDirOffset = readUint32Le(raf, eocdOffset + ZIP_EOCD_CENTRAL_DIR_OFFSET_POS)
                if (centralDirOffset == ZIP_ZIP64_SENTINEL || centralDirOffset < APK_SIG_BLOCK_MIN_SIZE) {
                    return emptyList()
                }
                if (centralDirOffset > eocdOffset) return emptyList()

                val magic = ByteArray(APK_SIG_BLOCK_MAGIC.size)
                raf.seek(centralDirOffset - APK_SIG_BLOCK_MAGIC.size)
                raf.readFully(magic)
                if (!magic.contentEquals(APK_SIG_BLOCK_MAGIC)) return emptyList()

                val blockSizeFooter = readUint64Le(raf, centralDirOffset - 24L)
                if (blockSizeFooter < 24L || blockSizeFooter > centralDirOffset - 8L) return emptyList()

                val sigBlockStart = centralDirOffset - 8L - blockSizeFooter
                val blockSizeHeader = readUint64Le(raf, sigBlockStart)
                if (blockSizeHeader != blockSizeFooter) return emptyList()

                val pairsEnd = centralDirOffset - 24L
                var v2Block: ByteArray? = null
                var v3Block: ByteArray? = null
                var pos = sigBlockStart + 8L

                while (pos < pairsEnd) {
                    if (pairsEnd - pos < 12L) return emptyList()
                    val pairLen = readUint64Le(raf, pos)
                    if (pairLen < 4L || pairLen > pairsEnd - (pos + 8L)) return emptyList()
                    val pairId = readUint32Le(raf, pos + 8L)
                    val valueLenLong = pairLen - 4L
                    if (valueLenLong > Int.MAX_VALUE.toLong()) return emptyList()
                    val valueStart = pos + 12L
                    if (pairId == APK_SIGNATURE_SCHEME_V3_BLOCK_ID && v3Block == null) {
                        val buf = ByteArray(valueLenLong.toInt())
                        raf.seek(valueStart)
                        raf.readFully(buf)
                        v3Block = buf
                    } else if (pairId == APK_SIGNATURE_SCHEME_V2_BLOCK_ID && v2Block == null) {
                        val buf = ByteArray(valueLenLong.toInt())
                        raf.seek(valueStart)
                        raf.readFully(buf)
                        v2Block = buf
                    }
                    pos = valueStart + valueLenLong
                }

                // Prefer v3 when present; fall back to v2 only if v3 yields no verified signer.
                val digestCache = mutableMapOf<String, ByteArray>()
                if (v3Block != null) {
                    val v3Certs = verifySchemeBlock(
                        raf = raf,
                        fileSize = fileSize,
                        sigBlockStart = sigBlockStart,
                        centralDirOffset = centralDirOffset,
                        eocdOffset = eocdOffset,
                        blockBytes = v3Block,
                        isV3 = true,
                        runtimeSdkInt = runtimeSdkInt,
                        digestCache = digestCache
                    )
                    if (v3Certs.isNotEmpty()) return v3Certs
                }
                if (v2Block != null) {
                    return verifySchemeBlock(
                        raf = raf,
                        fileSize = fileSize,
                        sigBlockStart = sigBlockStart,
                        centralDirOffset = centralDirOffset,
                        eocdOffset = eocdOffset,
                        blockBytes = v2Block,
                        isV3 = false,
                        runtimeSdkInt = runtimeSdkInt,
                        digestCache = digestCache
                    )
                }
                emptyList()
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun verifySchemeBlock(
        raf: RandomAccessFile,
        fileSize: Long,
        sigBlockStart: Long,
        centralDirOffset: Long,
        eocdOffset: Long,
        blockBytes: ByteArray,
        isV3: Boolean,
        runtimeSdkInt: Int?,
        digestCache: MutableMap<String, ByteArray>
    ): List<ByteArray> {
        val root = ByteBuffer.wrap(blockBytes).order(ByteOrder.LITTLE_ENDIAN)
        val signersBuf = readLengthPrefixedSlice(root) ?: return emptyList()
        val verifiedCerts = mutableListOf<ByteArray>()
        val certFactory = CertificateFactory.getInstance("X.509")

        while (signersBuf.hasRemaining()) {
            val signerBuf = readLengthPrefixedSlice(signersBuf) ?: return emptyList()
            val signedDataBytes = readLengthPrefixedBytes(signerBuf) ?: return emptyList()
            if (isV3) {
                if (signerBuf.remaining() < 8) return emptyList()
                val minSdk = signerBuf.int
                val maxSdk = signerBuf.int
                if (runtimeSdkInt != null && (runtimeSdkInt < minSdk || runtimeSdkInt > maxSdk)) {
                    continue
                }
            }
            val signaturesBuf = readLengthPrefixedSlice(signerBuf) ?: return emptyList()
            val publicKeyBytes = readLengthPrefixedBytes(signerBuf) ?: return emptyList()

            val signedDataBuf = ByteBuffer.wrap(signedDataBytes).order(ByteOrder.LITTLE_ENDIAN)
            val digestsBuf = readLengthPrefixedSlice(signedDataBuf) ?: return emptyList()
            val certsBuf = readLengthPrefixedSlice(signedDataBuf) ?: return emptyList()
            val leafCertBytes = readLengthPrefixedBytes(certsBuf) ?: return emptyList()

            val x509 = runCatching {
                certFactory.generateCertificate(leafCertBytes.inputStream()) as X509Certificate
            }.getOrNull() ?: return emptyList()

            if (!x509.publicKey.encoded.contentEquals(publicKeyBytes)) {
                return emptyList()
            }

            val digestByAlgId = mutableMapOf<Long, ByteArray>()
            while (digestsBuf.hasRemaining()) {
                val entry = readLengthPrefixedSlice(digestsBuf) ?: return emptyList()
                if (entry.remaining() < 4) return emptyList()
                val algId = entry.int.toLong() and 0xFFFFFFFFL
                val digestBytes = readLengthPrefixedBytes(entry) ?: return emptyList()
                digestByAlgId[algId] = digestBytes
            }

            var signerVerified = false
            while (signaturesBuf.hasRemaining()) {
                val entry = readLengthPrefixedSlice(signaturesBuf) ?: return emptyList()
                if (entry.remaining() < 4) return emptyList()
                val algId = entry.int.toLong() and 0xFFFFFFFFL
                val sigBytes = readLengthPrefixedBytes(entry) ?: return emptyList()
                val spec = signatureAlgorithmSpec(algId) ?: continue
                val expectedDigest = digestByAlgId[algId] ?: continue

                val sigOk = runCatching {
                    val sig = Signature.getInstance(spec.jcaSignatureName)
                    if (spec.pssParams != null) {
                        sig.setParameter(spec.pssParams)
                    }
                    sig.initVerify(x509.publicKey)
                    sig.update(signedDataBytes)
                    sig.verify(sigBytes)
                }.getOrDefault(false)

                if (!sigOk) continue

                val actualDigest = digestCache.getOrPut(spec.digestAlgorithm) {
                    computeChunkedApkDigest(
                        raf = raf,
                        fileSize = fileSize,
                        sigBlockStart = sigBlockStart,
                        centralDirOffset = centralDirOffset,
                        eocdOffset = eocdOffset,
                        digestAlgorithm = spec.digestAlgorithm
                    )
                }
                if (MessageDigest.isEqual(actualDigest, expectedDigest)) {
                    signerVerified = true
                    break
                }
            }

            if (signerVerified) {
                verifiedCerts.add(leafCertBytes)
            } else {
                // Fail closed if any signer for this SDK range fails verification.
                return emptyList()
            }
        }
        return verifiedCerts
    }

    private data class SigAlgSpec(
        val jcaSignatureName: String,
        val digestAlgorithm: String,
        val pssParams: PSSParameterSpec? = null
    )

    private fun signatureAlgorithmSpec(algId: Long): SigAlgSpec? = when (algId) {
        SIG_RSA_PSS_SHA256 -> SigAlgSpec(
            jcaSignatureName = "SHA256withRSA/PSS",
            digestAlgorithm = "SHA-256",
            pssParams = PSSParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, 32, 1)
        )
        SIG_RSA_PSS_SHA512 -> SigAlgSpec(
            jcaSignatureName = "SHA512withRSA/PSS",
            digestAlgorithm = "SHA-512",
            pssParams = PSSParameterSpec("SHA-512", "MGF1", MGF1ParameterSpec.SHA512, 64, 1)
        )
        SIG_RSA_PKCS1_SHA256 -> SigAlgSpec("SHA256withRSA", "SHA-256")
        SIG_RSA_PKCS1_SHA512 -> SigAlgSpec("SHA512withRSA", "SHA-512")
        SIG_ECDSA_SHA256 -> SigAlgSpec("SHA256withECDSA", "SHA-256")
        SIG_ECDSA_SHA512 -> SigAlgSpec("SHA512withECDSA", "SHA-512")
        else -> null
    }

    private fun computeChunkedApkDigest(
        raf: RandomAccessFile,
        fileSize: Long,
        sigBlockStart: Long,
        centralDirOffset: Long,
        eocdOffset: Long,
        digestAlgorithm: String
    ): ByteArray {
        val eocdSizeLong = fileSize - eocdOffset
        require(eocdSizeLong in ZIP_EOCD_MIN_SIZE.toLong()..Int.MAX_VALUE.toLong()) {
            "Invalid EOCD size"
        }
        val eocdBytes = ByteArray(eocdSizeLong.toInt())
        raf.seek(eocdOffset)
        raf.readFully(eocdBytes)
        // Per APK Signature Scheme v2/v3 spec, patch EOCD central-dir offset to sigBlockStart.
        val patchedOffset = ByteBuffer.wrap(eocdBytes, ZIP_EOCD_CENTRAL_DIR_OFFSET_POS, 4)
            .order(ByteOrder.LITTLE_ENDIAN)
        patchedOffset.putInt(sigBlockStart.toInt())

        val chunkDigests = mutableListOf<ByteArray>()
        val ioBuffer = ByteArray(64 * 1024)
        val chunkDigest = MessageDigest.getInstance(digestAlgorithm)
        val lenBytes = ByteArray(4)

        fun feedRangeChunks(start: Long, end: Long) {
            var offset = start
            while (offset < end) {
                val chunkLen = minOf(CONTENT_DIGEST_CHUNK_SIZE.toLong(), end - offset).toInt()
                putUint32Le(lenBytes, chunkLen)
                chunkDigest.reset()
                chunkDigest.update(CHUNK_PREFIX_BYTE)
                chunkDigest.update(lenBytes)

                raf.seek(offset)
                var remaining = chunkLen
                while (remaining > 0) {
                    val toRead = minOf(ioBuffer.size, remaining)
                    raf.readFully(ioBuffer, 0, toRead)
                    chunkDigest.update(ioBuffer, 0, toRead)
                    remaining -= toRead
                }
                chunkDigests.add(chunkDigest.digest())
                offset += chunkLen
            }
        }

        feedRangeChunks(0L, sigBlockStart)
        feedRangeChunks(centralDirOffset, eocdOffset)

        var eocdPos = 0
        while (eocdPos < eocdBytes.size) {
            val chunkLen = minOf(CONTENT_DIGEST_CHUNK_SIZE, eocdBytes.size - eocdPos)
            putUint32Le(lenBytes, chunkLen)
            chunkDigest.reset()
            chunkDigest.update(CHUNK_PREFIX_BYTE)
            chunkDigest.update(lenBytes)
            chunkDigest.update(eocdBytes, eocdPos, chunkLen)
            chunkDigests.add(chunkDigest.digest())
            eocdPos += chunkLen
        }

        val topDigest = MessageDigest.getInstance(digestAlgorithm)
        putUint32Le(lenBytes, chunkDigests.size)
        topDigest.update(TOP_LEVEL_PREFIX_BYTE)
        topDigest.update(lenBytes)
        for (cd in chunkDigests) {
            topDigest.update(cd)
        }
        return topDigest.digest()
    }

    private fun findEocdOffset(raf: RandomAccessFile, fileSize: Long): Long? {
        if (fileSize < ZIP_EOCD_MIN_SIZE) return null
        val maxSearch = minOf(fileSize, (ZIP_EOCD_MIN_SIZE + ZIP_EOCD_MAX_COMMENT_SIZE).toLong()).toInt()
        val searchStart = fileSize - maxSearch
        val tail = ByteArray(maxSearch)
        raf.seek(searchStart)
        raf.readFully(tail)
        val bb = ByteBuffer.wrap(tail).order(ByteOrder.LITTLE_ENDIAN)
        for (i in maxSearch - ZIP_EOCD_MIN_SIZE downTo 0) {
            val sig = bb.getInt(i).toLong() and 0xFFFFFFFFL
            if (sig == ZIP_EOCD_SIGNATURE) {
                val commentLen = bb.getShort(i + 20).toInt() and 0xFFFF
                if (i + ZIP_EOCD_MIN_SIZE + commentLen == maxSearch) {
                    return searchStart + i
                }
            }
        }
        return null
    }

    private fun readUint32Le(raf: RandomAccessFile, offset: Long): Long {
        val buf = ByteArray(4)
        raf.seek(offset)
        raf.readFully(buf)
        return ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
    }

    private fun readUint64Le(raf: RandomAccessFile, offset: Long): Long {
        val buf = ByteArray(8)
        raf.seek(offset)
        raf.readFully(buf)
        return ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN).long
    }

    private fun putUint32Le(out: ByteArray, value: Int) {
        out[0] = (value and 0xFF).toByte()
        out[1] = ((value ushr 8) and 0xFF).toByte()
        out[2] = ((value ushr 16) and 0xFF).toByte()
        out[3] = ((value ushr 24) and 0xFF).toByte()
    }

    private fun readLengthPrefixedSlice(src: ByteBuffer): ByteBuffer? {
        if (src.remaining() < 4) return null
        val len = src.int
        if (len < 0 || len > src.remaining()) return null
        val slice = src.slice().order(ByteOrder.LITTLE_ENDIAN)
        slice.limit(len)
        src.position(src.position() + len)
        return slice
    }

    private fun readLengthPrefixedBytes(src: ByteBuffer): ByteArray? {
        if (src.remaining() < 4) return null
        val len = src.int
        if (len < 0 || len > src.remaining()) return null
        val bytes = ByteArray(len)
        src.get(bytes)
        return bytes
    }
}
