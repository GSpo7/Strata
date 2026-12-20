package dev.cluvex.strata.core.text.mtsx

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.eclipse.tm4e.core.internal.oniguruma.impl.joni.JoniOnigRegExp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the MT to TextMate translation: the editor keeps the TextMate
 * pipeline, so the JSON shape and the style scopes it produces are the
 * contract between the `.mtsx` assets and the highlighter.
 */
class MtsxTextMateTest {

    private fun asset(name: String): String {
        val file = listOf(File("src/main/assets/mtsx/$name"), File("app/src/main/assets/mtsx/$name"))
            .firstOrNull { it.isFile }
        assertNotNull("missing asset $name", file)
        return file!!.readText()
    }

    private fun translate(name: String, id: String): Pair<MtsxGrammar, JsonObject> {
        val source = asset(name)
        val grammar = MtsxCompiler.compile(source, false)
        assertNotNull("$name did not compile", grammar)
        val json = Json.parseToJsonElement(MtsxTextMate.grammar(grammar!!, id)).jsonObject
        return grammar to json
    }

    @Test
    fun `grammar keeps scope, file types and patterns`() {
        val (grammar, json) = translate("JSON.mtsx", "json")
        assertEquals("source.mtsx.json", json.getValue("scopeName").jsonPrimitive.content)
        val types = json.getValue("fileTypes").jsonArray.map { it.jsonPrimitive.content }
        assertTrue(types.contains("json"))
        assertEquals(grammar.extensions, types)
        assertTrue(json.getValue("patterns").jsonArray.isNotEmpty())
    }

    @Test
    fun `match and block rules both survive the translation`() {
        val (_, json) = translate("Markdown.mtsx", "markdown")
        val all = flatten(json.getValue("patterns").jsonArray)
        assertTrue("no match rule", all.any { it.containsKey("match") })
        assertTrue("no begin rule", all.any { it.containsKey("begin") })
        val names = all.mapNotNull { (it["name"] as? JsonPrimitive)?.content } +
            all.mapNotNull { (it["contentName"] as? JsonPrimitive)?.content }
        assertTrue("styles were dropped", names.any { it.startsWith("mtsx.markdown.") })
    }

    @Test
    fun `captures carry group styles`() {
        val source = asset("Markdown.mtsx")
        val grammar = MtsxCompiler.compile(source, false)!!
        val json = Json.parseToJsonElement(MtsxTextMate.grammar(grammar, "markdown")).jsonObject
        val captures = flatten(json.getValue("patterns").jsonArray)
            .flatMap { rule ->
                listOf("captures", "beginCaptures", "endCaptures").mapNotNull { rule[it] as? JsonObject }
            }
        assertTrue("no capture styles", captures.isNotEmpty())
        assertTrue(captures.all { it.keys.all { key -> key.toIntOrNull() != null } })
    }

    @Test
    fun `bold italic underline and strikethrough reach the theme`() {
        val source = asset("Markdown.mtsx")
        val grammar = MtsxCompiler.compile(source, false)!!
        val table = MtsxCompiler.stylesOf(source, false)
        val scopes = MtsxTextMate.styleNames(grammar).associateWith { table.style(it) }
        assertTrue(scopes.values.any { it.bold })
        assertTrue(scopes.values.any { it.underline })

        val colors = MtsxTextMate.themeTokenColors(scopes).map { it.jsonObject }
        assertTrue(colors.isNotEmpty())
        val fontStyles = colors.mapNotNull { entry ->
            ((entry["settings"] as? JsonObject)?.get("fontStyle") as? JsonPrimitive)?.content
        }
        assertTrue("bold missing", fontStyles.any { it.contains("bold") })
        assertTrue("underline missing", fontStyles.any { it.contains("underline") })
        val foregrounds = colors.mapNotNull { entry ->
            ((entry["settings"] as? JsonObject)?.get("foreground") as? JsonPrimitive)?.content
        }
        assertTrue(foregrounds.isNotEmpty())
        assertTrue(foregrounds.all { it.startsWith("#") && (it.length == 7 || it.length == 9) })
    }

