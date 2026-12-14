package es.ulpgc.pamn.dominio.course.tag

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

// El gateway falso imita al servidor: subcadena literal, orden por recuento y como mucho 10.
class FakeCourseTagGatewayTest {

    private suspend fun namesFor(gateway: FakeCourseTagGateway, text: String): List<String> =
        (gateway.suggestTags(text) as TagSuggestionsOutcome.Found).tags.map { it.name }

    @Test
    fun `matches a substring ignoring case`() = runTest {
        val gateway = FakeCourseTagGateway(listOf(TagOption("estructuras de datos", 1), TagOption("grafos", 2)))

        assertEquals(listOf("estructuras de datos"), namesFor(gateway, "DATOS"))
    }

    @Test
    fun `the text is trimmed before comparing`() = runTest {
        val gateway = FakeCourseTagGateway(listOf(TagOption("grafos", 2), TagOption("listas", 1)))

        assertEquals(listOf("grafos"), namesFor(gateway, "  Graf "))
    }

    @Test
    fun `a blank text gives all up to 10`() = runTest {
        val gateway = FakeCourseTagGateway(listOf(TagOption("a", 1), TagOption("b", 2)))

        assertEquals(listOf("b", "a"), namesFor(gateway, "   "))
    }

    @Test
    fun `orders by count and breaks ties by code point`() = runTest {
        val gateway = FakeCourseTagGateway(
            listOf(TagOption("árboles", 2), TagOption("zeta", 2), TagOption("raro", 5), TagOption("alfa", 2)),
        )

        assertEquals(listOf("raro", "alfa", "zeta", "árboles"), namesFor(gateway, ""))
    }

    @Test
    fun `limits to 10 with 12 tags`() = runTest {
        val gateway = FakeCourseTagGateway((1..12).map { TagOption("t${it.toString().padStart(2, '0')}", 1) })

        assertEquals(10, namesFor(gateway, "").size)
    }

    @Test
    fun `no matches gives an empty Found`() = runTest {
        val gateway = FakeCourseTagGateway(listOf(TagOption("grafos", 1)))

        assertEquals(TagSuggestionsOutcome.Found(emptyList()), gateway.suggestTags("zzz"))
    }

    @Test
    fun `keeps the requests in order`() = runTest {
        val gateway = FakeCourseTagGateway()
        gateway.suggestTags("a")
        gateway.suggestTags(" b ")
        gateway.suggestTags("")

        assertEquals(listOf("a", " b ", ""), gateway.requests)
    }

    // `requests` es una copia: una petición posterior no cambia lo que ya se leyó.
    @Test
    fun `requests is a snapshot that later calls do not change`() = runTest {
        val gateway = FakeCourseTagGateway()
        gateway.suggestTags("a")
        val snapshot = gateway.requests
        gateway.suggestTags("b")

        assertEquals(listOf("a"), snapshot)
        assertEquals(listOf("a", "b"), gateway.requests)
    }

    @Test
    fun `a custom answer is used as is with Unreachable`() = runTest {
        val gateway = FakeCourseTagGateway(listOf(TagOption("grafos", 1))) { TagSuggestionsOutcome.Unreachable }

        assertEquals(TagSuggestionsOutcome.Unreachable, gateway.suggestTags("grafos"))
        assertEquals(listOf("grafos"), gateway.requests)
    }
}
