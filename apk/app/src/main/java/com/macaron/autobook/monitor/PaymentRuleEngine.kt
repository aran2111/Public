package com.macaron.autobook.monitor

import com.macaron.autobook.data.RecordType
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern

data class ParsedPayment(
    val amount: Double,
    val type: RecordType,
    val sourceApp: String,
    val rawHint: String
)

object PaymentRuleEngine {

    private val APP_NAME_MAP = mapOf(
        "com.tencent.mm" to "微信支付",
        "com.eg.android.AlipayGphone" to "支付宝",
        "com.xunmeng.pinduoduo" to "拼多多",
        "com.ss.android.ugc.aweme" to "抖音支付",
        "com.sankuai.meituan" to "美团",
        "com.sankuai.meituan.takeoutnew" to "美团外卖",
        "com.taobao.taobao" to "淘宝",
        "com.jingdong.app.mall" to "京东",
        "com.unionpay" to "云闪付",
        "com.didiglobal.passenger" to "滴滴出行"
    )

    private val EXPENSE_KEYWORDS = listOf(
        "支付成功", "付款成功", "已支付", "实付款", "成功付款", "扣款成功",
        "交易成功", "支付金额", "实付", "完成付款", "消费人民币", "付款金额"
    )

    private val INCOME_KEYWORDS = listOf(
        "收款到账", "已存入零钱", "收款成功", "转账收款", "收到一笔", "入账", "到账"
    )

    private val AMOUNT_REGEX = Pattern.compile(
        "(?:¥|￥|RMB|元|金额[:：]?|实付[:：]?)\s*(\d{1,7}(?:\.\d{1,2})?)"
    )
    private val FALLBACK_DECIMAL_REGEX = Pattern.compile("\b(\d{1,6}\.\d{2})\b")

    private val recentTriggers = ConcurrentHashMap<String, Long>()
    private const val DEDUPE_WINDOW_MS = 8_000L

    fun parse(packageName: String, combinedText: String): ParsedPayment? {
        if (combinedText.isBlank()) return null

        val isIncome = INCOME_KEYWORDS.any { combinedText.contains(it) }
        val isExpense = EXPENSE_KEYWORDS.any { combinedText.contains(it) }
        if (!isIncome && !isExpense) return null

        val amount = extractAmount(combinedText) ?: return null
        if (amount <= 0.0 || amount > 999_999.99) return null

        val sourceApp = APP_NAME_MAP[packageName] ?: "支付平台"
        val type = if (isIncome && !isExpense) RecordType.INCOME else RecordType.EXPENSE

        val dedupeKey = "${String.format(Locale.US, "%.2f", amount)}_${type.name}"
        val now = System.currentTimeMillis()
        val lastTime = recentTriggers[dedupeKey]
        if (lastTime != null && now - lastTime < DEDUPE_WINDOW_MS) {
            return null
        }
        recentTriggers[dedupeKey] = now

        return ParsedPayment(
            amount = amount,
            type = type,
            sourceApp = sourceApp,
            rawHint = combinedText.take(40)
        )
    }

    private fun extractAmount(text: String): Double? {
        val m1 = AMOUNT_REGEX.matcher(text)
        if (m1.find()) return m1.group(1)?.toDoubleOrNull()

        val m2 = FALLBACK_DECIMAL_REGEX.matcher(text)
        if (m2.find()) return m2.group(1)?.toDoubleOrNull()

        return null
    }
}
