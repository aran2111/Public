package com.macaron.autobook.monitor

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.macaron.autobook.overlay.FloatingBookkeepingService

class PaymentAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        val rootNode = rootInActiveWindow ?: return

        val textBuilder = StringBuilder()
        collectNodeText(rootNode, textBuilder, depth = 0)
        val screenText = textBuilder.toString()

        PaymentRuleEngine.parse(pkg, screenText)?.let { parsed ->
            FloatingBookkeepingService.show(
                context = applicationContext,
                amount = parsed.amount,
                type = parsed.type,
                sourceApp = parsed.sourceApp
            )
        }
    }

    private fun collectNodeText(node: AccessibilityNodeInfo?, sb: StringBuilder, depth: Int) {
        if (node == null || depth > 14) return
        node.text?.let { if (it.isNotBlank()) sb.append(it).append(" ") }
        node.contentDescription?.let { if (it.isNotBlank()) sb.append(it).append(" ") }
        for (i in 0 until node.childCount) {
            collectNodeText(node.getChild(i), sb, depth + 1)
        }
    }

    override fun onInterrupt() {}
}
