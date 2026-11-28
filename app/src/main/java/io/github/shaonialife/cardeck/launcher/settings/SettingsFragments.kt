package io.github.shaonialife.cardeck.launcher.settings

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.annotation.StringRes
import io.github.shaonialife.cardeck.R
import io.github.shaonialife.cardeck.SessionController
import io.github.shaonialife.cardeck.launcher.AppIcons
import io.github.shaonialife.cardeck.launcher.DashCardPrefs
import io.github.shaonialife.cardeck.launcher.DashSplitPrefs
import io.github.shaonialife.cardeck.launcher.DefaultMapPrefs
import io.github.shaonialife.cardeck.launcher.DesktopApps
import io.github.shaonialife.cardeck.launcher.DockPrefs
import io.github.shaonialife.cardeck.launcher.VirtualLauncher
import io.github.shaonialife.cardeck.launcher.settings.AppRowsAdapter.AppHolder
import io.github.shaonialife.cardeck.ui.DarkMessageDialog
import io.github.shaonialife.cardeck.ui.ScreenDimmer
import io.github.shaonialife.cardeck.ui.WallpaperStore
import io.github.shaonialife.cardeck.util.Bg

/**
 * 车机设置内容面板（Fragment 化）：车机 SettingsActivity 双栏右栏、
 * 手机侧二级菜单页共用同一套面板实例，逻辑零拷贝。
 */

/**
 * 「管理桌面应用」面板（2026-11-18 起**并入「应用横屏」**，原独立面板已删）：
 * 共用同一个应用列表，每行两个勾选框——「横屏」（强制横屏覆盖）+「桌面」（显示到
 * 车机桌面），列表上方表头对应两列文案。合并动机：两个名单本来就是按应用逐个勾，
 * 分在两个菜单要重复找同一应用两遍。
 */
class DesktopPanelFragment : SettingsPanelFragment() {
    private var countText: TextView? = null
    private var selected: MutableSet<String> = mutableSetOf()
    private lateinit var adapter: DesktopAdapter
    private lateinit var panelView: View

    /**
     * 系统侧真正开着横屏覆盖的包集合（面板打开时后台查一次，行绑定只做内存查表——
     * `dumpsys platform_compat` 单次约 30ms/36KB，绝不可每行一次）。
     * 行内开关点击就地更新，避免重查。
     */
    private var systemOn: Set<String> = emptySet()
    private var systemStateLoaded = false

    /**
     * 本机是否支持「强制横屏」——null = 探测中。
     *
     * 两个 ChangeId 是 OEM 定制项（AOSP 标准表里没有）：荣耀 Android 15 注册了，
     * 红米 Android 13 没注册。不支持时「横屏」列置灰并给出原因，否则用户会反复点开关、
     * 每次只得到失败提示（2026-10-18 实测）。桌面勾选不受影响。
     */
    private var supported: Boolean? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = inflater.inflate(R.layout.fragment_panel_desktop, container, false)

    override fun onViewCreated(view: View) {
        panelView = view
        countText = view.findViewById(R.id.settingsCount)
        adapter = DesktopAdapter()
        // 应用清单就绪后重算横幅（首帧 apps 为空，全部会被误判成「不在列表」）
        setupAppList(view, R.id.appList, R.id.appListIndex, adapter) {
            selected.clear()
            selected += DesktopApps.selected(requireContext(), apps)
            updateCount()
            updateOrphanBanner()
        }
        // 能力探测：一次 dumpsys（约 30ms，结果进程内缓存），与系统状态查询并行
        Bg.run("orientation-capability") {
            val ok = AppOrientationCompat.changeIdsRegistered()
            activity?.runOnUiThread {
                if (!isAdded || isDetached) return@runOnUiThread
                supported = ok
                applyCapabilityState()
            }
        }
        Bg.run("orientation-system-state") {
            val state = AppOrientationCompat.systemEnabled()
            activity?.runOnUiThread {
                if (!isAdded || isDetached) return@runOnUiThread
                systemOn = state
                systemStateLoaded = true
                adapter.notifyDataSetChanged()
                updateOrphanBanner()
            }
        }
    }

    private fun updateCount() {
        countText?.text = getString(R.string.settings_desktop_selected_count, selected.size)
    }

    private fun toggleDesktop(
        entry: VirtualLauncher.AppEntry,
        checked: Boolean,
    ) {
        val key = entry.component.flattenToString()
        if (checked) selected.add(key) else selected.remove(key)
        DesktopApps.save(requireContext(), selected)
        updateCount()
        hostToast(
            getString(
                if (checked) R.string.settings_desktop_added else R.string.settings_desktop_removed,
                entry.label,
            ),
        )
        // 行分组按桌面勾选重排（在桌面组 ⇄ 不在桌面组），必须整表刷新
        adapter.notifyDataSetChanged()
    }

    /**
     * 按能力探测结果调整「横屏」列：不支持时显示横幅、表头与各行横屏勾选框置灰
     * （置灰而非隐藏：用户能看到「这台机器做不到」，而不是面对一个消失的功能猜测原因；
     * 文案说明是 ROM 缺项、换机型才能生效，避免误以为是 Shizuku 问题）。
     */
    private fun applyCapabilityState() {
        if (!::panelView.isInitialized) return
        val banner = panelView.findViewById<TextView>(R.id.oriUnsupportedBanner) ?: return
        val headerLabel = panelView.findViewById<TextView>(R.id.oriHeaderLabel)
        if (supported != false) {
            banner.visibility = View.GONE
            headerLabel?.alpha = 1f
        } else {
            banner.visibility = View.VISIBLE
            banner.text =
                getString(
                    R.string.settings_ori_unsupported_banner,
                    android.os.Build.VERSION.RELEASE,
                    android.os.Build.VERSION.SDK_INT,
                )
            headerLabel?.alpha = 0.38f
        }
        // 各行横屏勾选框的置灰在 bind 里按 supported 判定，整表刷新一次
        adapter.notifyDataSetChanged()
    }

