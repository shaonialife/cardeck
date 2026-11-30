package io.github.shaonialife.cardeck.shizuku

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Shell.exec 走 `sh -c <cmd>`：组件名里的 `$`（内部类/activity-alias，如
 * `Shell$HomeActivity`）不加引号会被 sh 当变量展开成空串 → `am start` 报
 * START_CLASS_NOT_FOUND（-92）。2026-11-28 G11 实测 YouTube（Morphe）启动 ok=false。
 */
class ShellQuoteTest {
    private fun roundTripThroughSh(raw: String): String {
        val p = ProcessBuilder("sh", "-c", "printf '%s' ${shellQuote(raw)}").redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        p.waitFor()
        return out
    }

    @Test
    fun dollarInnerClassSurvivesSh() {
        val c = "app.morphe.android.youtube/com.google.android.youtube.app.honeycomb.Shell\$HomeActivity"
        assertEquals(c, roundTripThroughSh(c))
    }

    @Test
    fun singleQuoteAndSpacesSurviveSh() {
        val s = "a b'c\"d\$e`f`"
        assertEquals(s, roundTripThroughSh(s))
    }

    @Test
    fun amStartCommandQuotesComponent() {
        val cmd = amStartCommand("p/c.Shell\$Home", displayId = 11, extraArgs = "-f 0x18000000")
        assertEquals("am start -n 'p/c.Shell\$Home' --display 11 -f 0x18000000", cmd)
    }

    @Test
    fun amStartCommandWithoutExtras() {
        val cmd = amStartCommand("com.spotify.music/.MainActivity", displayId = 3)
        assertEquals("am start -n 'com.spotify.music/.MainActivity' --display 3", cmd)
        assertTrue(cmd.trimEnd() == cmd)
    }
}
