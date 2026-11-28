package io.github.shaonialife.cardeck.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * 多语言资源一致性（纯 JVM，直接解析 res/values*\/strings*.xml）。
 *
 * 默认 values/ 为简体中文；每个 values-xx 必须与其键集完全一致、
 * 占位符（%1$s、%2$d …）一致、复数含 other，且翻译里不残留中文。
 * Lint 的 MissingTranslation 只在 lint 任务里跑，这里让单元测试也能拦住。
 */
class StringResourcesTest {
    private data class Entry(
        val translatable: Boolean,
        // string → 单值；plurals → quantity→文本
        val values: Map<String, String>,
    )

    private val resDir = File("src/main/res")

    private fun load(dir: File): Map<String, Entry> {
        val out = LinkedHashMap<String, Entry>()
        val files = dir.listFiles { f -> f.name.startsWith("strings") && f.name.endsWith(".xml") }.orEmpty()
        for (f in files.sortedBy { it.name }) {
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f)
            val nodes = doc.documentElement.childNodes
            for (i in 0 until nodes.length) {
                val el = nodes.item(i) as? Element ?: continue
                val name = el.getAttribute("name")
                val translatable = el.getAttribute("translatable") != "false"
                val values =
                    when (el.tagName) {
                        "string" -> mapOf("" to el.textContent)
                        "plurals" -> {
                            val items = el.getElementsByTagName("item")
                            (0 until items.length).associate {
                                val item = items.item(it) as Element
                                item.getAttribute("quantity") to item.textContent
                            }
                        }
                        else -> continue
                    }
                assertTrue("${f.path}: 重复的键 $name", out.put(name, Entry(translatable, values)) == null)
            }
        }
        return out
    }

    private fun localeDirs(): List<File> =
        resDir
            .listFiles { f -> f.isDirectory && f.name.matches(Regex("values-[a-z]{2}(-r[A-Z]{2})?")) }
            .orEmpty()
            .filter { dir -> dir.listFiles { f -> f.name.startsWith("strings") }.orEmpty().isNotEmpty() }
            .sortedBy { it.name }

    private val placeholder = Regex("""%(\d+\$)?[-#+ 0,(]*\d*(\.\d+)?([sdfxXc])""")

    /** 「序号+类型」的多重集合，如 [1$s, 2$d]；忽略宽度/精度等修饰。 */
    private fun placeholders(text: String): List<String> =
        placeholder
            .findAll(text.replace("%%", ""))
            .map { m -> m.groupValues[1] + m.groupValues[3] }
            .sorted()
            .toList()

    private val han = Regex("[\\u4e00-\\u9fff]")

    @Test
    fun defaultLocaleIsChineseAndHasEntries() {
        val base = load(File(resDir, "values"))
        assertTrue("values/ 至少有若干条目", base.size >= 4)
        assertTrue("app_name 应保留中文", han.containsMatchIn(base.getValue("app_name").values.getValue("")))
    }

    @Test
    fun translationsMatchDefaultKeysPlaceholdersAndPlurals() {
        val base = load(File(resDir, "values")).filterValues { it.translatable }
        val dirs = localeDirs()
        assertTrue("至少有一个翻译目录", dirs.isNotEmpty())
        for (dir in dirs) {
            val tr = load(dir)
            assertEquals("${dir.name}: 缺少的键", emptySet<String>(), base.keys - tr.keys)
            assertEquals("${dir.name}: 多余的键", emptySet<String>(), tr.keys - base.keys)
            for ((key, b) in base) {
                val t = tr.getValue(key)
                val baseOther = b.values["other"] ?: b.values.getValue("")
                for ((q, text) in t.values) {
                    assertEquals("${dir.name}/$key[$q] 占位符不一致", placeholders(baseOther), placeholders(text))
                    assertTrue("${dir.name}/$key[$q] 残留中文：$text", !han.containsMatchIn(text))
                }
                if (b.values.containsKey("other")) {
                    assertTrue("${dir.name}/$key 复数缺 other", t.values.containsKey("other"))
                }
            }
        }
    }

    @Test
    fun localeConfigListsEveryTranslation() {
        val cfg = File(resDir, "xml/locales_config.xml").readText()
        for (dir in localeDirs()) {
            val lang = dir.name.removePrefix("values-").replace("-r", "-")
            assertTrue("locales_config.xml 未登记 $lang", cfg.contains("android:name=\"$lang"))
        }
    }
}
