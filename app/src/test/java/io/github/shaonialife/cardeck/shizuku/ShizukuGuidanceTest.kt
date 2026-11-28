package io.github.shaonialife.cardeck.shizuku

import io.github.shaonialife.cardeck.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class ShizukuGuidanceTest {
    /** 纯 JVM 读取 strings_shizuku.xml（单测里 Context.getString 不可用）。 */
    private fun load(dir: String): Map<String, String> {
        val doc =
            DocumentBuilderFactory
                .newInstance()
                .newDocumentBuilder()
                .parse(File("src/main/res/$dir/strings_shizuku.xml"))
        val nodes = doc.documentElement.getElementsByTagName("string")
        return (0 until nodes.length).associate {
            val el = nodes.item(it) as Element
            el.getAttribute("name") to el.textContent.replace("\\n", "\n").replace("\\'", "'")
        }
    }

    private val zh = load("values")
    private val en = load("values-en")

    private fun nameOf(id: Int): String =
        R.string::class.java.fields
            .first { it.getInt(null) == id }
            .name

    private fun zhText(id: Int?): String? = id?.let { zh.getValue(nameOf(it)) }

    private fun enText(id: Int?): String? = id?.let { en.getValue(nameOf(it)) }

    @Test
    fun notRunningTellsUserToStartService() {
        val guidance = ShizukuGate.guidanceRes(ShizukuGate.State.NOT_RUNNING)
        assertEquals(R.string.shizuku_guidance_not_running_title, guidance.title)
        assertTrue(zhText(guidance.title)!!.contains("未运行"))
        // 必须给出可执行动作（打开 Shizuku App 启动），否则用户无从下手
        assertEquals(R.string.shizuku_guidance_not_running_action, guidance.primaryLabel)
        assertEquals("打开 Shizuku", zhText(guidance.primaryLabel))
        assertTrue(zhText(guidance.message)!!.contains("启动"))
    }

    @Test
    fun unauthorizedTellsUserToGrant() {
        val guidance = ShizukuGate.guidanceRes(ShizukuGate.State.UNAUTHORIZED)
        assertEquals(R.string.shizuku_guidance_unauthorized_title, guidance.title)
        assertTrue(zhText(guidance.title)!!.contains("未授权"))
        assertEquals(R.string.shizuku_guidance_unauthorized_action, guidance.primaryLabel)
        assertEquals("请求授权", zhText(guidance.primaryLabel))
        assertTrue(zhText(guidance.message)!!.contains("允许"))
    }

    @Test
    fun notInstalledHasNoFakeAction() {
        val guidance = ShizukuGate.guidanceRes(ShizukuGate.State.NOT_INSTALLED)
        assertEquals(R.string.shizuku_guidance_not_installed_title, guidance.title)
        assertTrue(zhText(guidance.title)!!.contains("安装"))
        // 未安装时不该给一个编造的跳转/下载按钮
        assertNull(guidance.primaryLabel)
        assertTrue(zhText(guidance.message)!!.contains("Shizuku"))
    }

    @Test
    fun eachStateExplainsConsequenceOthersDoNotAllLookSame() {
        // 三态文案必须互不相同：混成一句「Shizuku 未就绪」用户无法判断该装/启动/授权
        val states =
            listOf(
                ShizukuGate.State.NOT_INSTALLED,
                ShizukuGate.State.NOT_RUNNING,
                ShizukuGate.State.UNAUTHORIZED,
            )
        val ids = states.map { ShizukuGate.guidanceRes(it).title }
        assertEquals(ids.size, ids.toSet().size)
        for (lang in listOf(::zhText, ::enText)) {
            val titles = ids.map { lang(it) }
            assertEquals(titles.size, titles.toSet().size)
        }
        // 未运行/未授权都要说明「连接会失败」的后果（否则用户以为能连）
        listOf(
            ShizukuGate.State.NOT_RUNNING,
            ShizukuGate.State.UNAUTHORIZED,
        ).forEach {
            val message = ShizukuGate.guidanceRes(it).message
            assertTrue(zhText(message)!!.contains("失败"))
            assertTrue(enText(message)!!.contains("fail"))
        }
    }

    @Test
    fun readyHasGuidanceObject() {
        val guidance = ShizukuGate.guidanceRes(ShizukuGate.State.READY)
        assertNotNull(guidance)
        assertNull(guidance.primaryLabel)
        assertNull(guidance.message)
    }

    @Test
    fun legacyChineseGuidanceMatchesResources() {
        // 过渡期旧接口（无 Context，中文字面量）必须与资源逐字一致，防止两处文案漂移
        ShizukuGate.State.entries.forEach { state ->
            val legacy = ShizukuGate.guidanceOf(state)
            val res = ShizukuGate.guidanceRes(state)
            assertEquals(state.name, zhText(res.title), legacy.title)
            assertEquals(state.name, zhText(res.message).orEmpty(), legacy.message)
            assertEquals(state.name, zhText(res.primaryLabel), legacy.primaryLabel)
        }
    }

    @Test
    fun fallbackImplementationListCoversOfficialSuiAndPlus() {
        // 兜底清单（权限定义发现的备用路径）：互不相同、官方包名探测首位
        val pkgs = ShizukuGate.KNOWN_IMPLEMENTATIONS
        assertEquals(pkgs.size, pkgs.toSet().size)
        assertEquals("moe.shizuku.privileged.api", pkgs[0]) // Shizuku 官方（探测首位）
        assertTrue(pkgs.contains("moe.shizuku.privilegedapi")) // Sui（root 版）
        assertTrue(pkgs.contains("af.shizuku.plus.api")) // Shizuku+
    }

    @Test
    fun notInstalledGuidanceMentionsAllImplementations() {
        // 未安装引导必须列出三种可选实现，用户才知道 root 机有 Sui 这条路（各语言都要）
        val message = ShizukuGate.guidanceRes(ShizukuGate.State.NOT_INSTALLED).message
        for (text in listOf(zhText(message)!!, enText(message)!!)) {
            assertTrue(text.contains("Sui"))
            assertTrue(text.contains("Shizuku+"))
        }
    }
}
