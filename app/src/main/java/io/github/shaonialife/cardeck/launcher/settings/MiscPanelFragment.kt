package io.github.shaonialife.cardeck.launcher.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.SeekBar
import android.widget.TextView
import io.github.shaonialife.cardeck.R
import io.github.shaonialife.cardeck.bt.AutoConnectPrefs

/**
 * 「杂项设置」面板：不属于任何主题域的开关。2026-10-26 从「显示」面板拆出
 * （「上车自动连接」「HID 原始日志」与显示毫无关系，挤在一起误导归类）；
 * 偏好存储位置不变（AutoConnectPrefs / DisplayPrefs），只是入口换了地方。
 */
class MiscPanelFragment : SettingsPanelFragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = inflater.inflate(R.layout.fragment_panel_misc, container, false)

    override fun onViewCreated(view: View) {
        val ctx = requireContext()

        // 上车自动连接（车机蓝牙 ACL 连上时自动拉起会话）：默认开
        val autoConnectOn = view.findViewById<TextView>(R.id.btnAutoConnectOn)
        val autoConnectOff = view.findViewById<TextView>(R.id.btnAutoConnectOff)
        var autoConnectEnabled = AutoConnectPrefs.enabled(ctx)

        fun refreshAutoConnect(enabled: Boolean) {
            autoConnectOn.setBackgroundResource(
                if (enabled) R.drawable.bg_segment_sel else R.drawable.bg_segment,
            )
            autoConnectOn.setTextColor(if (enabled) 0xFFFFFFFF.toInt() else 0xFF8E8E93.toInt())
            autoConnectOff.setBackgroundResource(
                if (enabled) R.drawable.bg_segment else R.drawable.bg_segment_sel,
            )
            autoConnectOff.setTextColor(if (enabled) 0xFF8E8E93.toInt() else 0xFFFFFFFF.toInt())
        }

        refreshAutoConnect(autoConnectEnabled)

        fun applyAutoConnect(enabled: Boolean) {
            if (enabled == autoConnectEnabled) return
            autoConnectEnabled = enabled
            AutoConnectPrefs.setEnabled(ctx, enabled)
            refreshAutoConnect(enabled)
            hostToast(getString(if (enabled) R.string.settings_auto_connect_on else R.string.settings_auto_connect_off))
        }
        autoConnectOn.setOnClickListener { applyAutoConnect(true) }
        autoConnectOff.setOnClickListener { applyAutoConnect(false) }

        // HID 原始日志（键位校准）：默认关；打开后每帧 hidSendReport 写一行 HID-RAW
        val hidRawOn = view.findViewById<TextView>(R.id.btnHidRawOn)
        val hidRawOff = view.findViewById<TextView>(R.id.btnHidRawOff)
        var hidRawEnabled = DisplayPrefs.hidRawLog(ctx)

        fun refreshHidRaw(enabled: Boolean) {
            hidRawOn.setBackgroundResource(
                if (enabled) R.drawable.bg_segment_sel else R.drawable.bg_segment,
            )
            hidRawOn.setTextColor(if (enabled) 0xFFFFFFFF.toInt() else 0xFF8E8E93.toInt())
            hidRawOff.setBackgroundResource(
                if (enabled) R.drawable.bg_segment else R.drawable.bg_segment_sel,
            )
            hidRawOff.setTextColor(if (enabled) 0xFF8E8E93.toInt() else 0xFFFFFFFF.toInt())
        }

        refreshHidRaw(hidRawEnabled)

        fun applyHidRaw(enabled: Boolean) {
            if (enabled == hidRawEnabled) return
            hidRawEnabled = enabled
            DisplayPrefs.setHidRawLog(ctx, enabled)
            refreshHidRaw(enabled)
            hostToast(getString(if (enabled) R.string.settings_hid_raw_on else R.string.settings_hid_raw_off))
        }
        hidRawOn.setOnClickListener { applyHidRaw(true) }
        hidRawOff.setOnClickListener { applyHidRaw(false) }

        // 完整触摸日志（调试车机触摸）：默认关（只出 5s 汇总计数，无坐标）
        val touchFullOn = view.findViewById<TextView>(R.id.btnTouchFullOn)
        val touchFullOff = view.findViewById<TextView>(R.id.btnTouchFullOff)
        var touchFullEnabled = DisplayPrefs.touchFullLog(ctx)

        fun refreshTouchFull(enabled: Boolean) {
            touchFullOn.setBackgroundResource(
                if (enabled) R.drawable.bg_segment_sel else R.drawable.bg_segment,
            )
            touchFullOn.setTextColor(if (enabled) 0xFFFFFFFF.toInt() else 0xFF8E8E93.toInt())
            touchFullOff.setBackgroundResource(
                if (enabled) R.drawable.bg_segment else R.drawable.bg_segment_sel,
            )
            touchFullOff.setTextColor(if (enabled) 0xFF8E8E93.toInt() else 0xFFFFFFFF.toInt())
        }

        refreshTouchFull(touchFullEnabled)

        fun applyTouchFull(enabled: Boolean) {
            if (enabled == touchFullEnabled) return
            touchFullEnabled = enabled
            DisplayPrefs.setTouchFullLog(ctx, enabled)
            refreshTouchFull(enabled)
            hostToast(
                getString(
                    if (enabled) {
                        R.string.settings_touch_full_on
                    } else {
                        R.string.settings_touch_full_off
                    },
                ),
            )
        }
        touchFullOn.setOnClickListener { applyTouchFull(true) }
        touchFullOff.setOnClickListener { applyTouchFull(false) }

        // 音频路由自愈：默认开（会话中采集全零+在播 → 断开抢占的蓝牙音频设备）
        val reclaimOn = view.findViewById<TextView>(R.id.btnAudioReclaimOn)
        val reclaimOff = view.findViewById<TextView>(R.id.btnAudioReclaimOff)
        var reclaimEnabled = DisplayPrefs.audioRouteReclaim(ctx)

        fun refreshReclaim(enabled: Boolean) {
            reclaimOn.setBackgroundResource(
                if (enabled) R.drawable.bg_segment_sel else R.drawable.bg_segment,
            )
            reclaimOn.setTextColor(if (enabled) 0xFFFFFFFF.toInt() else 0xFF8E8E93.toInt())
            reclaimOff.setBackgroundResource(
                if (enabled) R.drawable.bg_segment else R.drawable.bg_segment_sel,
            )
            reclaimOff.setTextColor(if (enabled) 0xFF8E8E93.toInt() else 0xFFFFFFFF.toInt())
        }

        refreshReclaim(reclaimEnabled)

        fun applyReclaim(enabled: Boolean) {
            if (enabled == reclaimEnabled) return
            reclaimEnabled = enabled
            DisplayPrefs.setAudioRouteReclaim(ctx, enabled)
            refreshReclaim(enabled)
            hostToast(getString(if (enabled) R.string.settings_audio_reclaim_on else R.string.settings_audio_reclaim_off))
        }
        reclaimOn.setOnClickListener { applyReclaim(true) }
        reclaimOff.setOnClickListener { applyReclaim(false) }

        // 断开保留虚拟屏（2026-11-10）：意外断开保屏复用 + N 个 60s 重试窗口后销毁；
        // 手动断开始终立即销毁（文案写明）。开关关时重试次数置灰。
        val keepOn = view.findViewById<TextView>(R.id.btnKeepDisplaysOn)
        val keepOff = view.findViewById<TextView>(R.id.btnKeepDisplaysOff)
        val retriesLabel = view.findViewById<TextView>(R.id.retentionRetriesLabel)
        val retriesSeek = view.findViewById<SeekBar>(R.id.retentionRetriesSeek)
        val retriesValue = view.findViewById<TextView>(R.id.retentionRetriesValue)
        val retentionNote = view.findViewById<TextView>(R.id.retentionNote)

        fun refreshKeepDisplays(enabled: Boolean) {
            keepOn.setBackgroundResource(
                if (enabled) R.drawable.bg_segment_sel else R.drawable.bg_segment,
            )
            keepOn.setTextColor(if (enabled) 0xFFFFFFFF.toInt() else 0xFF8E8E93.toInt())
            keepOff.setBackgroundResource(
                if (enabled) R.drawable.bg_segment else R.drawable.bg_segment_sel,
            )
            keepOff.setTextColor(if (enabled) 0xFF8E8E93.toInt() else 0xFFFFFFFF.toInt())
            retriesLabel.alpha = if (enabled) 1f else 0.35f
            retriesSeek.alpha = if (enabled) 1f else 0.35f
            retriesValue.alpha = if (enabled) 1f else 0.35f
            retentionNote.text =
                getString(
                    if (enabled) {
                        R.string.settings_keep_displays_note_on
                    } else {
                        R.string.settings_keep_displays_note_off
                    },
                )
        }

        val savedKeep = DisplayPrefs.keepDisplaysOnUnexpectedDisconnect(ctx)
        val savedRetries = DisplayPrefs.displayRetentionRetries(ctx)
        refreshKeepDisplays(savedKeep)
        retriesSeek.progress = savedRetries - DisplayPrefs.RETENTION_RETRIES_MIN
        retriesValue.text = resources.getQuantityString(R.plurals.settings_retention_retries_value, savedRetries, savedRetries)

        fun applyKeep(enabled: Boolean) {
            if (enabled == DisplayPrefs.keepDisplaysOnUnexpectedDisconnect(ctx)) return
            DisplayPrefs.setKeepDisplaysOnUnexpectedDisconnect(ctx, enabled)
            refreshKeepDisplays(enabled)
            hostToast(
                getString(
                    if (enabled) {
                        R.string.settings_keep_displays_on
                    } else {
                        R.string.settings_keep_displays_off
                    },
                ),
            )
        }
        keepOn.setOnClickListener { applyKeep(true) }
        keepOff.setOnClickListener { applyKeep(false) }
        retriesSeek.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean,
                ) {
                    if (!fromUser) return
                    val retries = progress + DisplayPrefs.RETENTION_RETRIES_MIN
                    retriesValue.text = resources.getQuantityString(R.plurals.settings_retention_retries_value, retries, retries)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    val retries = retriesSeek.progress + DisplayPrefs.RETENTION_RETRIES_MIN
                    DisplayPrefs.setDisplayRetentionRetries(ctx, retries)
                    hostToast(resources.getQuantityString(R.plurals.settings_retention_retries_saved, retries, retries))
                }
            },
        )

        // 断开后保留活动应用横屏（默认开）：teardown 复原（resetAll）对仍在运行的
        // 应用跳过 am compat disable——该命令会立即杀进程，正在导航的应用被打断
        // （2026-11-19 用户要求）。已退出的应用照常复原。
        // （2026-11-21 回归修复：0.1.28.178 移除节流段时脚本误删了本段接线，XML 按钮无监听器）
        val keepOriOn = view.findViewById<TextView>(R.id.btnKeepOriOn)
        val keepOriOff = view.findViewById<TextView>(R.id.btnKeepOriOff)
        val keepOriNote = view.findViewById<TextView>(R.id.keepOriNote)

        fun refreshKeepOri(enabled: Boolean) {
            keepOriOn.setBackgroundResource(
                if (enabled) R.drawable.bg_segment_sel else R.drawable.bg_segment,
            )
            keepOriOn.setTextColor(if (enabled) 0xFFFFFFFF.toInt() else 0xFF8E8E93.toInt())
            keepOriOff.setBackgroundResource(
                if (enabled) R.drawable.bg_segment else R.drawable.bg_segment_sel,
            )
            keepOriOff.setTextColor(if (enabled) 0xFF8E8E93.toInt() else 0xFFFFFFFF.toInt())
            keepOriNote.text =
                getString(
                    if (enabled) {
                        R.string.settings_keep_ori_note_on
                    } else {
                        R.string.settings_keep_ori_note_off
                    },
                )
        }

        val savedKeepOri = DisplayPrefs.keepOrientationForAliveApps(ctx)
        refreshKeepOri(savedKeepOri)

        fun applyKeepOri(enabled: Boolean) {
            if (enabled == DisplayPrefs.keepOrientationForAliveApps(ctx)) return
            DisplayPrefs.setKeepOrientationForAliveApps(ctx, enabled)
            refreshKeepOri(enabled)
            hostToast(
                getString(
                    if (enabled) {
                        R.string.settings_keep_ori_on
                    } else {
                        R.string.settings_keep_ori_off
                    },
                ),
            )
        }
        keepOriOn.setOnClickListener { applyKeepOri(true) }
        keepOriOff.setOnClickListener { applyKeepOri(false) }

        // 音频采集首选链路（默认播放捕获，2026-11-20）：播放捕获（MediaProjection）
        // ↔ REMOTE_SUBMIX（shell 管道直采，接管手机媒体路由）。
        // 首选不可用自动落另一条；下次连接生效（采集在连接时启动）。
        val capProjection = view.findViewById<TextView>(R.id.btnAudioCapProjection)
        val capSubmix = view.findViewById<TextView>(R.id.btnAudioCapSubmix)
        val capNote = view.findViewById<TextView>(R.id.audioCapNote)

        fun refreshAudioCap(preferSubmix: Boolean) {
            capProjection.setBackgroundResource(
                if (preferSubmix) R.drawable.bg_segment else R.drawable.bg_segment_sel,
            )
            capProjection.setTextColor(
                if (preferSubmix) 0xFF8E8E93.toInt() else 0xFFFFFFFF.toInt(),
            )
            capSubmix.setBackgroundResource(
                if (preferSubmix) R.drawable.bg_segment_sel else R.drawable.bg_segment,
            )
            capSubmix.setTextColor(
                if (preferSubmix) 0xFFFFFFFF.toInt() else 0xFF8E8E93.toInt(),
            )
            capNote.text =
                getString(
                    if (preferSubmix) {
                        R.string.settings_audio_cap_note_submix
                    } else {
                        R.string.settings_audio_cap_note_projection
                    },
                )
        }

        val savedCap = DisplayPrefs.audioCapturePreferSubmix(ctx)
        refreshAudioCap(savedCap)

        fun applyAudioCap(preferSubmix: Boolean) {
            if (preferSubmix == DisplayPrefs.audioCapturePreferSubmix(ctx)) return
            DisplayPrefs.setAudioCapturePreferSubmix(ctx, preferSubmix)
            refreshAudioCap(preferSubmix)
            hostToast(
                getString(
                    if (preferSubmix) {
                        R.string.settings_audio_cap_submix_toast
                    } else {
                        R.string.settings_audio_cap_projection_toast
                    },
                ),
            )
        }
        capProjection.setOnClickListener { applyAudioCap(false) }
        capSubmix.setOnClickListener { applyAudioCap(true) }
    }
}
