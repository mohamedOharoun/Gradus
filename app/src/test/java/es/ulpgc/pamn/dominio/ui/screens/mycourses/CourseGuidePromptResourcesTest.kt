package es.ulpgc.pamn.dominio.ui.screens.mycourses

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

// Tests JVM sobre los ficheros reales `values/strings.xml` y `values-en/strings.xml`:
// un test independiente por cada regla del prompt y del esqueleto JSON v1 de ejemplo.
class CourseGuidePromptResourcesTest {

    private val kebabCase = Regex("^[a-z0-9]+(-[a-z0-9]+)*$")
    private val esStrings by lazy { loadStrings("src/main/res/values/strings.xml") }
    private val enStrings by lazy { loadStrings("src/main/res/values-en/strings.xml") }
    private val rawExample by lazy { requireNotNull(esStrings["course_guide_prompt_example"]) }
    private val root by lazy { Json.parseToJsonElement(rawExample).jsonObject }
    private val modules by lazy { root.getValue("modules").jsonArray.map { it.jsonObject } }

    @Test
    fun `example is valid json without stray percent signs`() {
        assertFalse(rawExample.contains("%"))
        assertTrue(Json.parseToJsonElement(rawExample).jsonObject.isNotEmpty())
    }

    @Test
    fun `example has all expected root keys and no extra fields`() {
        assertEquals(
            setOf("formatVersion", "title", "description", "language", "tags", "defaults", "modules"),
            root.keys,
        )
        assertEquals(1, root.getValue("formatVersion").jsonPrimitive.int)
        assertTrue(root.getValue("title").jsonPrimitive.content.isNotBlank())
        assertTrue(root.getValue("description").jsonPrimitive.content.isNotBlank())
        assertTrue(root.getValue("language").jsonPrimitive.content.matches(Regex("^[a-z]{2}$")))
        val tags = root.getValue("tags").jsonArray.map { it.jsonPrimitive.content }
        assertTrue(tags.size in 1..10)
        assertEquals(tags.size, tags.distinct().size)
    }

    @Test
    fun `example module has all expected keys`() {
        assertTrue(modules.size in 1..100)
        val expectedKeys = setOf("id", "title", "requires", "steps", "review")
        modules.forEach { module ->
            assertEquals(expectedKeys, module.keys)
            assertTrue(module.getValue("title").jsonPrimitive.content.isNotBlank())
            assertTrue(module.getValue("requires") is JsonArray)
            assertTrue(module.getValue("steps").jsonArray.size in 1..50)
            assertTrue(module.getValue("review").jsonArray.size in 1..100)
        }
    }

    @Test
    fun `example includes all five step and exercise types`() {
        val types = allItems().map { it.getValue("type").jsonPrimitive.content }.toSet()

        assertEquals(
            setOf("lesson", "singleChoice", "multipleChoice", "matching", "photo"),
            types,
        )
    }

    @Test
    fun `lesson and photo only appear in steps and never in review`() {
        val stepTypes = modules
            .flatMap { it.getValue("steps").jsonArray }
            .map { it.jsonObject.getValue("type").jsonPrimitive.content }
        val reviewTypes = modules
            .flatMap { it.getValue("review").jsonArray }
            .map { it.jsonObject.getValue("type").jsonPrimitive.content }

        assertTrue("lesson" in stepTypes)
        assertTrue("photo" in stepTypes)
        assertFalse("lesson" in reviewTypes)
        assertFalse("photo" in reviewTypes)
    }

    @Test
    fun `review has at least as many exercises as mastery questions`() {
        val questions = root.getValue("defaults").jsonObject
            .getValue("mastery").jsonObject
            .getValue("questions").jsonPrimitive.int
        modules.forEach { module ->
            val reviewCount = module.getValue("review").jsonArray.size
            assertTrue("review ($reviewCount) < questions ($questions)", reviewCount >= questions)
        }
    }

    @Test
    fun `mastery minCorrect does not exceed questions`() {
        val mastery = root.getValue("defaults").jsonObject.getValue("mastery").jsonObject
        val questions = mastery.getValue("questions").jsonPrimitive.int
        val minCorrect = mastery.getValue("minCorrect").jsonPrimitive.int

        assertTrue(questions in 1..20)
        assertTrue(minCorrect in 1..questions)
    }

    @Test
    fun `multipleChoice never marks all options as correct`() {
        val multipleChoices = allItems().filter {
            it.getValue("type").jsonPrimitive.content == "multipleChoice"
        }
        assertTrue(multipleChoices.isNotEmpty())
        multipleChoices.forEach { item ->
            val optionIds = item.getValue("options").jsonArray.map {
                it.jsonObject.getValue("id").jsonPrimitive.content
            }
            val correctIds = item.getValue("correct").jsonArray.map { it.jsonPrimitive.content }
            assertTrue(optionIds.size in 3..6)
            assertTrue(correctIds.size in 1 until optionIds.size)
            assertTrue(correctIds.all { it in optionIds })
        }
    }

