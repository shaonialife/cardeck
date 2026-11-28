package io.github.shaonialife.cardeck.legal

import android.content.Context

/**
 * 免责声明的接受状态与放行规则。
 *
 * 用**版本号**而非布尔值记录：分享出去后文案必然迭代（新增测试车型、补充条款），
 * 把 [CURRENT_VERSION] +1 即可让老用户重新确认一次；布尔值只能靠卸载重装才会再弹。
 */
object DisclaimerPrefs {
    /**
     * 当前免责声明版本。**修改 disclaimer_content 文案时必须同步 +1**——
     * 用户接受的是「当时那一版」内容，条款变了就该重新确认。
     *
     * v2（2026-10-18）：应用改名 CarDeck，补「非官方」「非 MFi」与 MIT 开源说明。
     *
     * 多语言：values-xx 里的译文必须与中文原文（res/values/strings_legal.xml）**含义一致**，
     * 仅新增/修订译文不改版本号；条款内容有实质变化时（任一语言）版本号 +1。
     */
    const val CURRENT_VERSION = 2

    private const val PREFS = "disclaimer"
    private const val KEY_ACCEPTED_VERSION = "accepted_version"

    fun acceptedVersion(context: Context): Int = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_ACCEPTED_VERSION, 0)

    fun hasAcceptedCurrent(context: Context): Boolean = acceptedVersion(context) >= CURRENT_VERSION

    fun accept(context: Context) {
        context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_ACCEPTED_VERSION, CURRENT_VERSION)
            .apply()
    }

    /** 仅测试/诊断用：撤销接受（下次启动会重新弹）。 */
    fun reset(context: Context) {
        context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ACCEPTED_VERSION)
            .apply()
    }
}

/**
 * 「接受」按钮的可用条件（纯函数，可单测）。
 *
 * 三个条件同时成立才放行：
 * 1. 倒计时结束（[countdownDone]）——强制用户有时间意识到这是安全相关声明；
 * 2. 内容未溢出（[contentScrollable]=false），或已滑到底（[scrolledToBottom]）——
 *    长文案必须真的看得到末尾，不能靠「内容是否溢出」蒙混；
 * 3. （由调用方保证）用户未点「放弃使用」。
 *
 * 注意：倒计时与滚动是**并列**条件，不是串行——否则长文案用户滑 30 秒后
 * 还要再等 10 秒，体验很差。
 */
internal fun canAcceptDisclaimer(
    countdownDone: Boolean,
    contentScrollable: Boolean,
    scrolledToBottom: Boolean,
): Boolean = countdownDone && (!contentScrollable || scrolledToBottom)

/**
 * 是否还需要展示启动时的强制声明：本机没有接受过**当前版本**。
 */
internal fun needsDisclaimerAtLaunch(
    acceptedVersion: Int,
    currentVersion: Int,
): Boolean = acceptedVersion < currentVersion

/** 「接受」暂不可点的原因（UI 据此取 legal_disclaimer_block_* 文案）。 */
internal enum class DisclaimerBlockReason {
    /** 既要滑到底，也要等倒计时。 */
    SCROLL_AND_WAIT,

    /** 只差倒计时。 */
    WAIT,

    /** 只差滑到底。 */
    SCROLL,
}

/**
 * 底部提示的原因（让用户知道「为什么按钮点不动」）。返回 null 表示可以点。
 */
internal fun disclaimerBlockReason(
    countdownDone: Boolean,
    contentScrollable: Boolean,
    scrolledToBottom: Boolean,
): DisclaimerBlockReason? =
    when {
        !countdownDone && contentScrollable && !scrolledToBottom -> DisclaimerBlockReason.SCROLL_AND_WAIT
        !countdownDone -> DisclaimerBlockReason.WAIT
        contentScrollable && !scrolledToBottom -> DisclaimerBlockReason.SCROLL
        else -> null
    }
