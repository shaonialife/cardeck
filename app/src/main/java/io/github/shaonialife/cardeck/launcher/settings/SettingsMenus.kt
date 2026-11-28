package io.github.shaonialife.cardeck.launcher.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import io.github.shaonialife.cardeck.R

/** 车机设置菜单注册表：车机双栏与手机二级菜单共用（菜单项/标题/Fragment 工厂）。 */
object SettingsMenus {
    const val DESKTOP = 0
    const val DOCK = 3
    const val DEFAULT_MAP = 4
    const val DISPLAY = 5
    const val MISC = 6

    /**
     * [titleRes]/[descRes] 是界面文案（按当前语言解析）。[title]/[desc] 为旧的中文字面量，
     * 仅为尚未切换到资源的调用方（SettingsActivity）保留，切换后可删除。
     */
    data class Item(
        val id: Int,
        val title: String,
        val desc: String,
        val iconRes: Int,
        @StringRes val titleRes: Int,
        @StringRes val descRes: Int,
    ) {
        fun title(context: Context): String = context.getString(titleRes)

        fun desc(context: Context): String = context.getString(descRes)
    }

    // 应用横屏菜单已删（2026-11-18 并入「管理桌面应用」：同一应用列表双勾选框），
    // 其旧 id=2 不再复用，id 与历史值保持不连续也无妨（视图→id 是显式映射）。
    val ALL =
        listOf(
            Item(
                DESKTOP,
                "管理桌面应用",
                "勾选显示到车机桌面，并可单独开启应用横屏",
                R.drawable.ic_menu_grid,
                R.string.settings_menu_desktop_title,
                R.string.settings_menu_desktop_desc,
            ),
            Item(
                DOCK,
                "dock 栏设置",
                "壁纸暗幕透明度与模糊程度",
                R.drawable.ic_menu_dock,
                R.string.settings_menu_dock_title,
                R.string.settings_menu_dock_desc,
            ),
            Item(
                DEFAULT_MAP,
                "仪表盘",
                "仪表盘地图与右侧卡片",
                R.drawable.ic_menu_map,
                R.string.settings_menu_dashboard_title,
                R.string.settings_menu_dashboard_desc,
            ),
            Item(
                DISPLAY,
                "显示",
                "流分辨率、帧率与虚拟屏密度",
                R.drawable.ic_menu_display,
                R.string.settings_menu_display_title,
                R.string.settings_menu_display_desc,
            ),
            // 杂项：不属于任何主题域的开关（曾挤在「显示」里，2026-10-26 拆出）
            Item(
                MISC,
                "杂项设置",
                "自动连接、触摸节流与调试日志开关",
                R.drawable.ic_app_settings,
                R.string.settings_menu_misc_title,
                R.string.settings_menu_misc_desc,
            ),
        )

    /** 旧版（中文字面量），仅为 SettingsActivity 保留；新代码用 [titleOf] (Context, Int)。 */
    fun titleOf(id: Int): String = ALL.first { it.id == id }.title

    fun titleOf(
        context: Context,
        id: Int,
    ): String = ALL.first { it.id == id }.title(context)

    fun createFragment(id: Int): Fragment =
        when (id) {
            DESKTOP -> DesktopPanelFragment()
            DOCK -> DockPanelFragment()
            DISPLAY -> DisplayPanelFragment()
            MISC -> MiscPanelFragment()
            else -> DashboardPanelFragment()
        }
}
