package app.veyra.player.engine

import jcifs.CIFSContext
import jcifs.context.SingletonContext
import jcifs.smb.NtlmPasswordAuthenticator
import jcifs.smb.SmbFile
import jcifs.smb.SmbRandomAccessFile
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.net.URLDecoder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lightweight localhost-only HTTP/1.1 range-capable proxy translating smb:// URLs
 * into http://127.0.0.1:<port>/stream URLs so libmpv can stream & seek SMBv2/v3 shares natively.
 */
class SmbProxyServer {
    private var serverSocket: ServerSocket? = null
    private val running = AtomicBoolean(false)
    private val executor = Executors.newCachedThreadPool()

    @Volatile
    private var currentSmbUrl: String? = null
    @Volatile
    private var currentUser: String = ""
    @Volatile
    private var currentPass: String = ""

    fun startForUrl(rawSmbUrl: String, username: String = "", password: String = ""): String {
        val parsed = runCatching { URI(rawSmbUrl) }.getOrNull()
        val userInfo = parsed?.userInfo
        val resolvedUser = when {
            username.isNotBlank() -> username
            !userInfo.isNullOrBlank() -> URLDecoder.decode(userInfo.substringBefore(':'), "UTF-8")
            else -> ""
        }
        val resolvedPass = when {
            password.isNotBlank() -> password
            userInfo != null && userInfo.contains(':') -> URLDecoder.decode(userInfo.substringAfter(':'), "UTF-8")
            else -> ""
        }

        // Strip inline credentials for jcifs-ng URL formatting
        val cleanUrl = if (parsed != null && !parsed.userInfo.isNullOrEmpty()) {
            URI(
                parsed.scheme,
                null,
                parsed.host,
                parsed.port,
                parsed.path,
                parsed.query,
                parsed.fragment,
            ).toString()
        } else {
            rawSmbUrl
        }

        currentSmbUrl = cleanUrl
        currentUser = resolvedUser
        currentPass = resolvedPass

        if (!running.get()) {
            startServer()
        }
        val port = serverSocket?.localPort ?: return rawSmbUrl
        val ext = cleanUrl.substringAfterLast('.', "").takeWhile { it.isLetterOrDigit() }.ifBlank { "mkv" }
        return "http://127.0.0.1:$port/veyra_stream.$ext"
    }

    @Synchronized
    private fun startServer() {
        if (running.get()) return
        val socket = ServerSocket(0, 12, InetAddress.getByName("127.0.0.1"))
        serverSocket = socket
        running.set(true)
        executor.execute {
            while (running.get()) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                executor.execute { handleClient(client) }
            }
        }
    }

    private fun handleClient(client: Socket) {
        client.use { socket ->
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val out = BufferedOutputStream(socket.getOutputStream())
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            val method = parts.firstOrNull()?.uppercase() ?: "GET"

            var rangeHeader: String? = null
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isBlank()) break
                if (line.startsWith("Range:", ignoreCase = true)) {
                    rangeHeader = line.substringAfter(':').trim()
                }
            }

            val smbUrl = currentSmbUrl
            if (smbUrl.isNullOrBlank()) {
                writeStatus(out, "404 Not Found", 0L)
                return
            }

            runCatching {
                val baseCtx: CIFSContext = SingletonContext.getInstance()
                val ctx = if (currentUser.isNotBlank()) {
                    baseCtx.withCredentials(NtlmPasswordAuthenticator("", currentUser, currentPass))
                } else {
                    baseCtx.withGuestCrendentials()
                }
                val smbFile = SmbFile(smbUrl, ctx)
                val totalLength = smbFile.length()
                if (totalLength <= 0L) {
                    writeStatus(out, "404 Not Found", 0L)
                    return
                }

                var start = 0L
                var end = totalLength - 1
                var isPartial = false

                if (!rangeHeader.isNullOrBlank() && rangeHeader.startsWith("bytes=")) {
                    val spec = rangeHeader.removePrefix("bytes=").substringBefore(',').trim()
                    val dash = spec.indexOf('-')
                    if (dash >= 0) {
                        val sStr = spec.substring(0, dash).trim()
                        val eStr = spec.substring(dash + 1).trim()
                        if (sStr.isNotEmpty()) start = sStr.toLongOrNull() ?: 0L
                        if (eStr.isNotEmpty()) end = (eStr.toLongOrNull() ?: end).coerceAtMost(totalLength - 1)
                        isPartial = true
                    }
                }

                start = start.coerceIn(0L, totalLength - 1)
                end = end.coerceIn(start, totalLength - 1)
                val contentLength = end - start + 1

                val header = buildString {
                    if (isPartial) {
                        append("HTTP/1.1 206 Partial Content\r\n")
                        append("Content-Range: bytes $start-$end/$totalLength\r\n")
                    } else {
                        append("HTTP/1.1 200 OK\r\n")
                    }
                    append("Accept-Ranges: bytes\r\n")
                    append("Content-Type: application/octet-stream\r\n")
                    append("Content-Length: $contentLength\r\n")
                    append("Connection: close\r\n\r\n")
                }
                out.write(header.toByteArray(Charsets.US_ASCII))
                out.flush()

                if (method == "HEAD") return

                SmbRandomAccessFile(smbFile, "r").use { raf ->
                    raf.seek(start)
                    val buffer = ByteArray(64 * 1024)
                    var remaining = contentLength
                    while (remaining > 0 && running.get()) {
                        val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                        val read = raf.read(buffer, 0, toRead)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        remaining -= read
                    }
                    out.flush()
                }
            }.onFailure {
                runCatching { writeStatus(out, "502 Bad Gateway", 0L) }
            }
        }
    }

    private fun writeStatus(out: BufferedOutputStream, status: String, length: Long) {
        val resp = "HTTP/1.1 $status\r\nContent-Length: $length\r\nConnection: close\r\n\r\n"
        out.write(resp.toByteArray(Charsets.US_ASCII))
        out.flush()
    }

    fun stop() {
        running.set(false)
        currentSmbUrl = null
        runCatching { serverSocket?.close() }
        serverSocket = null
    }
}
