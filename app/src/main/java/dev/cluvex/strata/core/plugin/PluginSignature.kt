package dev.cluvex.strata.core.plugin

import kotlinx.serialization.Serializable
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import java.io.File
import java.security.MessageDigest

enum class PluginSignerKind {
    OFFICIAL,
    SIGNED,
    UNSIGNED,
}

data class PluginSigner(
    val kind: PluginSignerKind,
    val publicKey: String?,
    val fingerprint: String?,
) {
    val isOfficial: Boolean get() = kind == PluginSignerKind.OFFICIAL
}

object PluginSignature {
    const val SIGNATURE_FILE = "signature.json"

    private const val OFFICIAL_KEY = "eygZaY04A7CXUW8O7acfyBoD+Isf6WT7SstUJyWYsy8="

    private val officialKeys = setOf(OFFICIAL_KEY)

    @Serializable
    private data class SignatureFile(
        val algorithm: String,
        val publicKey: String,
        val signature: String,
    )

    /**
     * Digests every file in the package root except the signature file itself.
     * Each line is "<sha256>  <relative path>\n", with paths sorted bytewise.
     */
    fun digest(root: File): ByteArray {
        val base = root.canonicalFile
        val files = base.walkTopDown()
            .filter { it.isFile }
            .map { it to it.relativeTo(base).invariantSeparatorsPath }
            .filter { (_, path) -> path != SIGNATURE_FILE }
            .sortedBy { (_, path) -> path }
        val text = StringBuilder()
        for ((file, path) in files) {
            text.append(sha256Hex(file)).append("  ").append(path).append('\n')
        }
        return text.toString().toByteArray(Charsets.UTF_8)
    }

    fun verify(root: File): PluginSigner {
        val file = File(root, SIGNATURE_FILE)
        if (!file.isFile) return PluginSigner(PluginSignerKind.UNSIGNED, null, null)
        require(file.length() <= 16 * 1024) { "signature file is too large" }
        val parsed = PluginJson.json.decodeFromString<SignatureFile>(file.readText())
        require(parsed.algorithm.equals("Ed25519", ignoreCase = true)) { "unsupported signature algorithm" }
        val keyBytes = decode(parsed.publicKey) ?: throw IllegalArgumentException("invalid public key")
        val signature = decode(parsed.signature) ?: throw IllegalArgumentException("invalid signature")
        require(keyBytes.size == 32) { "invalid public key length" }
        require(signature.size == 64) { "invalid signature length" }
        val payload = digest(root)
        val verifier = Ed25519Signer()
        verifier.init(false, Ed25519PublicKeyParameters(keyBytes, 0))
        verifier.update(payload, 0, payload.size)
        require(verifier.verifySignature(signature)) { "signature does not match package contents" }
        val keyBase64 = encode(keyBytes)
        val official = keyBase64 in officialKeys
        return PluginSigner(
            kind = if (official) PluginSignerKind.OFFICIAL else PluginSignerKind.SIGNED,
            publicKey = keyBase64,
            fingerprint = sha256Hex(keyBytes),
        )
    }

    fun hexDigest(bytes: ByteArray): String =
        bytes.joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return hexDigest(digest.digest())
    }

    private fun sha256Hex(bytes: ByteArray): String = hexDigest(MessageDigest.getInstance("SHA-256").digest(bytes))

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    private fun decode(raw: String): ByteArray? {
        val clean = raw.filterNot { it.isWhitespace() }.trimEnd('=')
        if (clean.length % 4 == 1) return null
        val output = java.io.ByteArrayOutputStream()
        var buffer = 0
        var bits = 0
        for (char in clean) {
            val value = ALPHABET.indexOf(char)
            if (value < 0) return null
            buffer = (buffer shl 6) or value
            bits += 6
            if (bits >= 8) {
                bits -= 8
                output.write((buffer shr bits) and 0xFF)
            }
        }
        return output.toByteArray()
    }

    private fun encode(bytes: ByteArray): String {
        val output = StringBuilder()
        var index = 0
        while (index < bytes.size) {
            val b0 = bytes[index].toInt() and 0xFF
            val b1 = if (index + 1 < bytes.size) bytes[index + 1].toInt() and 0xFF else 0
            val b2 = if (index + 2 < bytes.size) bytes[index + 2].toInt() and 0xFF else 0
            val count = minOf(3, bytes.size - index)
            output.append(ALPHABET[b0 ushr 2])
            output.append(ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            if (count > 1) output.append(ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)]) else output.append('=')
            if (count > 2) output.append(ALPHABET[b2 and 0x3F]) else output.append('=')
            index += 3
        }
        return output.toString()
    }
}
