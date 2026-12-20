package es.ulpgc.pamn.dominio.ui.testing

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

internal const val SPANISH_STRINGS_PATH = "src/main/res/values/strings.xml"
internal const val ENGLISH_STRINGS_PATH = "src/main/res/values-en/strings.xml"

// Carga las entradas <string> de un strings.xml real en tests JVM (funciona tanto con cwd en la raíz
// del repositorio como en el módulo app/).
internal fun loadStrings(relativePath: String): Map<String, String> {
    val file = File(relativePath).takeIf(File::isFile) ?: File("app", relativePath)
    val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
    val nodes = doc.getElementsByTagName("string")
    return buildMap {
        for (i in 0 until nodes.length) {
            val element = nodes.item(i)
            val name = element.attributes.getNamedItem("name").nodeValue
            put(name, element.textContent.replace("\\'", "'"))
        }
    }
}

internal fun readStringResource(relativePath: String, name: String): String =
    requireNotNull(loadStrings(relativePath)[name]) {
        "Falta <string name=\"$name\"> en $relativePath"
    }
