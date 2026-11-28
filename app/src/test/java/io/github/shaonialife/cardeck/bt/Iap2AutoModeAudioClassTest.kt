package io.github.shaonialife.cardeck.bt

import android.Manifest
import android.app.Application
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.os.ParcelUuid
import androidx.test.core.app.ApplicationProvider
import io.github.shaonialife.cardeck.bt.Iap2BluetoothClient.AutoModeSkip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBluetoothDevice

/**
 * 自动模式候选闸门：MFi 耳机（Sony WH-1000XM4、B&W Px8 实测 SDP 同样带 …caff）
 * 不能被当成车机——否则会被断开 HFP/A2DP 并反复 RFCOMM。车机（Handsfree /
 * Car-Audio 类）必须保留。CoD 取自 S24 Ultra `dumpsys bluetooth_manager` 实测值。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class Iap2AutoModeAudioClassTest {
    private lateinit var client: Iap2BluetoothClient
    private var nextAddress = 0

    @Before
    fun setUp() {
        val app: Application = ApplicationProvider.getApplicationContext()
        shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT)
        client = Iap2BluetoothClient(app, log = {})
    }

    /** BluetoothClass(int) 是隐藏构造，Robolectric 下用反射。 */
    private fun cod(value: Int): BluetoothClass =
        BluetoothClass::class.java
            .getDeclaredConstructor(Int::class.javaPrimitiveType)
            .apply { isAccessible = true }
            .newInstance(value)

    private fun deviceWithCaff(classOfDevice: Int?): BluetoothDevice =
        ShadowBluetoothDevice.newInstance("A0:56:B2:00:01:%02X".format(nextAddress++)).also { device ->
            val shadow = shadowOf(device)
            shadow.setUuids(arrayOf(ParcelUuid(Iap2BluetoothClient.ACCESSORY_IAP2_UUID)))
            shadow.setFetchUuidsWithSdpResult(false)
            if (classOfDevice != null) shadow.setBluetoothClass(cod(classOfDevice))
        }

    @Test
    fun sonyWh1000xm4_wearableHeadset_isSkipped() {
        assertEquals(AutoModeSkip.AUDIO_DEVICE, client.autoModeSkipReason(deviceWithCaff(0x240404)))
    }

    @Test
    fun bwPx8_headphones_isSkipped() {
        assertEquals(AutoModeSkip.AUDIO_DEVICE, client.autoModeSkipReason(deviceWithCaff(0x240418)))
    }

    @Test
    fun loudspeakerAndPortableAudio_areSkipped() {
        assertEquals(AutoModeSkip.AUDIO_DEVICE, client.autoModeSkipReason(deviceWithCaff(0x240414)))
        assertEquals(AutoModeSkip.AUDIO_DEVICE, client.autoModeSkipReason(deviceWithCaff(0x24041C)))
    }

    @Test
    fun bmwHandsfreeClasses_stayCandidates() {
        assertNull(client.autoModeSkipReason(deviceWithCaff(0x760408))) // BMW 16187 u. a.
        assertNull(client.autoModeSkipReason(deviceWithCaff(0x660408))) // BMW 83593 (G11)
    }

    @Test
    fun carAudioClass_staysCandidate() {
        assertNull(client.autoModeSkipReason(deviceWithCaff(0x740420))) // BMW 14025 / My VW
    }

    @Test
    fun unknownClass_staysCandidate() {
        assertNull(client.autoModeSkipReason(deviceWithCaff(null)))
    }

    @Test
    fun carWithoutIap2_stillSkippedForMissingService() {
        val car =
            ShadowBluetoothDevice.newInstance("A0:56:B2:00:02:01").also {
                shadowOf(it).setFetchUuidsWithSdpResult(false)
                shadowOf(it).setBluetoothClass(cod(0x760408))
            }
        assertEquals(AutoModeSkip.NO_IAP2_SERVICE, client.autoModeSkipReason(car))
    }

    @Test
    fun personalAudioClassification_byDeviceClass() {
        listOf(0x404, 0x410, 0x414, 0x418, 0x41C, 0x428).forEach {
            assertTrue("0x${it.toString(16)}", Iap2BluetoothClient.isPersonalAudioDevice(it))
        }
        listOf(0x400, 0x408, 0x420, 0x200, 0x0, null).forEach {
            assertFalse("$it", Iap2BluetoothClient.isPersonalAudioDevice(it))
        }
    }
}