    /**
     * 面板外横屏残留（清单里点不到、系统侧却开着覆盖的键）横幅：点击弹窗确认后清理。
     * 包括两类：已卸载应用（覆盖只在 rawOverrides 可见）、以及历史脏数据里的
     * `包/组件` 键——这些在应用列表里都没有对应行，行内小字覆盖不到。
     */
    private fun updateOrphanBanner() {
        if (!::panelView.isInitialized) return
        val banner = panelView.findViewById<TextView>(R.id.oriOrphanBanner) ?: return
        // 应用清单未就绪时先不判定：apps 为空会让所有已开启覆盖都「看起来像列表外残留」
        // （列表真正装载后 onAppsReady 会再调一次）
        if (apps.isEmpty()) return
        val known = apps.map { it.component.packageName }.toSet()
        val orphans = systemOn.filter { it !in known }.sorted()
        if (orphans.isEmpty()) {
            banner.visibility = View.GONE
            return
        }
        banner.visibility = View.VISIBLE
        // 组件键（含 /）很长：显示时截到包名部分，完整键留给弹窗
        val summary =
            orphans.take(3).joinToString(getString(R.string.settings_ori_orphan_separator)) { it.substringBefore('/') } +
                if (orphans.size > 3) getString(R.string.settings_ori_orphan_more, orphans.size) else ""
        banner.text = getString(R.string.settings_ori_orphan_banner, orphans.size, summary)
        banner.setOnClickListener {
            val host = activity ?: return@setOnClickListener
            DarkMessageDialog.show(
                activity = host,
                title = getString(R.string.settings_ori_clear_title),
                message =
                    getString(
                        R.string.settings_ori_orphan_dialog_message,
                        orphans.joinToString("\n") { "· $it" },
                    ),
                actions =
                    listOf(
                        DarkMessageDialog.Action(getString(R.string.settings_action_cancel)) {},
                        DarkMessageDialog.Action(getString(R.string.settings_action_clear), DarkMessageDialog.Emphasis.DANGER) {
                            Bg.run("orientation-orphan-clear") {
                                val cleared = orphans.count { AppOrientationCompat.clearSystemOnly(it) }
                                activity?.runOnUiThread {
                                    if (!isAdded || isDetached) return@runOnUiThread
                                    hostToast(getString(R.string.settings_ori_orphan_cleared, cleared, orphans.size))
                                    systemOn = systemOn - orphans.toSet()
                                    adapter.notifyDataSetChanged()
                                    updateOrphanBanner()
                                }
                            }
                        },
                    ),
            )
        }
    }

    private inner class DesktopAdapter : AppRowsAdapter(this@DesktopPanelFragment, R.layout.item_app_manage, { apps }) {
        override fun onCreateAppHolder(row: View): AppHolder = ManageHolder(row)
    }

    private inner class ManageHolder(
        private val row: View,
    ) : AppHolder(row) {
        private val icon: ImageView = row.findViewById(R.id.manageIcon)
        private val name: TextView = row.findViewById(R.id.manageName)
        private val hint: TextView = row.findViewById(R.id.manageHint)
        private val oriCheck: ImageView = row.findViewById(R.id.manageOriCheck)
        private val desktopCheck: ImageView = row.findViewById(R.id.manageDesktopCheck)
        private lateinit var entry: VirtualLauncher.AppEntry

        /** 横屏勾选的显示状态（乐观更新的事实源，失败回滚）。 */
        private var oriShown = false

        override fun bind(entry: VirtualLauncher.AppEntry) {
            this.entry = entry
            val key = entry.component.flattenToString()
            val iconPx = (30 * resources.displayMetrics.density).toInt()
            icon.setImageBitmap(AppIcons.rounded(entry.icon, iconPx))
            name.text = entry.label

            // ---- 桌面列：勾选状态即事实源，点行或点勾选框都是取反 ----
            refreshDesktop(key in selected)

            // ---- 横屏列：界面勾选状态即事实源（点击 = 取反当前显示状态，不重新读
            //      偏好，避免读值失真导致方向算反——实测「取消」会变成再次「启用」）----
            oriShown = AppOrientationCompat.isEnabled(requireContext(), entry.component.packageName)
            // 本机不支持（ROM 未注册 ChangeId）：横屏列置灰不可点（点击时也拦截）
            oriCheck.alpha = if (supported == false) 0.38f else 1f
            refreshOri(oriShown)

            oriCheck.setOnClickListener {
                // 能力探测已判死：直接忽略点击，不再发起注定失败的 shell 往返
                if (supported == false) return@setOnClickListener
                // **异步**：setEnabled 内部是 2 次 shell（各 4s 超时，最坏 8s），
                // 直接同步调用会把点击回调所在的主线程卡到 ANR。
                val target = !oriShown
                oriShown = target
                refreshOri(target) // 立即回显（乐观更新），失败时回滚
                val boundEntry = entry
                val boundPkg = boundEntry.component.packageName
                AppOrientationCompat.setEnabledAsync(requireContext(), boundPkg, target) { result ->
                    if (!isAdded || isDetached) return@setEnabledAsync
                    // 系统侧缓存就地更新（写入已同步完成，无需重查 dumpsys）——
                    // 面板级状态，即使本 Holder 已复用绑定到别的应用也要更新
                    when (result) {
                        AppOrientationCompat.WriteResult.OK ->
                            systemOn = if (target) systemOn + boundPkg else systemOn - boundPkg

                        else -> Unit
                    }
                    // 桌面勾选会触发整表重排（行分组按桌面勾选变化），本 Holder 可能
                    // 已绑定到别的应用——身份不符就不再刷新行 UI（新 bind 会按偏好重读）
                    if (entry.component != boundEntry.component) return@setEnabledAsync
                    when (result) {
                        AppOrientationCompat.WriteResult.OK -> {
                            refreshOri(target)
                            // am compat 写入即生效：系统当场杀掉目标应用，返回时按新方向重启
                            // （2026-10-15 实测：enable/disable 后 pid 立即消失）。旧的「查活 +
                            // 询问是否结束」流程问的是已被系统杀掉的应用，pidof 又与击杀竞态、
                            // 提示时对时错（「未在运行」误导），整体移除、如实告知即可。
                            hostToast(
                                getString(
                                    if (target) R.string.settings_ori_toggled_on else R.string.settings_ori_toggled_off,
                                    entry.label,
                                ),
                            )
                        }

                        AppOrientationCompat.WriteResult.UNSUPPORTED -> {
                            oriShown = !target
                            refreshOri(oriShown)
                            supported = false
                            applyCapabilityState()
                            hostToast(
                                getString(
                                    if (AppOrientationCompat.changeIdsRegistered()) {
                                        R.string.settings_ori_user_build_restricted
                                    } else {
                                        R.string.settings_ori_unsupported_toast
                                    },
                                ),
                            )
                        }

                        AppOrientationCompat.WriteResult.FAILED -> {
                            oriShown = !target
                            refreshOri(oriShown)
                            hostToast(getString(R.string.settings_ori_write_failed))
                        }
                    }
                }
            }

            // 行点击 = 桌面勾选（本面板的主操作）；横屏勾选框有自己的点击
            fun toggleDesktopFromRow() {
                toggleDesktop(entry, key !in selected)
            }
            row.setOnClickListener { toggleDesktopFromRow() }
            desktopCheck.setOnClickListener { toggleDesktopFromRow() }
        }

        private fun refreshDesktop(checked: Boolean) {
            desktopCheck.setImageResource(
                if (checked) R.drawable.bg_checkbox_on else R.drawable.bg_checkbox_off,
            )
        }

        private fun pkg() = entry.component.packageName

        /**
         * 横屏勾选框 + 系统侧状态小字。三种状态：
         *   勾选开 + 系统开 → 灰字「已开启横屏」（正常；断开后是否保留取决于
         *                     杂项设置「断开后保留应用横屏」——不写死「会话期间」）
         *   勾选关 + 系统开 → 红字高亮「系统残留：横屏仍在生效，点击清除」（异常，可点清除）
         *   其它            → 隐藏（勾选框本身已表达偏好，不制造噪音）
         */
        private fun refreshOri(enabled: Boolean) {
            oriCheck.setImageResource(
                if (enabled) R.drawable.bg_checkbox_on else R.drawable.bg_checkbox_off,
            )
            val onSystem = systemStateLoaded && pkg() in systemOn
            when {
                onSystem && enabled -> {
                    hint.text = getString(R.string.settings_ori_hint_enabled)
                    hint.setTextColor(0xFF8E8E93.toInt())
                    hint.visibility = View.VISIBLE
                    hint.setOnClickListener(null)
                    hint.isClickable = false
                }

                onSystem -> {
                    hint.text = getString(R.string.settings_ori_hint_residual)
                    hint.setTextColor(0xFFFF6B6B.toInt())
                    hint.visibility = View.VISIBLE
                    hint.isClickable = true
                    // 只清系统侧覆盖、不动偏好（偏好本来就是关的）；弹窗提示会重启应用
                    hint.setOnClickListener {
                        val host = activity ?: return@setOnClickListener
                        DarkMessageDialog.show(
                            activity = host,
                            title = getString(R.string.settings_ori_clear_title),
                            message = getString(R.string.settings_ori_row_clear_message, entry.label),
                            actions =
                                listOf(
                                    DarkMessageDialog.Action(getString(R.string.settings_action_cancel)) {},
                                    DarkMessageDialog.Action(
                                        getString(R.string.settings_action_clear),
                                        DarkMessageDialog.Emphasis.DANGER,
                                    ) {
                                        Bg.run("orientation-row-clear") {
                                            val ok = AppOrientationCompat.clearSystemOnly(pkg())
                                            activity?.runOnUiThread {
                                                if (!isAdded || isDetached) return@runOnUiThread
                                                if (ok) {
                                                    systemOn = systemOn - pkg()
                                                    refreshOri(oriShown)
                                                    hostToast(getString(R.string.settings_ori_row_cleared, entry.label))
                                                } else {
                                                    hostToast(getString(R.string.settings_ori_row_clear_failed))
                                                }
                                            }
                                        }
                                    },
                                ),
                        )
                    }
                }

                else -> {
                    hint.visibility = View.GONE
                    hint.setOnClickListener(null)
                }
            }
        }
    }
}

