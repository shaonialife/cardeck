package io.github.shaonialife.cardeck.legal

import androidx.annotation.StringRes
import io.github.shaonialife.cardeck.R

/**
 * 免责声明正文：分节顺序在这里，文字在 res/values/strings_legal.xml
 * （`legal_disclaimer_section_N_title/body`，中文为准；values-xx 为同义翻译）。
 * 改动文案含义时与 [DisclaimerPrefs.CURRENT_VERSION] 一起审阅、同步 +1。
 *
 * 写作要点：
 * - **先讲范围与风险，再讲法律条款**——用户最需要知道的是「这东西测过什么、
 *   什么时候会出事」，把免责条款放最后更符合阅读习惯，也更容易真正被读到；
 * - 如实写清测试机型与已知限制（Android 14 以下没有「应用横屏」、行驶中断连的
 *   具体后果），空洞的免责声明没有意义；
 * - 明确写出依赖的系统权限（Shizuku shell、通知使用权），这是用户决定是否
 *   授权的前提；
 * - 明确非官方、无关联，避免让用户误认为与 Apple / 车厂有授权关系。
 *
 * 正文刻意**不用 Markdown 记号**（`**`、`#` 等）：这里直接进 TextView，
 * 那些符号会原样显示。分节标题由 UI 单独加粗。
 */
internal object DisclaimerContent {
    /** 分节：标题加粗显示，正文常规。 */
    data class Section(
        @StringRes val title: Int,
        @StringRes val body: Int,
    )

    val sections: List<Section> =
        listOf(
            Section(R.string.legal_disclaimer_section_1_title, R.string.legal_disclaimer_section_1_body),
            Section(R.string.legal_disclaimer_section_2_title, R.string.legal_disclaimer_section_2_body),
            Section(R.string.legal_disclaimer_section_3_title, R.string.legal_disclaimer_section_3_body),
            Section(R.string.legal_disclaimer_section_4_title, R.string.legal_disclaimer_section_4_body),
            Section(R.string.legal_disclaimer_section_5_title, R.string.legal_disclaimer_section_5_body),
            Section(R.string.legal_disclaimer_section_6_title, R.string.legal_disclaimer_section_6_body),
        )
}
