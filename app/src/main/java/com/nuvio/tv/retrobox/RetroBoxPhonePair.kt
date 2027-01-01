package com.nuvio.tv.retrobox

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder

/**
 * A small page on the TV (port [PORT]) where a phone pastes the RetroBox link, so nobody types it with the
 * remote. The TV shows its address as a QR code; the page is assets/retrobox/pair.html.
 */
class RetroBoxPhonePair(private val context: Context, private val onLink: (String) -> Unit) {
    private var server: ServerSocket? = null
    private var job: Job? = null

    /** http://<this TV's address>:PORT, or null when it isn't on a network. */
    fun address(): String? {
        val ips = runCatching {
            NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.toList() }.filterIsInstance<Inet4Address>().mapNotNull { it.hostAddress }
        }.getOrDefault(emptyList())
        val ip = ips.firstOrNull { it.startsWith("192.168.") || it.startsWith("10.") || it.startsWith("172.") }
            ?: ips.firstOrNull()
        return ip?.let { "http://$it:$PORT" }
    }

    fun start(scope: CoroutineScope) {
        if (job != null) return
        job = scope.launch(Dispatchers.IO) {
            val s = runCatching { ServerSocket(PORT) }.getOrNull() ?: return@launch
            server = s
            while (isActive) {
                val c = runCatching { s.accept() }.getOrNull() ?: break
                launch { runCatching { handle(c) }; runCatching { c.close() } }
            }
        }
    }

    fun stop() {
        runCatching { server?.close() }
        job?.cancel()
        job = null
        server = null
    }

    private suspend fun handle(c: Socket) {
        c.soTimeout = 8000
        val input = c.getInputStream().bufferedReader()
        val requestLine = input.readLine() ?: return
        var length = 0
        while (true) {
            val h = input.readLine() ?: break
            if (h.isEmpty()) break
            if (h.lowercase().startsWith("content-length:")) length = h.substringAfter(":").trim().toIntOrNull() ?: 0
        }
        var message = ""
        if (requestLine.startsWith("POST")) {
            val buf = CharArray(length.coerceAtMost(8192))
            var read = 0
            while (read < buf.size) {
                val n = input.read(buf, read, buf.size - read)
                if (n < 0) break
                read += n
            }
            val form = String(buf, 0, read).split("&").associate {
                it.substringBefore("=") to URLDecoder.decode(it.substringAfter("=", ""), "UTF-8")
            }
            val link = RetroBoxApi.normalize(form["link"].orEmpty())
            message = if (link != null) {
                withContext(Dispatchers.Main) { onLink(link) }
                "<p class='ok'>Sent to your TV. You can close this page.</p>"
            } else {
                "<p class='bad'>That doesn't look like a RetroBox link.</p>"
            }
        }
        val html = context.assets.open("retrobox/pair.html").bufferedReader().use { it.readText() }
            .replace("{{MESSAGE}}", message)
        val bytes = html.toByteArray()
        c.getOutputStream().apply {
            write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\n" +
                "Connection: close\r\n\r\n").toByteArray())
            write(bytes)
            flush()
        }
    }

    companion object {
        const val PORT = 8798
    }
}
