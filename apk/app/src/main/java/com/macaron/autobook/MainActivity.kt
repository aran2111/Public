package com.macaron.autobook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.macaron.autobook.data.BookDatabase
import com.macaron.autobook.data.RecordType
import com.macaron.autobook.overlay.AutoBookPopupCard
import com.macaron.autobook.ui.HomeScreen
import com.macaron.autobook.ui.PermissionGuideScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val db = BookDatabase.getInstance(applicationContext)
        val dao = db.bookDao()
        CoroutineScope(Dispatchers.IO).launch { db.ensureSeeded() }

        setContent {
            MaterialTheme {
                var showPermissions by remember { mutableStateOf(false) }
                var showManualSheet by remember { mutableStateOf(false) }

                Box(modifier = Modifier.fillMaxSize()) {
                    if (showPermissions) {
                        PermissionGuideScreen(onBack = { showPermissions = false })
                    } else {
                        HomeScreen(
                            dao = dao,
                            onOpenPermissions = { showPermissions = true },
                            onOpenManualBook = { showManualSheet = true }
                        )
                    }

                    // 应用内手动记账浮层（复用与自动弹窗一致的卡通马卡龙面板）
                    if (showManualSheet) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0x66000000))
                                .clickable { showManualSheet = false },
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(bottom = 24.dp)
                                    .clickable(enabled = false) {}
                            ) {
                                AutoBookPopupCard(
                                    initialAmount = 0.0,
                                    initialType = RecordType.EXPENSE,
                                    sourceApp = "手动记账",
                                    dao = dao,
                                    allowManualAmountEdit = true,
                                    onSaveAndDismiss = { tx ->
                                        CoroutineScope(Dispatchers.IO).launch {
                                            dao.insertTransaction(tx)
                                        }
                                        showManualSheet = false
                                    },
                                    onDismiss = { showManualSheet = false }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