class DockPanelFragment : SettingsPanelFragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = inflater.inflate(R.layout.fragment_panel_dock, container, false)

    override fun onViewCreated(view: View) {
        val scrimSeek = view.findViewById<SeekBar>(R.id.dockScrimSeek)
        val scrimValue = view.findViewById<TextView>(R.id.dockScrimValue)
        val blurSeek = view.findViewById<SeekBar>(R.id.dockBlurSeek)
        val blurValue = view.findViewById<TextView>(R.id.dockBlurValue)
        // 栏宽度（50%–100%，步进 5；**下次连接起效**——与上方 scrim/blur 的
        // 实时生效不同：dock 虚拟屏的像素尺寸/密度按会话建立时的偏好创建）
        val widthSeek = view.findViewById<SeekBar>(R.id.dockWidthSeek)
        val widthValue = view.findViewById<TextView>(R.id.dockWidthValue)
        val savedWidth = DockPrefs.widthPercent(requireContext())
        widthSeek.progress = (savedWidth - DockPrefs.WIDTH_MIN) / DockPrefs.WIDTH_STEP
        widthValue.text = "$savedWidth%"
        widthSeek.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean,
                ) {
                    if (!fromUser) return
                    widthValue.text = "${DockPrefs.WIDTH_MIN + progress * DockPrefs.WIDTH_STEP}%"
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    val percent =
                        DockPrefs.WIDTH_MIN + widthSeek.progress * DockPrefs.WIDTH_STEP
                    DockPrefs.setWidthPercent(requireContext(), percent)
                    hostToast(getString(R.string.settings_dock_width_saved, percent))
                }
            },
        )

        scrimSeek.progress =
            DockPrefs
                .scrimOpacity(requireContext())
        scrimValue.text = "${scrimSeek.progress}%"
        scrimSeek.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    value: Int,
                    fromUser: Boolean,
                ) {
                    if (!fromUser) return
                    scrimValue.text = "$value%"
                    DockPrefs
                        .setScrimOpacity(requireContext(), value)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            },
        )

        blurSeek.progress =
            DockPrefs
                .blur(requireContext())
        blurValue.text = "${blurSeek.progress}%"
        blurSeek.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    value: Int,
                    fromUser: Boolean,
                ) {
                    if (!fromUser) return
                    blurValue.text = "$value%"
                    DockPrefs
                        .setBlur(requireContext(), value)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            },
        )
    }
}

/**
 * 「仪表盘」面板（原「默认地图」，2026-11-07 扩展）：默认地图单选（现状不动）+
 * 右侧卡片模式——音乐卡片（默认）或「固定应用」（独立虚拟屏 CarPlayPinned 承载的
 * 指定应用，密度=手机侧）。固定应用切换实时生效（[VirtualLauncher.applyDashCardChanged]）；
 * 所选应用被卸载时解析失败 → 自然回退音乐卡片（面板显示音乐卡片选中，存储保留）。
 */
