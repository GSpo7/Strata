package dev.cluvex.strata.core.plugin

import java.io.File
import java.nio.file.Files
import java.security.SecureRandom
import java.util.Base64
import org.bouncycastle.crypto.generators.Ed25519KeyPairGenerator
import org.bouncycastle.crypto.params.Ed25519KeyGenerationParameters
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PluginPackageTest {

    private fun tempDir(): File = Files.createTempDirectory("strata-plugin-test").toFile()

    private fun writePlugin(root: File) {
        File(root, "manifest.json").writeText(
            """{"id":"com.example.test","name":"Test plugin","version":"1.2","api":3,"minApp":20000,"preUninstall":[{"type":"delete","path":"cache/x"}]}""",
        )
        File(root, "ui.json").writeText("""{"hideDrawer":["PLUGINS"],"splash":{"title":"Hi","durationMs":1000}}""")
        File(root, "actions.json").writeText("""{"archives":[".pptx"],"open":{"pptx":{"type":"builtin","opener":"ARCHIVE_VIEWER"}}}""")
        File(root, "strings.json").writeText("""{"plugin_title":"Extensions"}""")
    }

    @Test
    fun `manifest and config parsing validates packages`() {
        val manifest = PluginManifest.parse(
            """{"id":"com.example.test","name":"Test","version":"1.0","api":3,"minApp":20000,"entry":"com.example.TestPlugin","preUninstall":[{"type":"delete","path":"cache/x"}]}""",
        )
        assertEquals("com.example.test", manifest.id)
        assertEquals("com.example.TestPlugin", manifest.entry)
        assertEquals(1, manifest.preUninstall.size)

        val ui = PluginJson.ui("""{"accent":"#FF2D6A4F","hideDrawer":["PLUGINS"],"shortcuts":[{"title":"Help","url":"https://example.com"}]}""")
        assertEquals(listOf("PLUGINS"), ui.hideDrawer)
        assertEquals(1, ui.shortcuts.size)

        val actions = PluginJson.actions("""{"archives":[".pptx"],"open":{"pptx":{"type":"builtin","opener":"ARCHIVE_VIEWER"}}}""")
        assertEquals(listOf(".pptx"), actions.archives)
        assertNotNull(actions.open["pptx"])

        val texts = PluginJson.strings("""{"plugin_title":"Extensions","string/common_back":"Back"}""")
        assertEquals("Extensions", texts["plugin_title"])
        assertEquals("Back", texts["common_back"])

        runCatching { PluginManifest.parse("""{"id":"../evil","name":"x"}""") }.onSuccess {
            fail("invalid id accepted")
        }
        runCatching { PluginManifest.parse("""{"id":"com.example.nomin","name":"No minApp","version":"1.0","api":3}""") }.onSuccess {
            fail("missing minApp accepted")
        }
        runCatching { PluginManifest.parse("""{"id":"com.example.old","name":"Old floor","version":"1.0","api":3,"minApp":10000}""") }.onSuccess {
            fail("minApp below 2.0.0 accepted")
        }
        runCatching { PluginJson.actions("""{"open":{"x":{"type":"intent"}}}""") }.onSuccess {
            fail("empty intent handler accepted")
        }
        runCatching { PluginJson.actions("""{"archives":["x"],"open":{"x":{"type":"nope"}}}""") }.onSuccess {
            fail("unknown open handler accepted")
        }
    }

    @Test
    fun `signature covers every file and detects tampering`() {
        val root = tempDir()
        try {
            writePlugin(root)
            assertEquals(PluginSignerKind.UNSIGNED, PluginSignature.verify(root).kind)

            val generator = Ed25519KeyPairGenerator()
            generator.init(Ed25519KeyGenerationParameters(SecureRandom()))
            val pair = generator.generateKeyPair()
            val privateKey = pair.private as Ed25519PrivateKeyParameters
            val publicKey = pair.public as Ed25519PublicKeyParameters
            val data = PluginSignature.digest(root)
            val signer = Ed25519Signer()
            signer.init(true, privateKey)
            signer.update(data, 0, data.size)
            val signature = signer.generateSignature()
            val encoder = Base64.getEncoder()
            File(root, PluginSignature.SIGNATURE_FILE).writeText(
                """{"algorithm":"Ed25519","publicKey":"${encoder.encodeToString(publicKey.encoded)}","signature":"${encoder.encodeToString(signature)}"}""",
            )

            val verified = PluginSignature.verify(root)
            assertEquals(PluginSignerKind.SIGNED, verified.kind)
            assertNotNull(verified.fingerprint)
            assertEquals(64, verified.fingerprint!!.length)

            File(root, "strings.json").appendText("\n")
            runCatching { PluginSignature.verify(root) }.onSuccess {
                fail("tampered package verified")
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `official signature fixture is recognized`() {
        val root = listOf(
            File("src/test/resources/plugin-official"),
            File("app/src/test/resources/plugin-official"),
        ).firstOrNull { it.isDirectory }
        assertNotNull("missing official fixture", root)
        val signer = PluginSignature.verify(root!!)
        assertEquals(PluginSignerKind.OFFICIAL, signer.kind)
        assertEquals(
            "1ad24dab67c06d0d4c9860604523815e3f592701541c9c14a59c41ede2bd6322",
            signer.fingerprint,
        )
    }

    @Test
    fun `stgx owner field round trips`() {
        val text = """{"id":"mylang","name":"My Lang","extensions":["ml"],"rules":[{"scope":"keyword.control","match":"if"}]}"""
        val owned = dev.cluvex.strata.core.text.StgxParser.withPluginOwner(text, "com.example.test")
        val grammar = dev.cluvex.strata.core.text.StgxParser.parse(owned).getOrThrow()
        assertEquals("com.example.test", grammar.plugin)
        assertEquals("mylang", grammar.id)
        assertTrue(dev.cluvex.strata.core.text.StgxParser.parse(text).getOrThrow().plugin == null)
    }
}
