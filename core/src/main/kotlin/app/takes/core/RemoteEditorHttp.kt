package app.takes.core

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URLDecoder

class RemoteHttpRequest(
    val method: String,
    val path: String,
    val query: Map<String, String>,
    val headers: Map<String, String>,
    val body: ByteArray,
)

/**
 * Reads a single HTTP/1.1 request from [input], parsing the request line and headers as ASCII/ISO-8859-1
 * lines and reading `Content-Length` raw bytes for the body so multi-byte UTF-8 payloads neither truncate
 * nor block waiting for extra characters.
 */
fun readRemoteHttpRequest(
    input: InputStream,
    maxBodyBytes: Int = 4 * 1024 * 1024,
    maxHeaderLineBytes: Int = 64 * 1024,
): RemoteHttpRequest? {
    val stream = if (input is BufferedInputStream) input else BufferedInputStream(input)
    val requestLine = readHeaderLine(stream, maxHeaderLineBytes) ?: return null
    val parts = requestLine.split(" ")
    if (parts.size < 2) return null
    val method = parts[0].uppercase()
    val rawTarget = parts[1]
    val qIdx = rawTarget.indexOf('?')
    val path = if (qIdx >= 0) rawTarget.substring(0, qIdx) else rawTarget
    val query = if (qIdx >= 0) parseRemoteQuery(rawTarget.substring(qIdx + 1)) else emptyMap()

    val headers = HashMap<String, String>()
    while (true) {
        val line = readHeaderLine(stream, maxHeaderLineBytes) ?: break
        if (line.isEmpty()) break
        val colon = line.indexOf(':')
        if (colon > 0) {
            headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
        }
    }

    val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, maxBodyBytes) ?: 0
    val body = ByteArray(contentLength)
    var read = 0
    while (read < contentLength) {
        val n = stream.read(body, read, contentLength - read)
        if (n < 0) break
        read += n
    }
    val bodyBytes = if (read == contentLength) body else body.copyOf(read)
    return RemoteHttpRequest(method, path, query, headers, bodyBytes)
}

private fun readHeaderLine(stream: InputStream, maxBytes: Int): String? {
    val buffer = ByteArrayOutputStream()
    var sawAny = false
    while (true) {
        val b = stream.read()
        if (b < 0) {
            if (!sawAny) return null
            break
        }
        sawAny = true
        if (b == '\n'.code) break
        if (buffer.size() < maxBytes) {
            buffer.write(b)
        }
    }
    val bytes = buffer.toByteArray()
    val end = if (bytes.isNotEmpty() && bytes[bytes.lastIndex] == '\r'.code.toByte()) bytes.size - 1 else bytes.size
    return String(bytes, 0, end, Charsets.ISO_8859_1)
}

internal fun parseRemoteQuery(raw: String): Map<String, String> {
    if (raw.isEmpty()) return emptyMap()
    val map = LinkedHashMap<String, String>()
    for (pair in raw.split('&')) {
        val eq = pair.indexOf('=')
        if (eq > 0) {
            val k = URLDecoder.decode(pair.substring(0, eq), "UTF-8")
            val v = URLDecoder.decode(pair.substring(eq + 1), "UTF-8")
            map[k] = v
        }
    }
    return map
}