class DashboardPanelFragment : SettingsPanelFragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = inflater.inflate(R.layout.fragment_panel_map, container, false)

    override fun onViewCreated(view: View) {
        buildMapSection(view.findViewById(R.id.mapOptions))
        buildCardSection(view.findViewById(R.id.cardOptions))
        buildRatioSection(view)
        buildTapSection(view)
    }

    /**
     * 左右卡片比例（2026-11-20）：自由（车机侧拖把手，现状）/ 固定（拖动条控制，
     * 松手才生效）。固定范围 = 分屏拖拽同款 20%~80%（seek 0..60 ↔ 0.2..0.8，步进 1%）。
     */
    private fun buildRatioSection(view: View) {
        val ctx = requireContext()
        val freeBtn = view.findViewById<TextView>(R.id.btnRatioFree)
        val fixedBtn = view.findViewById<TextView>(R.id.btnRatioFixed)
        val seekRow = view.findViewById<View>(R.id.ratioSeekRow)
        val seek = view.findViewById<SeekBar>(R.id.ratioSeek)
        val value = view.findViewById<TextView>(R.id.ratioValue)
        val note = view.findViewById<TextView>(R.id.ratioNote)

        fun segmentStyle(selected: Boolean): Pair<Int, Int> =
            if (selected) {
                R.drawable.bg_segment_sel to 0xFFFFFFFF.toInt()
            } else {
                R.drawable.bg_segment to 0xFF8E8E93.toInt()
            }

        fun percentText(fraction: Float): String = "${(fraction * 100).toInt()}%"

        fun refreshMode() {
            val fixed = DashSplitPrefs.fixedMode(ctx)
            val (bgFree, tcFree) = segmentStyle(!fixed)
            freeBtn.setBackgroundResource(bgFree)
            freeBtn.setTextColor(tcFree)
            val (bgFixed, tcFixed) = segmentStyle(fixed)
            fixedBtn.setBackgroundResource(bgFixed)
            fixedBtn.setTextColor(tcFixed)
            seekRow.visibility = if (fixed) View.VISIBLE else View.GONE
            note.text =
                getString(
                    if (fixed) {
                        R.string.settings_ratio_note_fixed
                    } else {
                        R.string.settings_ratio_note_free
                    },
                )
        }

        fun refreshSeek() {
            val fraction = DashSplitPrefs.fixedFraction(ctx)
            seek.progress =
                ((fraction - VirtualLauncher.DASH_SPLIT_MIN_FRACTION) / 0.01f).toInt().coerceIn(0, seek.max)
            value.text = percentText(fraction)
        }

        freeBtn.setOnClickListener {
            if (!DashSplitPrefs.fixedMode(ctx)) return@setOnClickListener
            DashSplitPrefs.setFixedMode(ctx, false)
            VirtualLauncher.applyDashSplitMode(ctx)
            refreshMode()
            hostToast(getString(R.string.settings_ratio_free_toast))
        }
        fixedBtn.setOnClickListener {
            if (DashSplitPrefs.fixedMode(ctx)) return@setOnClickListener
            DashSplitPrefs.setFixedMode(ctx, true)
            VirtualLauncher.applyDashSplitMode(ctx)
            refreshMode()
            refreshSeek()
            hostToast(getString(R.string.settings_ratio_fixed_toast))
        }
        seek.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean,
                ) {
                    if (!fromUser) return
                    value.text = percentText(VirtualLauncher.DASH_SPLIT_MIN_FRACTION + progress * 0.01f)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    // 松手才落盘+生效（用户要求）；应用立即 resize（仪表盘可见时）
                    val fraction =
                        VirtualLauncher
                            .clampDashSplitFraction(
                                VirtualLauncher.DASH_SPLIT_MIN_FRACTION + seek.progress * 0.01f,
                            )
                    DashSplitPrefs.setFixedFraction(ctx, fraction)
                    VirtualLauncher.applyFixedDashSplitFraction(ctx, fraction)
                    value.text = percentText(fraction)
                    hostToast(getString(R.string.settings_ratio_applied, percentText(fraction)))
                }
            },
        )

        refreshMode()
        refreshSeek()
    }

    /**
     * 点击地图卡片是否进入全屏（2026-11-21）：是（默认）=轻点地图卡片进入全屏地图
     * （现状）；否=轻点不切全屏，仅操作卡片内地图（平移/缩放不受影响）。
     */
    private fun buildTapSection(view: View) {
        val ctx = requireContext()
        val yesBtn = view.findViewById<TextView>(R.id.btnTapFullYes)
        val noBtn = view.findViewById<TextView>(R.id.btnTapFullNo)

        fun segmentStyle(selected: Boolean): Pair<Int, Int> =
            if (selected) {
                R.drawable.bg_segment_sel to 0xFFFFFFFF.toInt()
            } else {
                R.drawable.bg_segment to 0xFF8E8E93.toInt()
            }

        fun refresh() {
            val on = DashSplitPrefs.tapMapCardFullscreen(ctx)
            val (bgYes, tcYes) = segmentStyle(on)
            yesBtn.setBackgroundResource(bgYes)
            yesBtn.setTextColor(tcYes)
            val (bgNo, tcNo) = segmentStyle(!on)
            noBtn.setBackgroundResource(bgNo)
            noBtn.setTextColor(tcNo)
        }

        yesBtn.setOnClickListener {
            if (DashSplitPrefs.tapMapCardFullscreen(ctx)) return@setOnClickListener
            DashSplitPrefs.setTapMapCardFullscreen(ctx, true)
            refresh()
            hostToast(getString(R.string.settings_tap_fullscreen_yes_toast))
        }
        noBtn.setOnClickListener {
            if (!DashSplitPrefs.tapMapCardFullscreen(ctx)) return@setOnClickListener
            DashSplitPrefs.setTapMapCardFullscreen(ctx, false)
            refresh()
            hostToast(getString(R.string.settings_tap_fullscreen_no_toast))
        }
        refresh()
    }

    /**
     * 默认地图单选（原 DefaultMapPanelFragment 逻辑搬移）+ 自定义应用（2026-11-23）：
     * 白名单快捷行之外新增「自定义应用」行——任意应用可选作地图卡片（解析/路由按
     * DefaultMapPrefs.manualPackage 走，存储层本就支持任意包名）。选中的自定义应用
     * 同时享受地图屏路由语义（桌面/dock 点击 → 地图屏全屏，isMapPackage 判定）。
     */
    private fun buildMapSection(container: LinearLayout) {
        val ctx = requireContext()
        val installed =
            VirtualLauncher.MAP_PACKAGES_PRIORITY.mapNotNull { pkg ->
                val launch =
                    ctx.packageManager.getLaunchIntentForPackage(pkg)
                        ?: return@mapNotNull null
                val label =
                    runCatching {
                        ctx.packageManager
                            .getApplicationInfo(pkg, 0)
                            .loadLabel(ctx.packageManager)
                            .toString()
                    }.getOrDefault(pkg)
                pkg to label
            }
        if (installed.isEmpty()) {
            container.addView(
                TextView(ctx).apply {
                    text = getString(R.string.settings_map_none_installed)
                    setTextColor(0xFF8E8E93.toInt())
                    textSize = 13f
                },
            )
        }
        var current = DefaultMapPrefs.manualPackage(ctx) ?: installed.firstOrNull()?.first
        installed.forEach { (pkg, label) ->
            val row = layoutInflater.inflate(R.layout.item_map_option, container, false)
            val iconPx = (34 * resources.displayMetrics.density).toInt()
            val appIcon =
                runCatching {
                    ctx.packageManager.getApplicationIcon(pkg)
                }.getOrNull()
            if (appIcon != null) {
                row
                    .findViewById<ImageView>(R.id.mapOptionIcon)
                    .setImageBitmap(AppIcons.rounded(appIcon, iconPx))
            }
            row.findViewById<TextView>(R.id.mapOptionName).text = label
            val radio = row.findViewById<ImageView>(R.id.mapOptionRadio)

            fun refresh() {
                radio.setImageResource(
                    if (pkg == current) R.drawable.bg_radio_on else R.drawable.bg_radio_off,
                )
            }
            refresh()
            row.setOnClickListener {
                current = pkg
                DefaultMapPrefs.set(ctx, pkg)
                for (i in 0 until container.childCount) {
                    (container.getChildAt(i).tag as? (() -> Unit))?.invoke()
                }
                hostToast(getString(R.string.settings_map_default_toast, label))
            }
            row.tag = { refresh() }
            container.addView(row)
        }

        // 自定义应用行：选中态 = manual 为非白名单包；点击开全应用选择弹窗
        val rowCustom = layoutInflater.inflate(R.layout.item_map_option, container, false)
        val iconPx = (34 * resources.displayMetrics.density).toInt()
        runCatching {
            ctx.getDrawable(R.drawable.ic_app_settings)?.let {
                rowCustom
                    .findViewById<ImageView>(R.id.mapOptionIcon)
                    .setImageBitmap(AppIcons.rounded(it, iconPx))
            }
        }
        val customName = rowCustom.findViewById<TextView>(R.id.mapOptionName)
        val customRadio = rowCustom.findViewById<ImageView>(R.id.mapOptionRadio)

        fun appLabel(pkg: String): String =
            runCatching {
                ctx.packageManager
                    .getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0))
                    .toString()
            }.getOrDefault(pkg)

        fun refreshCustom() {
            val manual = DefaultMapPrefs.manualPackage(ctx)
            val isCustom = manual != null && manual !in VirtualLauncher.MAP_PACKAGES_PRIORITY
            current = manual ?: installed.firstOrNull()?.first
            customRadio.setImageResource(
                if (isCustom) R.drawable.bg_radio_on else R.drawable.bg_radio_off,
            )
            customName.text =
                if (isCustom && manual != null) {
                    getString(R.string.settings_map_custom_selected, appLabel(manual))
                } else {
                    getString(R.string.settings_map_custom_hint)
                }
        }

        fun refreshAll() {
            for (i in 0 until container.childCount) {
                (container.getChildAt(i).tag as? (() -> Unit))?.invoke()
            }
        }
        refreshCustom()
        rowCustom.setOnClickListener {
            showMapAppPicker { picked ->
                current = picked
                DefaultMapPrefs.set(ctx, picked)
                refreshAll()
                hostToast(getString(R.string.settings_map_default_toast, appLabel(picked)))
            }
        }
        rowCustom.tag = { refreshCustom() }
        container.addView(rowCustom)
    }

    /**
     * 地图应用选择弹窗（全应用单选；与固定应用弹窗同交互——点行选中、确定生效）。
     * 排除当前固定应用（同包在固定屏与地图屏互抢任务，与 DashCardPrefs 反向对称）。
     */
    private fun showMapAppPicker(onPick: (String) -> Unit) {
        if (!enterAppPicker()) return
        loadApps {
            val ctx = requireContext()
            // 只排除**当前生效**的固定应用（resolve：mode=app 且可启动才非空）——
            // 裸存储 pinnedPackage 在切回音乐卡片后仍保留旧包名（有意设计：重选无需
            // 重挑），拿它排除会让「选过 A 当固定应用、切回音乐、再来自定义地图」的
            // 用户找不到 A（2026-11-24 用户实测）。音乐模式下固定屏不存在，无互抢。
            val pinned = DashCardPrefs.resolve(ctx)?.packageName
            val candidates = apps.filter { it.component.packageName != pinned }
            if (candidates.isEmpty()) {
                appPickerActive = false
                hostToast(getString(R.string.settings_picker_no_apps))
                return@loadApps
            }
            val themed = android.view.ContextThemeWrapper(ctx, androidx.appcompat.R.style.Theme_AppCompat)
            var selectedPkg: String? = DefaultMapPrefs.manualPackage(ctx)
            val list =
                LinearLayout(themed).apply {
                    orientation = LinearLayout.VERTICAL
                    val pad = (10 * resources.displayMetrics.density).toInt()
                    setPadding(pad, pad / 2, pad, pad)
                }
            val iconPx = (34 * resources.displayMetrics.density).toInt()
            val radios = mutableListOf<Pair<String, ImageView>>()

            fun refreshRadios() {
                radios.forEach { (pkg, radio) ->
                    radio.setImageResource(
                        if (pkg == selectedPkg) R.drawable.bg_radio_on else R.drawable.bg_radio_off,
                    )
                }
            }
            val scroll = android.widget.ScrollView(themed)
            candidates.forEach { entry ->
                val pkg = entry.component.packageName
                val row = layoutInflater.inflate(R.layout.item_map_option, list, false)
                row
                    .findViewById<ImageView>(R.id.mapOptionIcon)
                    .setImageBitmap(AppIcons.rounded(entry.icon, iconPx))
                row.findViewById<TextView>(R.id.mapOptionName).text = entry.label
                val radio = row.findViewById<ImageView>(R.id.mapOptionRadio)
                radios.add(pkg to radio)
                row.setOnClickListener {
                    selectedPkg = pkg
                    refreshRadios()
                }
                list.addView(row)
            }
            refreshRadios()
            scroll.addView(list)
            androidx.appcompat.app.AlertDialog
                .Builder(themed)
                .setTitle(R.string.settings_map_picker_title)
                .setView(scroll)
                .setPositiveButton(R.string.settings_action_ok) { _, _ ->
                    val pkg = selectedPkg ?: return@setPositiveButton
                    onPick(pkg)
                }.setNegativeButton(R.string.settings_action_cancel, null)
                .setOnDismissListener { appPickerActive = false }
                .show()
        }
    }

    /** 右侧卡片单选行刷新闭包（buildCardSection 内装配；选中态变化时逐行 invoke）。 */
    private var refreshCardRows: (() -> Unit)? = null

    /**
     * 应用选择弹窗在途守卫（2026-11-23 用户反馈）：应用清单未扫出时点击「自定义应用/
     * 指定应用」要等后台扫描完弹窗才出现，用户以为没点上连点几下 → 叠出多个弹窗。
     * 冷路径立即 toast「正在加载」给出反馈；守卫在弹窗 dismiss 时释放（取消/确定/
     * 返回键都走 dismiss）。
     */
    private var appPickerActive = false

    private fun enterAppPicker(): Boolean {
        if (appPickerActive) return false
        appPickerActive = true
        if (VirtualLauncher.peekCachedApps().isNullOrEmpty()) hostToast(getString(R.string.settings_picker_loading))
        return true
    }

    private fun buildCardSection(container: LinearLayout) {
        val ctx = requireContext()
        val iconPx = (34 * resources.displayMetrics.density).toInt()

        /** 当前行数据：图标 Drawable（可空=占位）+ 名称。 */
        fun appIcon(pkg: String?) = pkg?.let { runCatching { ctx.packageManager.getApplicationIcon(it) }.getOrNull() }

        val rowMusic =
            layoutInflater.inflate(R.layout.item_map_option, container, false).apply {
                runCatching {
                    ctx.getDrawable(R.drawable.ic_music)?.let {
                        findViewById<ImageView>(R.id.mapOptionIcon)
                            .setImageBitmap(AppIcons.rounded(it, iconPx))
                    }
                }
                findViewById<TextView>(R.id.mapOptionName).text = getString(R.string.settings_card_music)
            }
        val rowApp =
            layoutInflater.inflate(R.layout.item_map_option, container, false).apply {
                runCatching {
                    ctx.getDrawable(R.drawable.ic_app_settings)?.let {
                        findViewById<ImageView>(R.id.mapOptionIcon)
                            .setImageBitmap(AppIcons.rounded(it, iconPx))
                    }
                }
                findViewById<TextView>(R.id.mapOptionName).text = getString(R.string.settings_card_app)
            }
        // 当前固定应用展示行：app 模式且应用可用时显示图标+名称，点击重开选择器
        val rowCurrent =
            layoutInflater.inflate(R.layout.item_map_option, container, false).apply {
                findViewById<ImageView>(R.id.mapOptionRadio).visibility = View.INVISIBLE
            }
        container.addView(rowMusic)
        container.addView(rowApp)
        container.addView(rowCurrent)

        fun applyMode(
            mode: String,
            pkg: String?,
            toastLabel: String,
        ) {
            DashCardPrefs.set(ctx, mode, pkg)
            VirtualLauncher.applyDashCardChanged()
            refreshCardRows?.invoke()
            hostToast(getString(R.string.settings_card_toast, toastLabel))
        }

        fun refresh() {
            val resolved = DashCardPrefs.resolve(ctx)
            val mode = DashCardPrefs.mode(ctx)
            val appSelected = resolved != null
            // 存了 app 模式但应用不可启动（已卸载）→ 显示音乐卡片选中（存储保留）
            rowMusic.findViewById<ImageView>(R.id.mapOptionRadio).setImageResource(
                if (!appSelected) R.drawable.bg_radio_on else R.drawable.bg_radio_off,
            )
            rowApp.findViewById<ImageView>(R.id.mapOptionRadio).setImageResource(
                if (appSelected) R.drawable.bg_radio_on else R.drawable.bg_radio_off,
            )
            rowCurrent.visibility = if (appSelected) View.VISIBLE else View.GONE
            if (resolved != null) {
                val icon = appIcon(resolved.packageName)
                if (icon != null) {
                    rowCurrent
                        .findViewById<ImageView>(R.id.mapOptionIcon)
                        .setImageBitmap(AppIcons.rounded(icon, iconPx))
                }
                rowCurrent.findViewById<TextView>(R.id.mapOptionName).text =
                    runCatching {
                        ctx.packageManager
                            .getApplicationLabel(
                                ctx.packageManager.getApplicationInfo(resolved.packageName, 0),
                            ).toString()
                    }.getOrDefault(resolved.packageName)
            }
            if (mode == DashCardPrefs.MODE_APP && !appSelected) {
                // 提示存储的固定应用已不可用（不弹窗打断——回退是静默的）
                rowCurrent.findViewById<TextView>(R.id.mapOptionName).text = getString(R.string.settings_card_app_unavailable)
            }
        }
        refresh()

        rowMusic.setOnClickListener {
            applyMode(DashCardPrefs.MODE_MUSIC, DashCardPrefs.pinnedPackage(ctx), getString(R.string.settings_card_music))
        }
        rowApp.setOnClickListener {
            val resolved = DashCardPrefs.resolve(ctx)
            if (resolved != null) {
                val label =
                    runCatching {
                        ctx.packageManager
                            .getApplicationLabel(
                                ctx.packageManager.getApplicationInfo(resolved.packageName, 0),
                            ).toString()
                    }.getOrDefault(resolved.packageName)
                applyMode(DashCardPrefs.MODE_APP, resolved.packageName, label)
            } else {
                showAppPicker()
            }
        }
        rowCurrent.setOnClickListener { showAppPicker() }
        refreshCardRows = { refresh() }
    }

    /**
     * 全应用单选弹窗（车机/手机共用；强制深色主题——面板宿主在车机屏可能是
     * DayNight 浅色形态）。列表 = 全部可启动应用，排除地图应用（同包在固定屏与
     * 地图屏会互抢任务）。
     *
     * 交互：点行只**选中**（radio 高亮，2026-11-07 用户反馈「点应用即生效、却还要
     * 关弹窗」），点「确定」才落偏好并实时生效。
     */
    private fun showAppPicker() {
        if (!enterAppPicker()) return
        loadApps {
            val ctx = requireContext()
            // Context 版 isMapPackage：无会话时 appContextRef 为 null，单参版的
            // manual 地图选择检查会失效（红果双选根因，2026-11-24）
            val candidates = apps.filter { !VirtualLauncher.isMapPackage(ctx, it.component.packageName) }
            if (candidates.isEmpty()) {
                appPickerActive = false
                hostToast(getString(R.string.settings_picker_no_apps))
                return@loadApps
            }
            val themed = android.view.ContextThemeWrapper(ctx, androidx.appcompat.R.style.Theme_AppCompat)
            var selectedPkg: String? = DashCardPrefs.resolve(ctx)?.packageName
            val list =
                LinearLayout(themed).apply {
                    orientation = LinearLayout.VERTICAL
                    val pad = (10 * resources.displayMetrics.density).toInt()
                    setPadding(pad, pad / 2, pad, pad)
                }
            val iconPx = (34 * resources.displayMetrics.density).toInt()
            val radios = mutableListOf<Pair<String, ImageView>>()

            fun refreshRadios() {
                radios.forEach { (pkg, radio) ->
                    radio.setImageResource(
                        if (pkg == selectedPkg) R.drawable.bg_radio_on else R.drawable.bg_radio_off,
                    )
                }
            }
            val scroll = android.widget.ScrollView(themed)
            candidates.forEach { entry ->
                val pkg = entry.component.packageName
                val row = layoutInflater.inflate(R.layout.item_map_option, list, false)
                row
                    .findViewById<ImageView>(R.id.mapOptionIcon)
                    .setImageBitmap(AppIcons.rounded(entry.icon, iconPx))
                row.findViewById<TextView>(R.id.mapOptionName).text = entry.label
                val radio = row.findViewById<ImageView>(R.id.mapOptionRadio)
                radios.add(pkg to radio)
                row.setOnClickListener {
                    selectedPkg = pkg
                    refreshRadios()
                }
                list.addView(row)
            }
            refreshRadios()
            scroll.addView(list)
            androidx.appcompat.app.AlertDialog
                .Builder(themed)
                .setTitle(R.string.settings_pinned_picker_title)
                .setView(scroll)
                .setPositiveButton(R.string.settings_action_ok) { _, _ ->
                    val pkg = selectedPkg ?: return@setPositiveButton
                    DashCardPrefs.set(ctx, DashCardPrefs.MODE_APP, pkg)
                    VirtualLauncher.applyDashCardChanged()
                    refreshCardRows?.invoke()
                    hostToast(
                        getString(
                            R.string.settings_card_toast,
                            candidates.firstOrNull { it.component.packageName == pkg }?.label ?: pkg,
                        ),
                    )
                }.setNegativeButton(R.string.settings_action_cancel, null)
                .setOnDismissListener { appPickerActive = false }
                .show()
        }
    }
}

