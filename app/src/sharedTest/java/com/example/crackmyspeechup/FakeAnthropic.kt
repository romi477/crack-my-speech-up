package com.example.crackmyspeechup

import java.io.Closeable
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/** Answers every HTTP request with the same response and remembers the request bodies. */
class FakeAnthropic(private val status: Int, private val body: String) : Closeable {
    private val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    val url = "http://127.0.0.1:${server.localPort}"
    val requests: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())

    init {
        thread(isDaemon = true) {
            while (true) {
                val socket = try { server.accept() } catch (_: java.io.IOException) { break }
                socket.use(::answer)
            }
        }
    }

    private fun answer(socket: Socket) {
        val input = socket.getInputStream().buffered()
        val head = StringBuilder()
        while (!head.endsWith("\r\n\r\n")) {
            val byte = input.read()
            if (byte < 0) return
            head.append(byte.toChar())
        }
        val length = Regex("(?i)content-length: *(\\d+)").find(head)?.groupValues?.get(1)?.toInt() ?: 0
        val request = ByteArray(length)
        var read = 0
        while (read < length) {
            val n = input.read(request, read, length - read)
            if (n < 0) return
            read += n
        }
        requests += String(request)
        val bytes = body.toByteArray()
        val out = socket.getOutputStream()
        out.write(
            "HTTP/1.1 $status X\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                .toByteArray()
        )
        out.write(bytes)
        out.flush()
    }

    override fun close() = server.close()

    companion object {
        const val THINKING = """{"type":"thinking","thinking":"","signature":"x"}"""

        fun text(text: String) = """{"type":"text","text":"$text"}"""

        fun message(stopReason: String, vararg content: String) =
            """{"id":"msg_1","type":"message","role":"assistant","model":"claude-haiku-5-5","content":[${content.joinToString()}],"stop_reason":"$stopReason","stop_sequence":null,"usage":{"input_tokens":1,"output_tokens":1}}"""
    }
}
