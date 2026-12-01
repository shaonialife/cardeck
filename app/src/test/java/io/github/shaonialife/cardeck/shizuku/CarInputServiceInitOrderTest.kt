package io.github.shaonialife.cardeck.shizuku

import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

/**
 * 看门狗单飞标记必须是进程级（static）：曾作为实例属性声明在 init 块之后，
 * init 里 startDisplayStateWatchdog() 读到 null → NPE，看门狗从未启动
 * （8T carinput_svc.log 2026-11-28 22:21:09「看门狗启动失败…AtomicBoolean.compareAndSet…null」）。
 */
class CarInputServiceInitOrderTest {
    @Test
    fun watchdogFlagIsStaticSoInitCanUseIt() {
        val field = CarInputServiceImpl::class.java.getDeclaredField("watchdogStarted")
        assertTrue("watchdogStarted 必须是 static（companion），否则 init 中为 null", Modifier.isStatic(field.modifiers))
    }
}
