package com.solarwatch.bmspro.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleSignInErrorMapperTest {

    @Test
    fun acceptsGenuineWebClientId() {
        val error = GoogleSignInErrorMapper.validateWebClientId(
            "295147969659-7uomptdl6dijsc22dmbjnovajt18077o.apps.googleusercontent.com"
        )
        assertNull(error)
    }

    @Test
    fun rejectsMissingPlaceholderAndMalformedClientIds() {
        assertNotNull(GoogleSignInErrorMapper.validateWebClientId(null))
        assertNotNull(GoogleSignInErrorMapper.validateWebClientId("   "))
        assertNotNull(GoogleSignInErrorMapper.validateWebClientId("REPLACE_WITH_CLIENT_ID.apps.googleusercontent.com"))
        assertNotNull(GoogleSignInErrorMapper.validateWebClientId("YOUR_WEB_CLIENT_ID.apps.googleusercontent.com"))
        assertNotNull(GoogleSignInErrorMapper.validateWebClientId("not-a-google-client-id"))
    }

    @Test
    fun mapsAuthAndCredentialErrorsToActionableMessages() {
        val netMsg = GoogleSignInErrorMapper.mapAuthError("ERROR_NETWORK_REQUEST_FAILED", "offline")
        assertTrue(netMsg.contains("Network unavailable"))

        val shaMsg = GoogleSignInErrorMapper.mapCredentialError("GetCredentialException", "10: DEVELOPER_ERROR")
        assertTrue(shaMsg.contains("SHA-1"))
        assertFalse(shaMsg.contains("No Google account available"))

        val noCredMsg = GoogleSignInErrorMapper.mapCredentialError("NoCredentialException", null)
        assertTrue(noCredMsg.contains("no selectable Google credential"))
        assertTrue(noCredMsg.contains("SHA-1"))
    }

    @Test
    fun classifiesDeveloperConsole28444InsideNoCredentialExceptionAsConfiguration() {
        val info = GoogleSignInErrorMapper.buildCredentialFailure(
            typeName = "NoCredentialException",
            rawMessage = "[28444] Developer console is not set up correctly."
        )
        assertEquals(CredentialErrorCategory.CONFIGURATION, info.category)
        assertTrue(info.userMessage.contains("configuration error"))
        assertTrue(info.userMessage.contains("28444"))
        assertFalse(info.userMessage.contains("No Google account available"))
        assertFalse(GoogleSignInErrorMapper.shouldAttemptFallback(info.typeName, info.rawMessage))
    }

    @Test
    fun separatesNetworkThrottledProviderAndInterruptedErrors() {
        assertEquals(
            CredentialErrorCategory.NETWORK,
            GoogleSignInErrorMapper.classifyCredentialError("NoCredentialException", "7: Network error occurred")
        )
        assertEquals(
            CredentialErrorCategory.THROTTLED,
            GoogleSignInErrorMapper.classifyCredentialError("NoCredentialException", "16: [28436] Cannot find a matching credential")
        )
        assertEquals(
            CredentialErrorCategory.PROVIDER_UNAVAILABLE,
            GoogleSignInErrorMapper.classifyCredentialError("GetCredentialUnsupportedException", "Unsupported")
        )
        assertEquals(
            CredentialErrorCategory.INTERRUPTED,
            GoogleSignInErrorMapper.classifyCredentialError("GetCredentialInterruptedException", "Interrupted")
        )
        assertTrue(GoogleSignInErrorMapper.shouldAttemptFallback("NoCredentialException", "No credentials available"))
        assertTrue(GoogleSignInErrorMapper.shouldAttemptFallback("GetCredentialUnsupportedException", "Unsupported"))
        assertFalse(GoogleSignInErrorMapper.shouldAttemptFallback("GetCredentialInterruptedException", "Interrupted"))
    }

    @Test
    fun picksMoreDiagnosticErrorBetweenPrimaryAndFallback() {
        val generic = GoogleSignInErrorMapper.buildCredentialFailure("NoCredentialException", "No credentials available")
        val config = GoogleSignInErrorMapper.buildCredentialFailure("NoCredentialException", "[28444] Developer console is not set up correctly.")
        val chosen = GoogleSignInErrorMapper.pickMostDiagnosticError(generic, config)
        assertEquals(CredentialErrorCategory.CONFIGURATION, chosen.category)
    }
}
