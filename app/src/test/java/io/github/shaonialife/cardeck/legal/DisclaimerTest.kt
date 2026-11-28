package io.github.shaonialife.cardeck.legal

import io.github.shaonialife.cardeck.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class DisclaimerPolicyTest {
    @Test
    fun contentNotScrollableOnlyNeedsCountdown() {
        // 文案一屏放得下（无需滚动）：只等倒计时
        assertFalse(canAcceptDisclaimer(countdownDone = false, contentScrollable = false, scrolledToBottom = false))
        assertTrue(canAcceptDisclaimer(countdownDone = true, contentScrollable = false, scrolledToBottom = false))
    }

    @Test
    fun scrollableContentRequiresBothCountdownAndBottom() {
        assertFalse(canAcceptDisclaimer(countdownDone = true, contentScrollable = true, scrolledToBottom = false))
        assertFalse(canAcceptDisclaimer(countdownDone = false, contentScrollable = true, scrolledToBottom = true))
        assertTrue(canAcceptDisclaimer(countdownDone = true, contentScrollable = true, scrolledToBottom = true))
    }

    @Test
    fun shorterElapsedButAtBottomStillBlocked() {
        // 滑到底了但没等够 10 秒：仍不可接受（两个条件是并列的）
        assertFalse(canAcceptDisclaimer(countdownDone = false, contentScrollable = true, scrolledToBottom = true))
    }
}

class DisclaimerVersionTest {
    @Test
    fun firstRunNeedsDisclaimer() {
        assertTrue(needsDisclaimerAtLaunch(acceptedVersion = 0, currentVersion = 1))
    }

    @Test
    fun acceptedCurrentVersionNeedsNothing() {
        assertFalse(needsDisclaimerAtLaunch(acceptedVersion = 1, currentVersion = 1))
        // 老版本接受过（1）但当前是 2：文案变了必须重新确认
        assertTrue(needsDisclaimerAtLaunch(acceptedVersion = 1, currentVersion = 2))
        // 已接受更高版本（回退安装旧 APK）：不再打扰
        assertFalse(needsDisclaimerAtLaunch(acceptedVersion = 3, currentVersion = 2))
    }
}

class DisclaimerHintTest {
    @Test
    fun hintsExplainWhyAcceptIsBlocked() {
        // 两者都没满足：提示同时给出倒计时与滑动要求
        assertEquals(
            DisclaimerBlockReason.SCROLL_AND_WAIT,
            disclaimerBlockReason(countdownDone = false, contentScrollable = true, scrolledToBottom = false),
        )
        // 只有倒计时（内容不需滚动，或已滑到底）
        assertEquals(
            DisclaimerBlockReason.WAIT,
            disclaimerBlockReason(countdownDone = false, contentScrollable = false, scrolledToBottom = false),
        )
        assertEquals(
            DisclaimerBlockReason.WAIT,
            disclaimerBlockReason(countdownDone = false, contentScrollable = true, scrolledToBottom = true),
        )
        // 只有滚动
        assertEquals(
            DisclaimerBlockReason.SCROLL,
            disclaimerBlockReason(countdownDone = true, contentScrollable = true, scrolledToBottom = false),
        )
        // 已可接受：无提示
        assertNull(disclaimerBlockReason(countdownDone = true, contentScrollable = true, scrolledToBottom = true))
        assertNull(disclaimerBlockReason(countdownDone = true, contentScrollable = false, scrolledToBottom = false))
    }

    @Test
    fun hintTextsKeepWordingAndPlaceholders() {
        val zh = DisclaimerRes.load("values")
        assertEquals("请滑动阅读至底部，并等待 %1\$d 秒", zh.getValue("legal_disclaimer_block_scroll_and_wait"))
        assertEquals("请等待 %1\$d 秒后接受", zh.getValue("legal_disclaimer_block_wait"))
        assertEquals("请滑动阅读至底部", zh.getValue("legal_disclaimer_block_scroll"))
        assertEquals("接受（%1\$ds）", zh.getValue("legal_disclaimer_accept_countdown"))
    }
}

