package io.github.shaonialife.cardeck.bt

import io.github.shaonialife.cardeck.bt.AutoStopPolicy.Decision
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * 「下车自动结束」回归：从未建立 CarPlay 的会话（RFCOMM 重试中）不能被
 * 自身失败引起的 ACL_DISCONNECTED 掐掉（BMW G11 实测 ~1s 被收摊）。
 */
class AutoStopPolicyTest {
    @Before
    fun setUp() {
        AutoStopPolicy.onConnectionStarted()
    }

    @Test
    fun aclDropBeforeCarPlayEstablished_keepsSessionRunning() {
        // 手动启动 → RFCOMM 失败 → ACL 断开
        assertEquals(Decision.IGNORE_NOT_ESTABLISHED, AutoStopPolicy.decide(sessionRunning = true))
    }

    @Test
    fun repeatedAclFlapBeforeEstablished_neverStops() {
        repeat(5) {
            assertEquals(Decision.IGNORE_NOT_ESTABLISHED, AutoStopPolicy.decide(sessionRunning = true))
        }
    }

    @Test
    fun aclDropAfterCarPlayEstablished_stopsSession() {
        AutoStopPolicy.onCarPlayEstablished()

        assertEquals(Decision.STOP_SESSION, AutoStopPolicy.decide(sessionRunning = true))
    }

    @Test
    fun newConnectionRound_resetsEstablished() {
        AutoStopPolicy.onCarPlayEstablished()
        AutoStopPolicy.onConnectionStarted()

        assertEquals(Decision.IGNORE_NOT_ESTABLISHED, AutoStopPolicy.decide(sessionRunning = true))
    }

    @Test
    fun noSession_stopsIdleService() {
        assertEquals(Decision.STOP_IDLE_SERVICE, AutoStopPolicy.decide(sessionRunning = false))
        AutoStopPolicy.onCarPlayEstablished()
        assertEquals(Decision.STOP_IDLE_SERVICE, AutoStopPolicy.decide(sessionRunning = false))
    }
}
