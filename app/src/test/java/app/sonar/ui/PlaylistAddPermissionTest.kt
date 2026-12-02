package app.sonar.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistAddPermissionTest {
    @Test fun recognizesUnauthorizedAndInsufficientScopeHeader() {
        assertTrue(isPlaylistAddPermissionFailure(401, null, null, null))
        val header = "Bearer error=\"insufficient_scope\""
        assertTrue(isPlaylistAddPermissionFailure(403, header, null, null))
    }

    @Test fun recognizesScopeInForbiddenResponseBody() {
        val body = """{"error":{"status":403,"message":"Insufficient client scope"}}"""
        assertTrue(isPlaylistAddPermissionFailure(403, null, body, "HTTP 403"))
    }

    @Test fun recognizesScopeInForbiddenFailureDescription() {
        assertTrue(isPlaylistAddPermissionFailure(403, null, "Forbidden", "Missing SCOPE"))
    }

    @Test fun rejectsUnrelatedFailures() {
        assertFalse(isPlaylistAddPermissionFailure(403, null, "Forbidden", "HTTP 403"))
        assertFalse(isPlaylistAddPermissionFailure(500, null, "Missing scope", "Missing scope"))
        assertFalse(isPlaylistAddPermissionFailure(null, null, null, "Missing scope"))
    }
}
