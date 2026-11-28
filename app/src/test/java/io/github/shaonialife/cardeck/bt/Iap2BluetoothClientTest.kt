package io.github.shaonialife.cardeck.bt

import android.Manifest
import android.app.Application
import android.bluetooth.BluetoothDevice
import android.os.ParcelUuid
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBluetoothDevice
import java.util.UUID

/**
 * 「是否提供配件端 iAP2 服务（…caff）」判定回归：系统 uuids 缓存是 ParcelUuid，
 * 必须比较 `it.uuid`；拿 ParcelUuid 直接 == java.util.UUID 恒为 false，
 * 未选目标车机时会把每台车机都当「无 iAP2 服务」跳过。
 * 用 Robolectric 以获得真实 ParcelUuid 语义（本地 stub 下 equals/getUuid 恒默认值）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class Iap2BluetoothClientTest {
    private val iphoneUuid = UUID.fromString("00000000-deca-fade-deca-deafdecacafe")
    private lateinit var app: Application
    private lateinit var client: Iap2BluetoothClient

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        shadowOf(app).grantPermissions(Manifest.permission.BLUETOOTH_CONNECT)
        client = Iap2BluetoothClient(app, log = {})
    }

    private fun device(
        address: String,
        vararg uuids: UUID,
        sdpStarts: Boolean = false,
    ): BluetoothDevice =
        ShadowBluetoothDevice.newInstance(address).also { device ->
            val shadow = shadowOf(device)
            shadow.setUuids(uuids.map { ParcelUuid(it) }.toTypedArray())
            shadow.setFetchUuidsWithSdpResult(sdpStarts)
        }

    @Test
    fun cachedAccessoryUuid_isDetected() {
        val car = device("A0:56:B2:00:00:01", iphoneUuid, Iap2BluetoothClient.ACCESSORY_IAP2_UUID)

        assertTrue(client.awaitIap2Service(car))
    }

    @Test
    fun onlyAccessoryUuid_isDetected() {
        val car = device("A0:56:B2:00:00:02", Iap2BluetoothClient.ACCESSORY_IAP2_UUID)

        assertTrue(client.awaitIap2Service(car))
    }

    @Test
    fun phoneSideUuidOnly_isNotAccessoryService() {
        val headset = device("A0:56:B2:00:00:03", iphoneUuid)

        assertFalse(client.awaitIap2Service(headset))
    }

    @Test
    fun noUuids_isNotAccessoryService() {
        val unknown = ShadowBluetoothDevice.newInstance("A0:56:B2:00:00:04")
        shadowOf(unknown).setFetchUuidsWithSdpResult(false)

        assertFalse(client.awaitIap2Service(unknown))
    }

    @Test
    fun verdictIsCachedPerAddress() {
        val car = device("A0:56:B2:00:00:05", Iap2BluetoothClient.ACCESSORY_IAP2_UUID)
        assertTrue(client.awaitIap2Service(car))

        shadowOf(car).setUuids(arrayOf(ParcelUuid(iphoneUuid)))
        assertTrue(client.awaitIap2Service(car))
    }
}
