package com.example.callguard.engine

/**
 * 号码名单（白名单 / 黑名单）的条目归一化与匹配。
 *
 * 条目有两种形式：
 *  - 完整号码：13800138000、057188888888、4155552671
 *  - 前缀规则：0571*，匹配所有以 0571 开头的号码
 *
 * 归一化后只保留数字，并去掉 +86 / 0086 / 86 国家码前缀，
 * 与 NumberClassifier 产出的 NumberInfo.normalized 保持一致。
 * 美国号码的 +1 前缀不去掉（去掉会和 11 位中国大陆手机号混淆），
 * 匹配时由 NumberInfo.matchForms 同时给出 10 位国内形式。
 */
object NumberList {

    /** 条目至少要有这么多位数字，避免一条 1* 拦掉所有来电。 */
    const val MIN_DIGITS = 3

    /** 把用户输入整理成名单条目；输入无法识别时返回空串。 */
    fun normalizeEntry(raw: String): String {
        val trimmed = raw.trim()
        val isPrefix = trimmed.endsWith("*")
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length < MIN_DIGITS) return ""
        val normalized = stripCountryCode(digits)
        if (normalized.length < MIN_DIGITS) return ""
        return if (isPrefix) normalized + "*" else normalized
    }

    /** 输入能否整理成合法条目。 */
    fun isValidEntry(raw: String): Boolean = normalizeEntry(raw).isNotEmpty()

    /** 预编译一份名单，来电路径上只做集合查找与前缀比较。 */
    fun compile(entries: Set<String>): Compiled = Compiled(entries)

    private fun stripCountryCode(digits: String): String = when {
        digits.length == 13 && digits.startsWith("86") -> digits.substring(2)
        digits.length == 15 && digits.startsWith("0086") -> digits.substring(4)
        else -> digits
    }

    /** 编译后的名单。无法识别的条目会被丢弃。 */
    class Compiled internal constructor(entries: Set<String>) {

        private val exact = HashSet<String>()
        private val prefixes = ArrayList<String>()

        init {
            for (entry in entries) {
                val normalized = normalizeEntry(entry)
                if (normalized.isEmpty()) continue
                if (normalized.endsWith("*")) prefixes.add(normalized.dropLast(1)) else exact.add(normalized)
            }
        }

        val isEmpty: Boolean
            get() = exact.isEmpty() && prefixes.isEmpty()

        /** 命中的条目（完整号码或 前缀*）；没命中返回 null。 */
        fun match(normalized: String): String? {
            val digits = normalized.filter { it.isDigit() }
            if (digits.length < MIN_DIGITS) return null
            if (digits in exact) return digits
            for (prefix in prefixes) {
                // 与前缀等长的号码不算命中，避免把规则本身当成来电
                if (digits.length > prefix.length && digits.startsWith(prefix)) return prefix + "*"
            }
            return null
        }

        /** 依次尝试多种形式（例如美国号码的 E.164 与 10 位形式），返回第一个命中的条目。 */
        fun matchAny(forms: List<String>): String? {
            for (form in forms) {
                match(form)?.let { return it }
            }
            return null
        }
    }
}