    @Test
    fun `children syntax is embedded as an include`() {
        val byTitle = HashMap<String, String>()
        val byExtension = HashMap<String, String>()
        val dir = listOf(File("src/main/assets/mtsx"), File("app/src/main/assets/mtsx")).first { it.isDirectory }
        val files = dir.listFiles { file -> file.name.endsWith(".mtsx") }!!.sortedBy { it.name }
        for (file in files) {
            val grammar = MtsxCompiler.compile(file.readText(), false) ?: continue
            val id = MtsxTextMate.idOf(file.name)
            byTitle.putIfAbsent(grammar.name.lowercase(), id)
            for (extension in grammar.extensions) byExtension.putIfAbsent(extension, id)
        }
        val source = asset("HTML.mtsx")
        val html = MtsxCompiler.compile(source, false)!!
        val json = MtsxTextMate.grammar(html, "html") { name ->
            byTitle[name.lowercase()] ?: byExtension[name.lowercase().removePrefix(".")]
        }
        assertTrue(json.contains("\"include\":\"source.mtsx.javascript\""))
        assertTrue(json.contains("\"include\":\"source.mtsx.php_code\""))
    }

    @Test
    fun `every translated regex compiles in oniguruma`() {
        val dir = listOf(File("src/main/assets/mtsx"), File("app/src/main/assets/mtsx")).first { it.isDirectory }
        val files = dir.listFiles { file -> file.name.endsWith(".mtsx") }!!.sortedBy { it.name }
        val titleToId = HashMap<String, String>()
        val extensionToId = HashMap<String, String>()
        val compiled = files.mapNotNull { file ->
            val grammar = MtsxCompiler.compile(file.readText(), false) ?: return@mapNotNull null
            val id = MtsxTextMate.idOf(file.name)
            titleToId.putIfAbsent(grammar.name.lowercase(), id)
            for (extension in grammar.extensions) extensionToId.putIfAbsent(extension, id)
            file to Pair(grammar, id)
        }
        var checked = 0
        for ((file, pair) in compiled) {
            val (grammar, id) = pair
            val json = Json.parseToJsonElement(
                MtsxTextMate.grammar(grammar, id) { name ->
                    titleToId[name.lowercase()] ?: extensionToId[name.lowercase().removePrefix(".")]
                },
            )
            fun walk(element: kotlinx.serialization.json.JsonElement) {
                when (element) {
                    is JsonObject -> for ((key, value) in element) {
                        if (key in setOf("match", "begin", "end") && value is JsonPrimitive) {
                            checked++
                            try {
                                JoniOnigRegExp(value.content)
                            } catch (e: Throwable) {
                                throw AssertionError("${file.name}: Oniguruma rejected ${value.content}", e)
                            }
                            if (key == "match") {
                                val sample = "a A0_#{}[]()<>\"'=/\\,;:.+-*?&|!@%^~`\n\t"
                                val matcher = java.util.regex.Pattern.compile(value.content).matcher(sample)
                                while (matcher.find()) {
                                    assertTrue(
                                        "${file.name}: match rule succeeds on zero characters: ${value.content}",
                                        matcher.start() != matcher.end(),
                                    )
                                }
                            }
                        } else {
                            walk(value)
                        }
                    }
                    is JsonArray -> element.forEach(::walk)
                    else -> Unit
                }
            }
            walk(json)
        }
        assertTrue("only $checked regexes checked", checked > 1000)
    }

    @Test
    fun `every bundled grammar translates`() {
        val dir = listOf(File("src/main/assets/mtsx"), File("app/src/main/assets/mtsx")).first { it.isDirectory }
        val files = dir.listFiles { file -> file.name.endsWith(".mtsx") }!!.sortedBy { it.name }
        assertTrue(files.isNotEmpty())
        var translated = 0
        for (file in files) {
            val grammar = MtsxCompiler.compile(file.readText(), false) ?: continue
            val id = MtsxTextMate.idOf(file.name)
            val json = Json.parseToJsonElement(MtsxTextMate.grammar(grammar, id)).jsonObject
            assertTrue("${file.name} has no scope", json.containsKey("scopeName"))
            translated++
        }
        assertTrue("only $translated grammars translated", translated > 40)
    }

    private fun flatten(patterns: JsonArray): List<JsonObject> {
        val out = ArrayList<JsonObject>()
        fun walk(array: JsonArray) {
            for (element in array) {
                val rule = element as? JsonObject ?: continue
                out += rule
                (rule["patterns"] as? JsonArray)?.let { walk(it) }
            }
        }
        walk(patterns)
        return out
    }
}