/**
 * 「显示」面板：流分辨率缩放（30%–160%，下次连接起效）+ 目标帧率（30/60，
 * 运行中实时切换）+ 真息屏 + 触摸节流。「上车自动连接」「HID 原始日志」与显示
 * 无关，2026-10-26 拆到 [MiscPanelFragment]。英雄卡展示的是会话运行时生效值
 * （SessionController 快照），与本页偏好值相区别。
 */
class DisplayPanelFragment : SettingsPanelFragment() {
    /**
     * 车机壁纸选择（Photo Picker，无需存储权限；2026-11-07 自首页「车机显示」迁入）。
     * Fragment 属性初始化期注册（生命周期要求：必须早于 STARTED）。
     */
    private val wallpaperPicker =
        registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts
                .PickVisualMedia(),
        ) { uri ->
            if (uri == null) {
                hostToast(getString(R.string.settings_wallpaper_none_picked))
                return@registerForActivityResult
            }
            val ok =
                WallpaperStore
                    .setFromUri(requireContext(), uri)
            hostToast(
                getString(if (ok) R.string.settings_wallpaper_updated else R.string.settings_wallpaper_save_failed),
            )
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = inflater.inflate(R.layout.fragment_panel_display, container, false)

    override fun onViewCreated(view: View) {
        val ctx = requireContext()
        val scaleSeek = view.findViewById<SeekBar>(R.id.displayScaleSeek)
        val scaleValue = view.findViewById<TextView>(R.id.displayScaleValue)
        val scaleNote = view.findViewById<TextView>(R.id.displayScaleNote)
        val fps30 = view.findViewById<TextView>(R.id.btnFps30)
        val fps60 = view.findViewById<TextView>(R.id.btnFps60)

        // 连接时真息屏（物理面板断电）：默认开；会话中切换立即生效
        val screenOffOn = view.findViewById<TextView>(R.id.btnScreenOffOn)
        val screenOffOff = view.findViewById<TextView>(R.id.btnScreenOffOff)
        var screenOffEnabled = DisplayPrefs.screenOffOnConnect(ctx)

        fun refreshScreenOff(enabled: Boolean) {
            screenOffOn.setBackgroundResource(
                if (enabled) R.drawable.bg_segment_sel else R.drawable.bg_segment,
            )
            screenOffOn.setTextColor(if (enabled) 0xFFFFFFFF.toInt() else 0xFF8E8E93.toInt())
            screenOffOff.setBackgroundResource(
                if (enabled) R.drawable.bg_segment else R.drawable.bg_segment_sel,
            )
            screenOffOff.setTextColor(if (enabled) 0xFF8E8E93.toInt() else 0xFFFFFFFF.toInt())
        }

        refreshScreenOff(screenOffEnabled)

        fun applyScreenOff(enabled: Boolean) {
            if (enabled == screenOffEnabled) return
            screenOffEnabled = enabled
            DisplayPrefs.setScreenOffOnConnect(ctx, enabled)
            refreshScreenOff(enabled)
            // 车机屏上就能操作：立即收放，不必等下次连接
            SessionController.applyScreenOffPreference(enabled)
            hostToast(getString(if (enabled) R.string.settings_screen_off_on else R.string.settings_screen_off_off))
        }
        screenOffOn.setOnClickListener { applyScreenOff(true) }
        screenOffOff.setOnClickListener { applyScreenOff(false) }

        // 常亮 + 暗幕（2026-11-23 自首页 hero 面板迁入，默认关）：屏幕超时改永不 +
        // 45s 无操作盖暗幕。锁屏推流成熟后仅作备选，逻辑与首页开关时代一致。
        val alwaysOnOn = view.findViewById<TextView>(R.id.btnAlwaysOnOn)
        val alwaysOnOff = view.findViewById<TextView>(R.id.btnAlwaysOnOff)

        fun refreshAlwaysOn(enabled: Boolean) {
            alwaysOnOn.setBackgroundResource(
                if (enabled) R.drawable.bg_segment_sel else R.drawable.bg_segment,
            )
            alwaysOnOn.setTextColor(if (enabled) 0xFFFFFFFF.toInt() else 0xFF8E8E93.toInt())
            alwaysOnOff.setBackgroundResource(
                if (enabled) R.drawable.bg_segment else R.drawable.bg_segment_sel,
            )
            alwaysOnOff.setTextColor(if (enabled) 0xFF8E8E93.toInt() else 0xFFFFFFFF.toInt())
        }

        val savedAlwaysOn = DisplayPrefs.alwaysOnDim(ctx)
        refreshAlwaysOn(savedAlwaysOn)

        fun applyAlwaysOn(enabled: Boolean) {
            if (enabled == DisplayPrefs.alwaysOnDim(ctx)) return
            DisplayPrefs.setAlwaysOnDim(ctx, enabled)
            ScreenDimmer.enabled = enabled
            refreshAlwaysOn(enabled)
            if (enabled) {
                if (!android.provider.Settings.canDrawOverlays(ctx)) {
                    hostToast(getString(R.string.settings_always_on_need_overlay))
                } else {
                    ScreenDimmer.attach(ctx)
                }
            } else {
                if (VirtualLauncher.appDisplayId >= 0) {
                    // 会话中：仅关常亮/暗幕（触摸探针等资源留待会话结束统一释放）
                    ScreenDimmer.disableDim()
                } else {
                    ScreenDimmer.detach()
                }
            }
            hostToast(getString(if (enabled) R.string.settings_always_on_on else R.string.settings_always_on_off))
        }
        alwaysOnOn.setOnClickListener { applyAlwaysOn(true) }
        alwaysOnOff.setOnClickListener { applyAlwaysOn(false) }

        // 滑条 progress（0..26）→ 百分比（30..160，步进 5）
        fun progressOf(percent: Int) = (percent - DisplayPrefs.SCALE_MIN) / DisplayPrefs.SCALE_STEP

        fun percentOf(progress: Int) = DisplayPrefs.SCALE_MIN + progress * DisplayPrefs.SCALE_STEP

        val saved = DisplayPrefs.scalePercent(ctx)
        scaleSeek.progress = progressOf(saved)
        scaleValue.text = "$saved%"

        fun refreshScaleNote() {
            val runningNow =
                SessionController.videoSender
                    ?.isRunning == true
            scaleNote.text =
                if (runningNow) {
                    getString(R.string.settings_scale_note_running, SessionController.activeScalePercent)
                } else {
                    getString(R.string.settings_scale_note)
                }
        }
        refreshScaleNote()

        scaleSeek.setOnSeekBarChangeListener(
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    seekBar: SeekBar?,
                    progress: Int,
                    fromUser: Boolean,
                ) {
                    if (!fromUser) return
                    scaleValue.text = "${percentOf(progress)}%"
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

                override fun onStopTrackingTouch(seekBar: SeekBar?) {
                    val percent = percentOf(scaleSeek.progress)
                    DisplayPrefs.setScalePercent(ctx, percent)
                    hostToast(getString(R.string.settings_scale_saved, percent))
                    refreshScaleNote()
                }
            },
        )

        fun refreshFps(active30: Boolean) {
            // 未选中片用暗色底（与容器同色）而非 null 背景，避免背景重置内边距
            fps30.setBackgroundResource(
                if (active30) R.drawable.bg_segment_sel else R.drawable.bg_segment,
            )
            fps30.setTextColor(
                if (active30) 0xFFFFFFFF.toInt() else 0xFF8E8E93.toInt(),
            )
            fps60.setBackgroundResource(
                if (active30) R.drawable.bg_segment else R.drawable.bg_segment_sel,
            )
            fps60.setTextColor(
                if (active30) 0xFF8E8E93.toInt() else 0xFFFFFFFF.toInt(),
            )
        }

        val savedFps = DisplayPrefs.fps(ctx)
        refreshFps(savedFps < 60)

        fun applyFps(fps: Int) {
            DisplayPrefs.setFps(ctx, fps)
            refreshFps(fps < 60)
            VirtualLauncher
                .setStreamFps(fps)
            val live =
                SessionController.videoSender
                    ?.isRunning == true
            hostToast(getString(if (live) R.string.settings_fps_switched_live else R.string.settings_fps_switched, fps))
            if (live) SessionController.activeTargetFps = fps
        }
        fps30.setOnClickListener { applyFps(30) }
        fps60.setOnClickListener { applyFps(60) }

        // 虚拟屏密度基准（2026-11-11）：应用/地图/固定屏各自 4 档（mdpi~xxhdpi），
        // 下次连接生效（attach 读偏好）。程序化构建：3 行 × 4 分段，省 12 个 XML id。
        val baselineSection = view.findViewById<LinearLayout>(R.id.baselineSection)
        val density = resources.displayMetrics.density
        val baselineRefreshers = mutableListOf<() -> Unit>()

        fun refreshBaselineRows() {
            baselineRefreshers.forEach { runCatching { it() } }
        }

        data class BaselineRow(
            @StringRes val labelRes: Int,
            val getter: (Context) -> Int,
            val setter: (Context, Int) -> Unit,
        )
        val rows =
            listOf(
                BaselineRow(R.string.settings_baseline_app, DisplayPrefs::appDisplayBaseline, DisplayPrefs::setAppDisplayBaseline),
                BaselineRow(R.string.settings_baseline_map, DisplayPrefs::mapDisplayBaseline, DisplayPrefs::setMapDisplayBaseline),
                BaselineRow(
                    R.string.settings_baseline_pinned,
                    DisplayPrefs::pinnedDisplayBaseline,
                    DisplayPrefs::setPinnedDisplayBaseline,
                ),
            )
        val tierLabels = listOf("mdpi", "hdpi", "xhdpi", "xxhdpi")
        rows.forEach { rowDef ->
            val row =
                LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    // 显式 LayoutParams（首版用默认 LP：segmentsBox 横向占满、label 被压
                    // 成 0 宽、spacer 顶走其余档位——只有第一档可见，2026-11-11 截图实测）
                    layoutParams =
                        LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                        )
                    setPadding(0, (4 * density).toInt(), 0, (4 * density).toInt())
                }
            row.addView(
                TextView(ctx).apply {
                    text = getString(rowDef.labelRes)
                    setTextColor(0xFFF5F5F7.toInt())
                    textSize = 13f
                    layoutParams =
                        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                },
            )
            val segmentsBox =
                LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    background = ctx.getDrawable(R.drawable.bg_segment)
                    setPadding(
                        (3 * density).toInt(),
                        (3 * density).toInt(),
                        (3 * density).toInt(),
                        (3 * density).toInt(),
                    )
                    layoutParams =
                        LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                        )
                }
            val buttons = mutableListOf<Pair<Int, TextView>>()
            DisplayPrefs.BASELINE_TIERS.forEachIndexed { index, tier ->
                val seg =
                    TextView(ctx).apply {
                        text = tierLabels[index]
                        textSize = 12f
                        setPadding(
                            (10 * density).toInt(),
                            (5 * density).toInt(),
                            (10 * density).toInt(),
                            (5 * density).toInt(),
                        )
                        layoutParams =
                            LinearLayout
                                .LayoutParams(
                                    LinearLayout.LayoutParams.WRAP_CONTENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT,
                                ).apply {
                                    if (index > 0) leftMargin = (2 * density).toInt()
                                }
                    }
                buttons.add(tier to seg)
                segmentsBox.addView(seg)
                seg.setOnClickListener {
                    rowDef.setter(ctx, tier)
                    refreshBaselineRows()
                    hostToast(getString(R.string.settings_baseline_toast, getString(rowDef.labelRes), tierLabels[index]))
                }
            }
            row.addView(segmentsBox)
            baselineSection.addView(row)

            val refreshRow = {
                val current = rowDef.getter(ctx)
                buttons.forEach { (tier, seg) ->
                    val selected = tier == current
                    seg.setBackgroundResource(
                        if (selected) R.drawable.bg_segment_sel else R.drawable.bg_segment,
                    )
                    seg.setTextColor(if (selected) 0xFFFFFFFF.toInt() else 0xFF8E8E93.toInt())
                }
            }
            refreshRow()
            baselineRefreshers.add(refreshRow)
        }
        refreshBaselineRows()

        view.findViewById<TextView>(R.id.btnWallpaperPick).setOnClickListener {
            wallpaperPicker.launch(
                androidx.activity.result.PickVisualMediaRequest(
                    androidx.activity.result.contract.ActivityResultContracts
                        .PickVisualMedia.ImageOnly,
                ),
            )
        }
        view.findViewById<TextView>(R.id.btnWallpaperReset).setOnClickListener {
            val ok = WallpaperStore.resetToDefault(requireContext())
            hostToast(getString(if (ok) R.string.settings_wallpaper_reset_done else R.string.settings_wallpaper_reset_failed))
        }
    }
}
