package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/** Host policy tests historically assert Chinese copy. Reuse the shipped translation, not a second catalog. */
internal class ChineseHostCoreStrings : HostCoreStrings {
    private val values: Map<Int, String> by lazy {
        val roots = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        val res = roots.flatMap { sequenceOf(File(it, "app/src/main/res"), File(it, "src/main/res")) }
            .first { it.isDirectory }
        listOf("strings_i18n_core.xml", "strings_review_workbench.xml").flatMap { file ->
            val xml = sequenceOf("values-zh", "values").map { File(res, "$it/$file") }.first { it.isFile }
            val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml).getElementsByTagName("string")
            (0 until nodes.length).map { index ->
                val entry = nodes.item(index) as Element
                val name = entry.getAttribute("name")
                val id = R.string::class.java.getField(name).getInt(null)
                id to entry.textContent.replace("\\n", "\n").replace("\\u0020", " ").replace("\\'", "'").replace("\\\"", "\"")
            }
        }.toMap()
    }

    override fun string(id: Int): String = values.getValue(id)
}
