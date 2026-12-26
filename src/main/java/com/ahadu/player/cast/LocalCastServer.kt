package com.ahadu.player.cast

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ExecutorService
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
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
    @Volatile
    private var clientPool: ExecutorService? = null
    private val activeClients = ConcurrentHashMap.newKeySet<Socket>()

    @Volatile
    private var activeUri: Uri? = null

    @Volatile
    private var activeMimeType: String = "application/octet-stream"

    @Volatile
    private var activeToken: String = ""

    /** Returns an HTTP URL reachable by Chromecast devices on the LAN, or null on failure. */
    fun serve(uri: Uri, mimeType: String?): String? {
        stop()
        val lanIp = findLanIpv4() ?: return null
        val socket = runCatching { ServerSocket(0) }.getOrNull() ?: return null
        activeUri = uri
        // Mime type is placed in an HTTP response header; reject line breaks
        // and unreasonable values supplied by document providers.
        activeMimeType = mimeType?.trim()?.takeIf {
            it.matches(Regex("""[A-Za-z0-9!#$&^_.+-]{1,64}/[A-Za-z0-9!#$&^_.+-]{1,64}"""))
        } ?: "application/octet-stream"
        activeToken = UUID.randomUUID().toString().replace("-", "")
        serverSocket = socket
        clientPool = ThreadPoolExecutor(
            MAX_CLIENTS,
            MAX_CLIENTS,
            0L,
            TimeUnit.MILLISECONDS,
            ArrayBlockingQueue(MAX_QUEUED_CLIENTS),
            ThreadPoolExecutor.AbortPolicy(),
        )
        running.set(true)

        acceptThread = Thread({
            while (running.get() && !socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                activeClients.add(client)
                try {
                    clientPool?.execute { handleClient(client) } ?: run {
                        activeClients.remove(client)
                        client.close()
                    }
                } catch (_: RejectedExecutionException) {
                    activeClients.remove(client)
                    runCatching { client.close() }
                }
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
        // Close active sockets as well as the accept socket. This interrupts
        // in-flight reads/writes immediately when casting ends or changes item.
        activeClients.toList().forEach { client -> runCatching { client.close() } }
        activeClients.clear()
        clientPool?.shutdownNow()
        clientPool = null
        acceptThread = null
    }

    private fun handleClient(socket: Socket) {
        try {
            socket.use { sock ->
                sock.soTimeout = 15_000
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.US_ASCII))
                val requestLine = readLimitedLine(reader, MAX_REQUEST_LINE_CHARS) ?: return
                val parts = requestLine.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                if (parts.size < 2) return
                val method = parts[0].uppercase()
                val path = parts[1].substringBefore('?')
                if (path != "/stream/$activeToken") {
                    writeSimpleResponse(sock.getOutputStream(), "404 Not Found", "text/plain", "Not found", method != "HEAD")
                    return
                }
                if (method != "GET" && method != "HEAD") {
                    writeSimpleResponse(sock.getOutputStream(), "405 Method Not Allowed", "text/plain", "", method != "HEAD")
                    return
                }

                var rangeHeader: String? = null
                var headerBytes = 0
                while (true) {
                    val line = readLimitedLine(reader, MAX_HEADER_LINE_CHARS) ?: break
                    headerBytes += line.length
                    if (headerBytes > MAX_TOTAL_HEADER_CHARS) return
                    if (line.isEmpty()) break
                    if (line.startsWith("Range:", ignoreCase = true)) {
                        rangeHeader = line.substringAfter(':').trim()
                    }
                }

                val uri = activeUri ?: run {
                    writeSimpleResponse(sock.getOutputStream(), "404 Not Found", "text/plain", "No media", method != "HEAD")
                    return
                }
                val totalSize = querySize(uri)
                val parsedRange = parseHttpByteRange(rangeHeader, totalSize)
                val out = sock.getOutputStream()

                if (parsedRange == HttpByteRange.Unsatisfiable) {
                    val headers = "HTTP/1.1 416 Range Not Satisfiable\r\n" +
                        "Content-Range: bytes */$totalSize\r\n" +
                        "Content-Length: 0\r\n" +
                        "Connection: close\r\n\r\n"
                    out.write(headers.toByteArray(Charsets.US_ASCII))
                    out.flush()
                    return
                }

                if (parsedRange is HttpByteRange.Partial) {
                    val start = parsedRange.start
                    val end = parsedRange.end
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
        } catch (_: Exception) {
            // A client may disconnect during a seek or while the app changes media.
        } finally {
            activeClients.remove(socket)
        }
    }

    /** Reads one ASCII HTTP line without allowing an unbounded header allocation. */
    private fun readLimitedLine(reader: BufferedReader, maxChars: Int): String? {
        val line = StringBuilder(minOf(maxChars, 256))
        while (true) {
            val next = reader.read()
            if (next == -1) return if (line.isEmpty()) null else line.toString().removeSuffix("\r")
            if (next == '\n'.code) return line.toString().removeSuffix("\r")
            if (line.length >= maxChars) throw IOException("HTTP line is too long")
            line.append(next.toChar())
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

    private fun writeSimpleResponse(
        out: OutputStream,
        status: String,
        type: String,
        body: String,
        includeBody: Boolean = true,
    ) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val headers = "HTTP/1.1 $status\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        out.write(headers.toByteArray(Charsets.US_ASCII))
        if (includeBody) out.write(bytes)
        out.flush()
    }

    companion object {
        private const val MAX_CLIENTS = 4
        private const val MAX_QUEUED_CLIENTS = 8
        private const val MAX_REQUEST_LINE_CHARS = 4_096
        private const val MAX_HEADER_LINE_CHARS = 4_096
        private const val MAX_TOTAL_HEADER_CHARS = 16_384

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
