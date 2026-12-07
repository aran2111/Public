package com.macaron.autobook.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.macaron.autobook.data.RecordType
import com.macaron.autobook.overlay.FloatingBookkeepingService

@Composable
fun PermissionGuideScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var accessibilityGranted by remember { mutableStateOf(isAccessibilityEnabled(context)) }
    var notificationGranted by remember { mutableStateOf(isNotificationListenerEnabled(context)) }
    var batteryIgnored by remember { mutableStateOf(isBatteryOptimizationIgnored(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayGranted = Settings.canDrawOverlays(context)
                accessibilityGranted = isAccessibilityEnabled(context)
                notificationGranted = isNotificationListenerEnabled(context)
                batteryIgnored = isBatteryOptimizationIgnored(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(containerColor = Color(0xFFFFFBF5)) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "← 返回",
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF6B5E54),
                        modifier = Modifier
                            .clickable { onBack() }
                            .padding(end = 12.dp, top = 6.dp, bottom = 6.dp)
                    )
                    Text(
                        text = "自动弹窗权限中心",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF3E3229)
                    )
                }
            }

            item {
                PermissionRowCard(
                    title = "1. 悬浮窗权限（必开）",
                    desc = "允许「清」在微信/支付宝付款后立刻弹出记账卡片",
                    granted = overlayGranted,
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    }
                )
            }

            item {
                PermissionRowCard(
                    title = "2. 无障碍监听服务（必开）",
                    desc = "实时识别微信、支付宝、拼多多、抖音、美团等支付成功页面",
                    granted = accessibilityGranted,
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                )
            }

            item {
                PermissionRowCard(
                    title = "3. 通知栏使用权（推荐）",
                    desc = "兜底捕获免密扣款与银行动账通知，杜绝漏记",
                    granted = notificationGranted,
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                )
            }

            item {
                PermissionRowCard(
                    title = "4. 电池优化白名单（防杀后台）",
                    desc = "防止手机锁屏或切换应用后自动关闭记账监听",
                    granted = batteryIgnored,
                    onClick = {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        runCatching { context.startActivity(intent) }
                            .onFailure {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }
                    }
                )
            }

            item {
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        if (Settings.canDrawOverlays(context)) {
                            FloatingBookkeepingService.show(
                                context = context,
                                amount = 28.50,
                                type = RecordType.EXPENSE,
                                sourceApp = "微信支付(模拟测试)"
                            )
                        } else {
                            Toast.makeText(context, "请先开启第 1 项「悬浮窗权限」", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF8FA3))
                ) {
                    Text("🍬 模拟微信付款 ¥28.50（测试弹窗）", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun PermissionRowCard(
    title: String,
    desc: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF3E3229))
                Spacer(Modifier.height(4.dp))
                Text(desc, fontSize = 12.sp, color = Color(0xFF8C7A6B))
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .background(
                        color = if (granted) Color(0xFFCDEAC0) else Color(0xFFFFD6E0),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (granted) "已开启 ✓" else "去开启",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (granted) Color(0xFF2D6A4F) else Color(0xFFB51744)
                )
            }
        }
    }
}

private fun isAccessibilityEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabled.contains(context.packageName)
}

private fun isNotificationListenerEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    ) ?: return false
    return enabled.contains(context.packageName)
}

private fun isBatteryOptimizationIgnored(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}
