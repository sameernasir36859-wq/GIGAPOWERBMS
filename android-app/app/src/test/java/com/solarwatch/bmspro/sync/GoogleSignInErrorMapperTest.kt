package com.solarwatch.bmspro.sync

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
        assertTrue(netMsg.contains("BLE stays connected"))
        val shaMsg = GoogleSignInErrorMapper.mapCredentialError("GetCredentialException", "10: DEVELOPER_ERROR")
        assertTrue(shaMsg.contains("SHA-1"))
        val noCredMsg = GoogleSignInErrorMapper.mapCredentialError("NoCredentialException", null)
        assertTrue(noCredMsg.contains("No Google account"))
    }
}
