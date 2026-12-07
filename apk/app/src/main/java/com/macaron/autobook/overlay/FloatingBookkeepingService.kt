package com.macaron.autobook.overlay

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.*
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.macaron.autobook.data.*
import com.macaron.autobook.ui.AddCustomCategoryInlinePanel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

class FloatingBookkeepingService : Service() {

    private lateinit var windowManager: WindowManager
    private var overlayView: ComposeView? = null
    private val lifecycleOwner = OverlayLifecycleOwner()

    companion object {
        private const val EXTRA_AMOUNT = "extra_amount"
        private const val EXTRA_SOURCE = "extra_source"

        fun show(context: Context, amount: Double, type: RecordType, sourceApp: String) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, FloatingBookkeepingService::class.java).apply {
                putExtra(EXTRA_AMOUNT, amount)
                putExtra(EXTRA_SOURCE, sourceApp)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startSilentForeground()
        lifecycleOwner.onCreate()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val amount = intent?.getDoubleExtra(EXTRA_AMOUNT, 0.0) ?: 0.0
        val sourceApp = intent?.getStringExtra(EXTRA_SOURCE) ?: "自动识别"
        // 严格按要求：弹窗默认选中「支出」
        showOverlayPopup(amount, RecordType.EXPENSE, sourceApp)
        return START_NOT_STICKY
    }

    private fun showOverlayPopup(amount: Double, initialType: RecordType, sourceApp: String) {
        removeOverlay()

        val db = BookDatabase.getInstance(applicationContext)
        val dao = db.bookDao()
        CoroutineScope(Dispatchers.IO).launch { db.ensureSeeded() }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM
            y = 48
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setContent {
                AutoBookPopupCard(
                    initialAmount = amount,
                    initialType = initialType,
                    sourceApp = sourceApp,
                    dao = dao,
                    allowManualAmountEdit = amount <= 0.0,
                    onSaveAndDismiss = { tx ->
                        CoroutineScope(Dispatchers.IO).launch {
                            dao.insertTransaction(tx)
                        }
                        removeOverlay()
                        stopSelf()
                    },
                    onDismiss = {
                        removeOverlay()
                        stopSelf()
                    }
                )
            }
        }

        lifecycleOwner.onResume()
        overlayView = view
        windowManager.addView(view, params)
    }

    private fun removeOverlay() {
        overlayView?.let {
            runCatching { windowManager.removeView(it) }
            overlayView = null
        }
    }

    private fun startSilentForeground() {
        val channelId = "qing_overlay_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "清 · 自动记账悬浮窗",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val notification = Notification.Builder(this, channelId)
            .setContentTitle("清 · 自动记账")
            .setContentText("已捕获支付金额，请点选分类入账")
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1001, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1001, notification)
        }
    }

    override fun onDestroy() {
        removeOverlay()
        lifecycleOwner.onDestroy()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    fun onCreate() {
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    fun onResume() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
    }
}

@Composable
fun AutoBookPopupCard(
    initialAmount: Double,
    initialType: RecordType,
    sourceApp: String,
    dao: BookDao,
    allowManualAmountEdit: Boolean = false,
    onSaveAndDismiss: (TransactionEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf(initialType) }
    var showAddInline by remember { mutableStateOf(false) }
    var amountText by remember {
        mutableStateOf(
            if (initialAmount > 0.0) String.format(Locale.US, "%.2f", initialAmount) else ""
        )
    }

    val categories by dao.getCategoriesByType(selectedType).collectAsState(initial = emptyList())

    val accentColor = when (selectedType) {
        RecordType.EXPENSE -> Color(0xFFFF8FA3)
        RecordType.INCOME -> Color(0xFF5EC99F)
        RecordType.OTHER -> Color(0xFFA594F9)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFFFFFBF5),
        shadowElevation = 16.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // 顶部：支出 / 收入 / 其他 切换 + 关闭
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFFF3EAE0))
                        .padding(3.dp)
                ) {
                    RecordType.entries.forEach { type ->
                        val active = selectedType == type
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (active) accentColor else Color.Transparent)
                                .clickable {
                                    selectedType = type
                                    showAddInline = false
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = type.label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else Color(0xFF6B5E54)
                            )
                        }
                    }
                }
                Text(
                    text = "✕",
                    fontSize = 18.sp,
                    color = Color(0xFF9E8E82),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onDismiss() }
                        .padding(8.dp)
                )
            }

            Spacer(Modifier.height(10.dp))

            // 自动预填金额区（手动记账模式时可直接输入）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .border(1.dp, Color(0xFFF3E8DC), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "清 · $sourceApp",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF8C7A6B)
                )
                if (allowManualAmountEdit) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { input ->
                            if (input.matches(Regex("^\d{0,6}(\.\d{0,2})?$"))) {
                                amountText = input
                            }
                        },
                        placeholder = { Text("输入金额", fontSize = 14.sp) },
                        prefix = { Text("¥", fontWeight = FontWeight.Bold, color = accentColor) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.width(150.dp)
                    )
                } else {
                    Text(
                        text = "¥${String.format(Locale.US, "%.2f", initialAmount)}",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            if (showAddInline) {
                AddCustomCategoryInlinePanel(
                    type = selectedType,
                    onCancel = { showAddInline = false },
                    onConfirm = { name, emoji, colorHex ->
                        CoroutineScope(Dispatchers.IO).launch {
                            dao.insertCategory(
                                CategoryEntity(
                                    name = name,
                                    emoji = emoji,
                                    colorHex = colorHex,
                                    type = selectedType,
                                    isCustom = true,
                                    sortOrder = 999
                                )
                            )
                        }
                        showAddInline = false
                    }
                )
            } else {
                // 卡通圆润分类网格（单手友好，一键入账）
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier.heightIn(max = 270.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(categories) { cat ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    val finalAmount = amountText.toDoubleOrNull() ?: initialAmount
                                    if (finalAmount > 0.0) {
                                        onSaveAndDismiss(
                                            TransactionEntity(
                                                amount = finalAmount,
                                                type = selectedType,
                                                categoryId = cat.id,
                                                categoryName = cat.name,
                                                categoryEmoji = cat.emoji,
                                                categoryColorHex = cat.colorHex,
                                                sourceApp = sourceApp
                                            )
                                        )
                                    }
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color(cat.colorHex)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = cat.emoji, fontSize = 20.sp)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = cat.name,
                                fontSize = 11.sp,
                                color = Color(0xFF4A3F35),
                                maxLines = 1
                            )
                        }
                    }

                    // 分类面板底部固定「添加」按钮
                    item {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showAddInline = true }
                                .padding(vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFF3EAE0))
                                    .border(1.5.dp, Color(0xFFD6C7B8), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = "+", fontSize = 22.sp, color = Color(0xFF7D6B5D))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("添加", fontSize = 11.sp, color = Color(0xFF7D6B5D))
                        }
                    }
                }
            }
        }
    }
}
