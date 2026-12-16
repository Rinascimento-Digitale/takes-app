package app.takes.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class RemoteEditorHttpTest {
    @Test
    fun readsMultiByteUtf8BodyWithoutWaitingForEof() {
        val payload = """{"text":"Però è così — scena 1 🎬"}"""
        val payloadBytes = payload.toByteArray(Charsets.UTF_8)
        assert(payloadBytes.size > payload.length)

        val headers = buildString {
            append("POST /edits?mode=draft HTTP/1.1\r\n")
            append("Host: 127.0.0.1:8443\r\n")
            append("Content-Type: application/json; charset=utf-8\r\n")
            append("Content-Length: ${payloadBytes.size}\r\n")
            append("\r\n")
        }.toByteArray(Charsets.US_ASCII)

        val pipeOut = PipedOutputStream()
        val pipeIn = PipedInputStream(pipeOut, 4096)
        pipeOut.write(headers)
        pipeOut.write(payloadBytes)
        pipeOut.flush()
        // Intentionally leave pipeOut open (HTTP/1.1 client waits for response before closing).

        val executor = Executors.newSingleThreadExecutor()
        try {
            val future = executor.submit(Callable { readRemoteHttpRequest(pipeIn) })
            val request = future.get(2, TimeUnit.SECONDS)
            assertNotNull(request)
            request!!
            assertEquals("POST", request.method)
            assertEquals("/edits", request.path)
            assertEquals(mapOf("mode" to "draft"), request.query)
            assertEquals(payload, request.body.toString(Charsets.UTF_8))
        } finally {
            pipeOut.close()
            pipeIn.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun decodesQueryAndHeadersAndEmptyBody() {
        val raw = (
            "GET /frame?time=12.5&label=Scena+1+%C3%A8 HTTP/1.1\r\n" +
                "Cookie: YouRecSession=abc123\r\n" +
                "\r\n"
            ).toByteArray(Charsets.US_ASCII)

        val request = readRemoteHttpRequest(ByteArrayInputStream(raw))
        assertNotNull(request)
        request!!
        assertEquals("GET", request.method)
        assertEquals("/frame", request.path)
        assertEquals("12.5", request.query["time"])
        assertEquals("Scena 1 è", request.query["label"])
        assertEquals("YouRecSession=abc123", request.headers["cookie"])
        assertEquals(0, request.body.size)
    }

    @Test
    fun truncatedBodyReturnsOnlyReadBytes() {
        val raw = (
            "POST /edits HTTP/1.1\r\n" +
                "Content-Length: 100\r\n" +
                "\r\n" +
                "short"
            ).toByteArray(Charsets.UTF_8)

        val request = readRemoteHttpRequest(ByteArrayInputStream(raw))
        assertNotNull(request)
        assertEquals("short", request!!.body.toString(Charsets.UTF_8))
    }

    @Test
    fun emptyOrMalformedRequestReturnsNull() {
        assertNull(readRemoteHttpRequest(ByteArrayInputStream(ByteArray(0))))
        assertNull(readRemoteHttpRequest(ByteArrayInputStream("BADLINE\r\n\r\n".toByteArray(Charsets.US_ASCII))))
    }
}
