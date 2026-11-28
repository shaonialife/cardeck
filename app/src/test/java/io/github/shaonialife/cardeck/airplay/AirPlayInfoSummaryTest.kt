package io.github.shaonialife.cardeck.airplay

import io.github.shaonialife.cardeck.iap2.Iap2SenderSession
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * /info 事件摘要回归（keys.next() 每轮调用两次 → 键值错位 / 奇数键时静默抛
 * NoSuchElementException；嵌套 JSONObject/JSONArray 未转 Map/List → displays/modes/
 * audioFormats 分支全部跳过）。
 */
class AirPlayInfoSummaryTest {
    private val logs = mutableListOf<String>()

    private fun link(): AirPlayLink =
        AirPlayLink(
            Iap2SenderSession.CarPlayEndpoint(
                ssid = "test",
                passphrase = "",
                channel = 0,
                securityType = 0,
                airPlayPort = 0,
                deviceIdentifier = null,
                publicKey = null,
                sourceVersion = null,
                ipAddresses = listOf("127.0.0.1"),
            ),
            log = { logs += it },
            context = null,
        )

    private fun line(prefix: String): String =
        logs.firstOrNull { it.startsWith(prefix) } ?: error("缺少日志 '$prefix'，实际：\n" + logs.joinToString("\n"))

    @Test
    fun evenKeyCount_allFieldsLoggedWithCorrectValues() {
        link().logInfoEvent(JSONObject("""{"type":"info","name":"N","model":"M","deviceID":"D"}"""))

        val fields = line("AIRPLAY: /info 顶层字段")
        assertTrue(fields, fields.startsWith("AIRPLAY: /info 顶层字段(4)="))
        listOf("type:", "name:", "model:", "deviceID:").forEach { assertTrue(fields, fields.contains(it)) }
        assertTrue(line("AIRPLAY: /info 摘要").contains("name=N model=M deviceID=D"))
    }

    @Test
    fun oddKeyCount_doesNotAbortSilently() {
        link().logInfoEvent(
            JSONObject("""{"type":"info","name":"N","model":"M","deviceID":"D","extra":7,"features":123}"""),
        )

        assertTrue(line("AIRPLAY: /info 顶层字段").startsWith("AIRPLAY: /info 顶层字段(6)="))
        val summary = line("AIRPLAY: /info 摘要")
        assertTrue(summary, summary.contains("name=N model=M deviceID=D features=0x7b"))
    }

    @Test
    fun nestedDisplaysAreLogged() {
        // 合成测试值，不是实测车机数据
        link().logInfoEvent(
            JSONObject(
                """{"type":"info","name":"N","displays":[{"widthPixels":1280,"heightPixels":480,"maxFPS":60}]}""",
            ),
        )

        val kv = line("AIRPLAY: /info displays[0] 键值=")
        assertTrue(kv, kv.contains("widthPixels=1280"))
        assertTrue(kv, kv.contains("heightPixels=480"))
    }

    @Test
    fun audioFormatsAndLatenciesAreLogged() {
        link().logInfoEvent(
            JSONObject(
                """{"type":"info","audioFormats":[{"type":100,"audioType":"default","audioOutputFormats":32768,"audioInputFormats":0}],""" +
                    """"audioLatencies":[{"type":100,"audioType":"default","inputLatencyMicros":0,"outputLatencyMicros":50000}]}""",
            ),
        )

        assertTrue(line("AIRPLAY: audioFormat[0]").contains("output=0x8000"))
        assertTrue(line("AIRPLAY: audioLatency[0]").contains("out=50000"))
    }

    @Test
    fun modesInitialiseState() {
        val link = link()
        link.logInfoEvent(
            JSONObject("""{"type":"info","modes":{"phoneCall":false,"speechActive":true,"screenBorrowed":false}}"""),
        )
        assertEquals(AirPlayLink.ModesState(false, true, false), link.modesState)

        link.logInfoEvent(
            JSONObject("""{"type":"info","modes":{"phoneCall":false,"speechActive":false,"screenBorrowed":false}}"""),
        )
        assertFalse(link.modesState.busy)
    }

    @Test
    fun emptyArraysAndMissingFieldsDoNotAbort() {
        link().logInfoEvent(JSONObject("""{"type":"info","displays":[],"audioFormats":[]}"""))

        assertTrue(line("AIRPLAY: /info 摘要").contains("name=null"))
    }
}