    @Test
    fun `every exercise has prompt, explanation and valid exercise fields`() {
        val exercises = allItems().filter { it.getValue("type").jsonPrimitive.content != "lesson" }
        assertTrue(exercises.isNotEmpty())
        exercises.forEach { item ->
            assertTrue(item.getValue("prompt").jsonPrimitive.content.isNotBlank())
            assertTrue(item.getValue("explanation").jsonPrimitive.content.isNotBlank())
            when (item.getValue("type").jsonPrimitive.content) {
                "singleChoice" -> {
                    val optionIds = item.getValue("options").jsonArray.map {
                        it.jsonObject.getValue("id").jsonPrimitive.content
                    }
                    assertTrue(optionIds.size in 2..6)
                    assertTrue(item.getValue("answer").jsonPrimitive.content in optionIds)
                }
                "matching" -> {
                    val pairs = item.getValue("pairs").jsonArray.map { it.jsonObject }
                    assertTrue(pairs.size in 2..8)
                    val lefts = pairs.map { it.getValue("left").jsonPrimitive.content }
                    val rights = pairs.map { it.getValue("right").jsonPrimitive.content }
                    assertEquals(lefts.size, lefts.distinct().size)
                    assertEquals(rights.size, rights.distinct().size)
                }
            }
        }
    }

    @Test
    fun `module, step and review ids are unique across the whole course and kebab-case`() {
        val allIds = modules.flatMap { module ->
            val moduleId = module.getValue("id").jsonPrimitive.content
            val itemIds = (module.getValue("steps").jsonArray + module.getValue("review").jsonArray)
                .map { it.jsonObject.getValue("id").jsonPrimitive.content }
            listOf(moduleId) + itemIds
        }
        assertEquals(allIds.size, allIds.distinct().size)
        allIds.forEach { id ->
            assertTrue("Id exceeds 64 chars: $id", id.length <= 64)
            assertTrue("Not kebab-case: $id", kebabCase.matches(id))
        }
    }

    @Test
    fun `spanish and english prompts contain example placeholder, topic and iso language rule`() {
        val esPrompt = requireNotNull(esStrings["course_guide_prompt"])
        val enPrompt = requireNotNull(enStrings["course_guide_prompt"])

        assertTrue(esPrompt.contains("%1\$s"))
        assertTrue(enPrompt.contains("%1\$s"))
        assertTrue(esPrompt.contains("[TEMA]"))
        assertTrue(enPrompt.contains("[TOPIC]"))
        assertTrue(esPrompt.contains("ISO 639-1"))
        assertTrue(enPrompt.contains("ISO 639-1"))
        assertFalse(esPrompt.replace("%1\$s", "").contains("%"))
        assertFalse(enPrompt.replace("%1\$s", "").contains("%"))
        assertNotNull(esStrings["course_guide_prompt_example"])
        assertNull(enStrings["course_guide_prompt_example"])
    }

    @Test
    fun `spanish and english prompts require json only output and mention explanation`() {
        val esPrompt = requireNotNull(esStrings["course_guide_prompt"])
        val enPrompt = requireNotNull(enStrings["course_guide_prompt"])

        assertTrue(esPrompt.contains("SOLO"))
        assertTrue(enPrompt.contains("ONLY"))
        assertTrue(esPrompt.contains("explanation"))
        assertTrue(enPrompt.contains("explanation"))
    }

    @Test
    fun `prompts and example contain no translated json keys`() {
        val esPrompt = requireNotNull(esStrings["course_guide_prompt"])
        val translatedKeys = listOf(
            "\"titulo\"", "\"descripcion\"", "\"idioma\"", "\"etiquetas\"",
            "\"modulos\"", "\"pasos\"", "\"repaso\"", "\"opciones\"",
            "\"respuesta\"", "\"parejas\"", "\"explicacion\"",
        )
        translatedKeys.forEach { key ->
            assertFalse("Clave traducida en ES prompt: $key", esPrompt.contains(key))
            assertFalse("Clave traducida en ejemplo JSON: $key", rawExample.contains(key))
        }
    }

    private fun allItems(): List<JsonObject> = modules.flatMap { module ->
        (module.getValue("steps").jsonArray + module.getValue("review").jsonArray)
            .map { it.jsonObject }
    }

    private fun loadStrings(relativePath: String): Map<String, String> {
        val file = File(relativePath).takeIf(File::isFile) ?: File("app", relativePath)
        check(file.isFile) { "Resource file not found: $relativePath" }
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = document.getElementsByTagName("string")
        val result = LinkedHashMap<String, String>(nodes.length)
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as Element
            result[element.getAttribute("name")] = unescapeAndroidString(element.textContent)
        }
        return result
    }

    private fun unescapeAndroidString(raw: String): String {
        val trimmed = if (raw.length >= 2 && raw.startsWith('"') && raw.endsWith('"')) {
            raw.substring(1, raw.length - 1)
        } else {
            raw
        }
        val out = StringBuilder(trimmed.length)
        var i = 0
        while (i < trimmed.length) {
            val ch = trimmed[i]
            if (ch == '\\' && i + 1 < trimmed.length) {
                when (val next = trimmed[i + 1]) {
                    'n' -> out.append('\n')
                    't' -> out.append('\t')
                    '"', '\'', '\\' -> out.append(next)
                    else -> {
                        out.append(ch)
                        out.append(next)
                    }
                }
                i += 2
            } else {
                out.append(ch)
                i++
            }
        }
        return out.toString()
    }
}