/** 纯 JVM 读取 strings_legal.xml（单测里 Context.getString 不可用）。plurals 取 other。 */
internal object DisclaimerRes {
    fun load(dir: String): Map<String, String> {
        val file = File("src/main/res/$dir/strings_legal.xml")
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val out = LinkedHashMap<String, String>()
        val nodes = doc.documentElement.childNodes
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as? Element ?: continue
            val text =
                when (el.tagName) {
                    "string" -> el.textContent
                    "plurals" -> {
                        val items = el.getElementsByTagName("item")
                        (0 until items.length)
                            .map { items.item(it) as Element }
                            .first { it.getAttribute("quantity") == "other" }
                            .textContent
                    }
                    else -> continue
                }
            // 与 aapt 一致的最小反转义（本文件只用到 \n、\'）
            out[el.getAttribute("name")] = text.replace("\\n", "\n").replace("\\'", "'")
        }
        return out
    }

    /** 由 R.string 反查资源名（单测 R 为普通常量，可反射）。 */
    fun nameOf(id: Int): String =
        R.string::class.java.fields
            .first { it.getInt(null) == id }
            .name
}

class DisclaimerContentTest {
    private val zh = DisclaimerRes.load("values")

    private fun text(): String =
        DisclaimerContent.sections.joinToString("\n") {
            zh.getValue(DisclaimerRes.nameOf(it.title)) + "\n" + zh.getValue(DisclaimerRes.nameOf(it.body))
        }

    @Test
    fun contentCoversMandatoryTopics() {
        val text = text()
        // 分享出去必须讲清的三类内容：测试范围、驾驶风险、系统权限
        assertTrue(text.contains("已经测试过的组合只有"))
        assertTrue(text.contains("驾驶安全"))
        assertTrue(text.contains("Shizuku"))
        // 非官方声明（避免被误认为与 Apple 有关联）
        assertTrue(text.contains("非官方"))
        assertTrue(text.contains("商标"))
    }

    @Test
    fun contentHasNoMarkdownMarkers() {
        // 正文直接进 TextView：`**`/`#` 会原样显示，属排版事故
        for (dir in listOf("values", "values-en")) {
            val res = DisclaimerRes.load(dir)
            val text = DisclaimerContent.sections.joinToString("") { res.getValue(DisclaimerRes.nameOf(it.body)) }
            assertFalse(dir, text.contains("**"))
            assertFalse(dir, text.contains("##"))
            assertFalse(dir, text.contains("`"))
        }
    }

    @Test
    fun sectionsAreInOrderAndMatchResources() {
        // 分节数与顺序固定：sections[i] 必须正好引用 section_{i+1}，且各语言资源节数相同（不多不少）
        assertEquals(6, DisclaimerContent.sections.size)
        DisclaimerContent.sections.forEachIndexed { i, section ->
            assertEquals("legal_disclaimer_section_${i + 1}_title", DisclaimerRes.nameOf(section.title))
            assertEquals("legal_disclaimer_section_${i + 1}_body", DisclaimerRes.nameOf(section.body))
        }
        val sectionKey = Regex("legal_disclaimer_section_\\d+_(title|body)")
        for (dir in listOf("values", "values-en")) {
            val keys = DisclaimerRes.load(dir).keys.filter { sectionKey.matches(it) }
            assertEquals(dir, DisclaimerContent.sections.size * 2, keys.size)
            DisclaimerContent.sections.forEach { s ->
                assertTrue(dir, DisclaimerRes.load(dir).getValue(DisclaimerRes.nameOf(s.body)).isNotBlank())
            }
        }
    }

    @Test
    fun englishKeepsKeyFactsOfChinese() {
        // 译文必须同义：关键事实（测试机型、商标、MIT、DISCLAIMER.md）不得在翻译中丢失
        val en = DisclaimerRes.load("values-en")
        val text = DisclaimerContent.sections.joinToString("\n") { en.getValue(DisclaimerRes.nameOf(it.body)) }
        listOf("Magic7 Pro", "MIB3", "Redmi K40", "Android 14", "MFi", "Apple Inc.", "MIT", "DISCLAIMER.md", "Shizuku")
            .forEach { assertTrue(it, text.contains(it)) }
    }
}
