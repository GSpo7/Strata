package dev.cluvex.strata.core.share

import dev.cluvex.strata.R
import dev.cluvex.strata.core.i18n.tr
import io.ktor.http.ContentDisposition
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.http.content.forEachPart
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.request.receiveMultipart
import io.ktor.server.request.receiveParameters
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondBytesWriter
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.cio.CIO
import io.ktor.util.cio.writeChannel
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.copyTo
import io.ktor.utils.io.discard
import io.ktor.utils.io.readAvailable
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.net.InetAddress
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class LanHttpServer(
    private val fs: ShareFs,
    private val password: String,
    private val indexHtml: ByteArray,
    private val readOnly: Boolean = false,
    private val tempDir: File,
) {
    private val sessions = ConcurrentHashMap.newKeySet<String>()
    private val throttle = LoginThrottle()
    private val random = SecureRandom()
    private var server: EmbeddedServer<*, *>? = null

    fun start(host: String, port: Int): Int {
        require(password.isNotEmpty()) { tr(R.string.share_set_password) }
        val s = embeddedServer(CIO, host = host, port = port) { module() }.start(wait = false)
        server = s
        return runBlocking { s.engine.resolvedConnectors().first().port }
    }

    fun stop() {
        server?.stop(gracePeriodMillis = 500, timeoutMillis = 3_000)
        server = null
        sessions.clear()
    }

    val isRunning: Boolean get() = server != null

    private fun token(): String = ByteArray(24).also(random::nextBytes).joinToString("") { "%02x".format(Locale.ROOT, it) }

    private fun ApplicationCall.signedIn() = request.cookies["sid"]?.let { it in sessions } == true

    private fun Application.module() {
        intercept(ApplicationCallPipeline.Plugins) {
            val c = call
            val path = c.request.path()
            val write = c.request.httpMethod != HttpMethod.Get && c.request.httpMethod != HttpMethod.Head
            val peer = runCatching { InetAddress.getByName(c.request.local.remoteAddress) }.getOrNull()
            val host = c.request.headers[HttpHeaders.Host]
            val reject: HttpStatusCode? = when {
                peer == null || !isLanPeer(peer) -> HttpStatusCode.Forbidden
                !isIpLiteralHost(host) -> HttpStatusCode(421, "Misdirected Request")
                write && (c.request.headers["X-Strata"] != "1" || c.request.headers[HttpHeaders.Origin].let { it != null && it != "http://$host" }) ->
                    HttpStatusCode.Forbidden
                path.startsWith("/api/") && path != "/api/login" && !c.signedIn() -> HttpStatusCode.Unauthorized
                readOnly && write && path != "/api/login" -> HttpStatusCode.Forbidden
                else -> null
            }
            c.response.header("X-Content-Type-Options", "nosniff")
            c.response.header("X-Frame-Options", "DENY")
            c.response.header("Referrer-Policy", "no-referrer")
            c.response.header(HttpHeaders.CacheControl, "no-store")
            if (reject != null) {
                c.respond(reject)
                finish()
            }
        }
        routing {
            get("/") {
                call.response.header("Content-Security-Policy", "default-src 'self'; style-src 'self' 'unsafe-inline'; script-src 'self' 'unsafe-inline'; img-src 'self' data:")
                call.respondBytes(indexHtml, ContentType.Text.Html.withParameter("charset", "utf-8"))
            }
            post("/api/login") {
                val ip = call.request.local.remoteAddress
                val wait = throttle.retryAfterMs(ip)
                if (wait > 0) {
                    call.response.header(HttpHeaders.RetryAfter, ((wait + 999) / 1000).toString())
                    return@post call.respond(HttpStatusCode.TooManyRequests)
                }
                val given = call.receiveParameters()["password"].orEmpty()
                if (!MessageDigest.isEqual(given.toByteArray(), password.toByteArray())) {
                    throttle.failed(ip)
                    return@post call.respond(HttpStatusCode.Unauthorized)
                }
                throttle.succeeded(ip)
                val sid = token().also(sessions::add)
                call.response.header(HttpHeaders.SetCookie, "sid=$sid; Path=/; HttpOnly; SameSite=Strict")
                call.respond(HttpStatusCode.NoContent)
            }
            get("/api/info") {
                call.respondText(buildJsonObject { put("readOnly", readOnly); put("name", fs.root.name) }.toString(), ContentType.Application.Json)
            }
            get("/api/list") {
                val dir = fs.resolve(call.request.queryParameters["path"])?.takeIf { it.isDirectory }
                    ?: return@get call.respond(HttpStatusCode.NotFound)
                val json = buildJsonArray {
                    dir.listFiles().orEmpty().sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase(Locale.ROOT) })).forEach { f ->
                        addJsonObject {
                            put("name", f.name)
                            put("dir", f.isDirectory)
                            put("size", if (f.isDirectory) 0 else f.length())
                            put("mtime", f.lastModified())
                        }
                    }
                }
                call.respondText(json.toString(), ContentType.Application.Json)
            }
            get("/api/download") {
                val f = fs.resolve(call.request.queryParameters["path"])?.takeIf { it.isFile }
                    ?: return@get call.respond(HttpStatusCode.NotFound)
                val ascii = f.name.map { if (it.code in 0x20..0x7E && it != '"' && it != '\\') it else '_' }.joinToString("")
                call.response.header(
                    HttpHeaders.ContentDisposition,
                    ContentDisposition.Attachment
                        .withParameter(ContentDisposition.Parameters.FileName, ascii)
                        .withParameter(ContentDisposition.Parameters.FileNameAsterisk, f.name, encodeValue = true)
                        .toString(),
                )
                val length = f.length()
                val etag = "\"${length.toString(16)}-${f.lastModified().toString(16)}\""
                call.response.header(HttpHeaders.AcceptRanges, "bytes")
                call.response.header(HttpHeaders.ETag, etag)
                if (call.request.headers[HttpHeaders.IfNoneMatch] == etag) {
                    return@get call.respond(HttpStatusCode.NotModified)
                }
                var start = 0L
                var end = length - 1
                var partial = false
                val range = call.request.headers[HttpHeaders.Range]
                if (range != null && range.startsWith("bytes=") && length > 0) {
                    val spec = range.removePrefix("bytes=").substringBefore(',').trim()
                    val dash = spec.indexOf('-')
                    if (dash < 0) {
                        call.response.header(HttpHeaders.ContentRange, "bytes */$length")
                        return@get call.respond(HttpStatusCode.RequestedRangeNotSatisfiable)
                    }
                    val first = spec.substring(0, dash).trim().toLongOrNull()
                    val last = spec.substring(dash + 1).trim().toLongOrNull()
                    when {
                        first == null && last != null -> {
                            start = (length - last).coerceAtLeast(0L)
                            end = length - 1
                        }
                        first != null -> {
                            start = first
                            end = last?.coerceAtMost(length - 1) ?: (length - 1)
                        }
                        else -> {
                            call.response.header(HttpHeaders.ContentRange, "bytes */$length")
                            return@get call.respond(HttpStatusCode.RequestedRangeNotSatisfiable)
                        }
                    }
                    if (start !in 0 until length || end < start) {
                        call.response.header(HttpHeaders.ContentRange, "bytes */$length")
                        return@get call.respond(HttpStatusCode.RequestedRangeNotSatisfiable)
                    }
                    partial = start > 0 || end < length - 1
                    if (partial) call.response.header(HttpHeaders.ContentRange, "bytes $start-$end/$length")
                }
                val count = if (partial) end - start + 1 else length
                call.respondBytesWriter(
                    ContentType.Application.OctetStream,
                    if (partial) HttpStatusCode.PartialContent else null,
                    count,
                ) {
                    fs.access.openInput(f).use { input ->
                        var skip = start
                        while (skip > 0) {
                            val n = input.skip(skip)
                            if (n <= 0) break
                            skip -= n
                        }
                        val buf = ByteArray(1024 * 1024)
                        var left = count
                        while (left > 0) {
                            val n = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                            if (n < 0) break
                            writeFully(buf, 0, n)
                            left -= n
                        }
                    }
                }
            }
            post("/api/upload") {
                val dir = fs.resolve(call.request.queryParameters["dir"])?.takeIf { it.isDirectory }
                    ?: return@post call.respond(HttpStatusCode.NotFound)
                tempDir.mkdirs()
                val saved = ArrayList<String>()
                var clash = false
                call.receiveMultipart(formFieldLimit = Long.MAX_VALUE).forEachPart { part ->
                    try {
                        if (part is PartData.FileItem) {
                            val name = uploadName(part.originalFileName) ?: return@forEachPart
                            val target = fs.child(dir, name)
                            if (target.exists()) {
                                clash = true
                                part.provider().discard()
                            } else {
                                fs.access.openWriteChannel(target).use { channel -> part.provider().copyTo(channel) }
                                saved += name
                            }
                        }
                    } finally {
                        part.dispose()
                    }
                }
                val body = buildJsonArray { saved.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } }.toString()
                call.respondText(body, ContentType.Application.Json, if (clash) HttpStatusCode.Conflict else HttpStatusCode.OK)
            }
            post("/api/mkdir") {
                val parent = fs.resolve(call.request.queryParameters["dir"])?.takeIf { it.isDirectory }
                val name = safeChildName(call.request.queryParameters["name"])
                if (parent == null || name == null) return@post call.respond(HttpStatusCode.BadRequest)
                call.respond(if (fs.child(parent, name).mkdir()) HttpStatusCode.Created else HttpStatusCode.Conflict)
            }
            post("/api/rename") {
                val from = fs.resolve(call.request.queryParameters["path"])?.takeIf { it.exists() && it.absolutePath != fs.root.absolutePath }
                val name = safeChildName(call.request.queryParameters["to"])
                val parent = from?.parentFile
                if (from == null || parent == null || name == null) return@post call.respond(HttpStatusCode.BadRequest)
                val to = fs.child(parent, name)
                call.respond(if (!to.exists() && from.renameTo(to)) HttpStatusCode.NoContent else HttpStatusCode.Conflict)
            }
            post("/api/delete") {
                val f = fs.resolve(call.request.queryParameters["path"])?.takeIf { it.exists() && it.absolutePath != fs.root.absolutePath }
                    ?: return@post call.respond(HttpStatusCode.NotFound)
                call.respond(if (fs.delete(f)) HttpStatusCode.NoContent else HttpStatusCode.InternalServerError)
            }
        }
    }

    companion object {
        fun page(): ByteArray = LanHttpServer::class.java.getResourceAsStream("/strata-web/index.html")!!.use { it.readBytes() }
    }
}
