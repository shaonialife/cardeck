package io.github.shaonialife.cardeck.shizuku

/**
 * 把任意字符串包成一个 POSIX sh 单引号参数（[Shell.exec] 走 `sh -c`）。
 *
 * 组件名可能含 `$`（内部类 / activity-alias，如 YouTube 的 `Shell$HomeActivity`）：
 * 不加引号时 sh 把 `$HomeActivity` 当变量展开成空串，`am start` 得到
 * `…honeycomb.Shell` → START_CLASS_NOT_FOUND（-92），应用启动不到虚拟屏。
 */
fun shellQuote(raw: String): String = "'" + raw.replace("'", "'\\''") + "'"

/** `am start -n <component> --display <id> [extraArgs]`，组件名已按 [shellQuote] 转义。 */
fun amStartCommand(
    component: String,
    displayId: Int,
    extraArgs: String = "",
): String {
    val extra = extraArgs.trim()
    return "am start -n ${shellQuote(component)} --display $displayId" + if (extra.isEmpty()) "" else " $extra"
}
