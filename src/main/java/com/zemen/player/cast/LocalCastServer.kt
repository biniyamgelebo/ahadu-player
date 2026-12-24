package com.zemen.player.cast

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Minimal HTTP server used only while casting a local file to a Chromecast on
 * the same Wi-Fi network. It exposes only the single selected [Uri] behind a
 * random session token and supports HTTP Range requests for seeking.
 */
class LocalCastServer(private val context: Context) {

    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private val running = AtomicBoolean(false)
    private val clientPool = Executors.newCachedThreadPool()

    @Volatile
    private var activeUri: Uri? = null

    @Volatile
    private var activeMimeType: String = "application/octet-stream"

    @Volatile
    private var activeToken: String = ""

    /** Returns an HTTP URL reachable by Chromecast devices on the LAN, or null on failure. */
    fun serve(uri: Uri, mimeType: String?): String? {
        val lanIp = findLanIpv4() ?: return null
        stop()
        activeUri = uri
        activeMimeType = mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
        activeToken = UUID.randomUUID().toString().replace("-", "")

        val socket = runCatching { ServerSocket(0) }.getOrNull() ?: return null
        serverSocket = socket
        running.set(true)

        acceptThread = Thread({
            while (running.get() && !socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                clientPool.execute { handleClient(client) }
            }
        }, "AhaduLocalCastServer").apply {
            isDaemon = true
            start()
        }

        return "http://$lanIp:${socket.localPort}/stream/$activeToken"
    }

    fun stop() {
        running.set(false)
        activeUri = null
        activeToken = ""
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptThread = null
    }

    private fun handleClient(socket: Socket) {
        socket.use { sock ->
            runCatching {
                sock.soTimeout = 15_000
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.US_ASCII))
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(' ')
                if (parts.size < 2) return
                val method = parts[0].uppercase()
                val path = parts[1].substringBefore('?')
                if (path != "/stream/$activeToken") {
                    writeSimpleResponse(sock.getOutputStream(), "404 Not Found", "text/plain", "Not found")
                    return
                }
                if (method != "GET" && method != "HEAD") {
                    writeSimpleResponse(sock.getOutputStream(), "405 Method Not Allowed", "text/plain", "")
                    return
                }

                var rangeHeader: String? = null
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    if (line.startsWith("Range:", ignoreCase = true)) {
                        rangeHeader = line.substringAfter(':').trim()
                    }
                }

                val uri = activeUri ?: run {
                    writeSimpleResponse(sock.getOutputStream(), "404 Not Found", "text/plain", "No media")
                    return
                }

                val totalSize = querySize(uri)
                val (start, end, isPartial) = parseRange(rangeHeader, totalSize)
                val out = sock.getOutputStream()

                if (totalSize > 0 && isPartial) {
                    val contentLength = end - start + 1
                    val headers = buildString {
                        append("HTTP/1.1 206 Partial Content\r\n")
                        append("Content-Type: $activeMimeType\r\n")
                        append("Accept-Ranges: bytes\r\n")
                        append("Content-Range: bytes $start-$end/$totalSize\r\n")
                        append("Content-Length: $contentLength\r\n")
                        append("Connection: close\r\n\r\n")
                    }
                    out.write(headers.toByteArray(Charsets.US_ASCII))
                    if (method == "GET") streamRange(uri, start, contentLength, out)
                } else {
                    val headers = buildString {
                        append("HTTP/1.1 200 OK\r\n")
                        append("Content-Type: $activeMimeType\r\n")
                        append("Accept-Ranges: bytes\r\n")
                        if (totalSize > 0) append("Content-Length: $totalSize\r\n")
                        append("Connection: close\r\n\r\n")
                    }
                    out.write(headers.toByteArray(Charsets.US_ASCII))
                    if (method == "GET") streamRange(uri, 0L, if (totalSize > 0) totalSize else -1L, out)
                }
                out.flush()
            }
        }
    }

    private fun streamRange(uri: Uri, start: Long, length: Long, out: OutputStream) {
        context.contentResolver.openInputStream(uri)?.use { input ->
            if (start > 0L) {
                var remainingToSkip = start
                while (remainingToSkip > 0L) {
                    val skipped = input.skip(remainingToSkip)
                    if (skipped <= 0L) {
                        if (input.read() < 0) return
                        remainingToSkip--
                    } else {
                        remainingToSkip -= skipped
                    }
                }
            }
            val buffer = ByteArray(64 * 1024)
            var remaining = length
            while (running.get()) {
                val toRead = if (remaining < 0L) buffer.size else minOf(buffer.size.toLong(), remaining).toInt()
                if (toRead <= 0) break
                val read = input.read(buffer, 0, toRead)
                if (read < 0) break
                out.write(buffer, 0, read)
                if (remaining > 0L) remaining -= read
            }
        }
    }

    private fun querySize(uri: Uri): Long = runCatching {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { fd ->
            if (fd.length >= 0L) fd.length else -1L
        } ?: context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else -1L
        } ?: -1L
    }.getOrDefault(-1L)

    private fun writeSimpleResponse(out: OutputStream, status: String, type: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val headers = "HTTP/1.1 $status\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        out.write(headers.toByteArray(Charsets.US_ASCII))
        out.write(bytes)
        out.flush()
    }

    private fun parseRange(header: String?, totalSize: Long): Triple<Long, Long, Boolean> {
        if (header.isNullOrBlank() || totalSize <= 0L) return Triple(0L, totalSize - 1, false)
        val spec = header.substringAfter("bytes=", "").substringBefore(',').trim()
        if (spec.isEmpty()) return Triple(0L, totalSize - 1, false)
        val dash = spec.indexOf('-')
        if (dash < 0) return Triple(0L, totalSize - 1, false)
        val startStr = spec.substring(0, dash).trim()
        val endStr = spec.substring(dash + 1).trim()
        val start = if (startStr.isEmpty()) {
            val suffix = endStr.toLongOrNull() ?: return Triple(0L, totalSize - 1, false)
            (totalSize - suffix).coerceAtLeast(0L)
        } else {
            startStr.toLongOrNull() ?: return Triple(0L, totalSize - 1, false)
        }
        val end = if (endStr.isEmpty() || startStr.isEmpty()) {
            totalSize - 1
        } else {
            (endStr.toLongOrNull() ?: (totalSize - 1)).coerceAtMost(totalSize - 1)
        }
        if (start < 0L || start >= totalSize || end < start) return Triple(0L, totalSize - 1, false)
        return Triple(start, end, true)
    }

    companion object {
        fun findLanIpv4(): String? = runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { it.isUp && !it.isLoopback && !it.isVirtual }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .firstOrNull { addr -> !addr.isLoopbackAddress && addr.isSiteLocalAddress }
                ?.hostAddress
        }.getOrNull()
    }
}
