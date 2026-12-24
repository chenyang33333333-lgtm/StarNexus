package zed.rainxch.core.domain.model.analysis

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AiEndpointTest {
    @Test
    fun httpsEndpointsAreTrimmedButOtherwiseKept() {
        assertEquals("https://api.example.com/v1", AiEndpoint.normalize("  https://api.example.com/v1/ "))
        assertEquals("https://host.example:8443/v1", AiEndpoint.normalize("https://host.example:8443/v1"))
        assertEquals("api.example.com", AiEndpoint.hostOf("https://api.example.com/v1"))
        assertEquals("host.example:8443", AiEndpoint.hostOf("https://host.example:8443/v1"))
    }

    @Test
    fun plainHttpIsLimitedToThisMachine() {
        assertEquals("http://localhost:11434/v1", AiEndpoint.normalize("http://localhost:11434/v1"))
        assertEquals("http://127.0.0.1:1234", AiEndpoint.normalize("http://127.0.0.1:1234"))
        assertEquals("http://[::1]:11434/v1", AiEndpoint.normalize("http://[::1]:11434/v1"))
        assertNull(AiEndpoint.normalize("http://api.example.com/v1"))
        assertNull(AiEndpoint.hostOf("not a url"))
    }

    @Test
    fun malformedOrAmbiguousEndpointsAreRejected() {
        assertNull(AiEndpoint.normalize(""))
        assertNull(AiEndpoint.normalize("api.example.com/v1"))
        assertNull(AiEndpoint.normalize("ftp://api.example.com/v1"))
        assertNull(AiEndpoint.normalize("https://user:pass@api.example.com/v1"))
        assertNull(AiEndpoint.normalize("https://api.example.com/v1?x=1"))
        assertNull(AiEndpoint.normalize("https://api.example.com/v1#frag"))
        assertNull(AiEndpoint.normalize("https://api.example.com/with space"))
    }
}
