package com.solarwatch.bmspro.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SigningCertificateVerifierTest {

    private val officialSha256 = "A904C821C7E980D4C2E0830D6CD63E7DB0AE40B4BD453DA1B1D623CE30864F28"
    private val officialSha1 = "31257D8ED389EBA809EE6CDCA99F4CDC18D063D8"
    private val otherSha256 = "1111111111111111111111111111111111111111111111111111111111111111"
    private val otherSha1 = "2222222222222222222222222222222222222222"

    @Test
    fun fingerprintNormalizationAndFormatting_handlesColonsCaseAndWhitespace() {
        val colonUpper256 = "A9:04:C8:21:C7:E9:80:D4:C2:E0:83:0D:6C:D6:3E:7D:B0:AE:40:B4:BD:45:3D:A1:B1:D6:23:CE:30:86:4F:28"
        val colonUpper1 = "31:25:7D:8E:D3:89:EB:A8:09:EE:6C:DC:A9:9F:4C:DC:18:D0:63:D8"

        assertEquals(
            officialSha256.lowercase(),
            SigningCertificateVerifier.normalizeFingerprint("  $colonUpper256 \n")
        )
        assertEquals(
            officialSha1.lowercase(),
            SigningCertificateVerifier.normalizeFingerprint(colonUpper1)
        )
        assertEquals(colonUpper256, SigningCertificateVerifier.formatFingerprint(officialSha256))
        assertEquals(colonUpper1, SigningCertificateVerifier.formatFingerprint(officialSha1))
    }

    @Test
    fun digestCertificateDer_computesExactSha256AndSha1() {
        val sample = "GIGAPOWERBMS-cert-vector".toByteArray(Charsets.UTF_8)
        val digest = SigningCertificateVerifier.digestCertificateDer(sample)
        assertEquals(64, digest.sha256Hex.length)
        assertEquals(40, digest.sha1Hex.length)
        assertEquals(SigningCertificateVerifier.sha256Hex(sample), digest.sha256Hex)
        assertEquals(SigningCertificateVerifier.sha1Hex(sample), digest.sha1Hex)
    }

    @Test
    fun verifySignerDigests_acceptsMatchingOfficialCertificateRegardlessOfFormatting() {
        val officialUpperColon = CertificateDigest(
            sha256Hex = "A9:04:C8:21:C7:E9:80:D4:C2:E0:83:0D:6C:D6:3E:7D:B0:AE:40:B4:BD:45:3D:A1:B1:D6:23:CE:30:86:4F:28",
            sha1Hex = "31:25:7D:8E:D3:89:EB:A8:09:EE:6C:DC:A9:9F:4C:DC:18:D0:63:D8"
        )
        val officialLowerRaw = CertificateDigest(
            sha256Hex = officialSha256.lowercase(),
            sha1Hex = officialSha1.lowercase()
        )

        val result = SigningCertificateVerifier.verifySignerDigests(
            installedDigests = setOf(officialUpperColon),
            archiveDigests = setOf(officialLowerRaw)
        )
        assertNull(result)
    }

    @Test
    fun verifySignerDigests_rejectsMismatchingArchiveAndInstalledCertificates() {
        val official = CertificateDigest(officialSha256, officialSha1)
        val wrong = CertificateDigest(otherSha256, otherSha1)

        // Archive signed with a different key.
        val archiveMismatch = SigningCertificateVerifier.verifySignerDigests(
            installedDigests = setOf(official),
            archiveDigests = setOf(wrong)
        )
        assertNotNull(archiveMismatch)
        assertTrue(archiveMismatch!!.contains("Incompatible APK signing certificate"))

        // Installed app signed with a different key (even if archive matches pinned).
        val installedMismatch = SigningCertificateVerifier.verifySignerDigests(
            installedDigests = setOf(wrong),
            archiveDigests = setOf(official)
        )
        assertNotNull(installedMismatch)
        assertTrue(installedMismatch!!.contains("does not match the installed app certificate"))

        // Matching SHA-256 but mismatched SHA-1 must still be rejected.
        val sha1Mismatch = SigningCertificateVerifier.verifySignerDigests(
            installedDigests = setOf(official),
            archiveDigests = setOf(CertificateDigest(officialSha256, otherSha1))
        )
        assertNotNull(sha1Mismatch)
        assertTrue(sha1Mismatch!!.contains("Incompatible APK signing certificate"))
    }

    @Test
    fun verifySignerDigests_failsClosedWhenCertificatesAreMissing() {
        val official = CertificateDigest(officialSha256, officialSha1)

        val missingArchive = SigningCertificateVerifier.verifySignerDigests(
            installedDigests = setOf(official),
            archiveDigests = emptySet()
        )
        assertNotNull(missingArchive)
        assertTrue(missingArchive!!.contains("no valid signer found in downloaded APK"))

        val missingInstalled = SigningCertificateVerifier.verifySignerDigests(
            installedDigests = emptySet(),
            archiveDigests = setOf(official)
        )
        assertNotNull(missingInstalled)
        assertTrue(missingInstalled!!.contains("unable to read installed app signing certificate"))
    }

    @Test
    fun extractVerifiedSignerCertsFromApk_rejectsNonApkAndUnsignedFiles() {
        val temp = File.createTempFile("unsigned-test", ".apk")
        try {
            temp.writeBytes("not a valid apk archive".toByteArray(Charsets.UTF_8))
            assertTrue(SigningCertificateVerifier.extractVerifiedSignerCertsFromApk(temp).isEmpty())
        } finally {
            temp.delete()
        }
    }
}
