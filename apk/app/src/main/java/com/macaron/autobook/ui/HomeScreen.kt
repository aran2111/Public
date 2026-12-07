package com.macaron.autobook.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macaron.autobook.data.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

enum class BillPeriod(val label: String) {
    WEEK("周账单"),
    MONTH("月账单"),
    YEAR("年账单")
}

@Composable
fun HomeScreen(
    dao: BookDao,
    onOpenPermissions: () -> Unit,
    onOpenManualBook: () -> Unit
) {
    var selectedPeriod by remember { mutableStateOf(BillPeriod.MONTH) }
    var selectedType by remember { mutableStateOf(RecordType.EXPENSE) }
    var periodOffset by remember { mutableIntStateOf(0) }

    val (startMs, endMs, periodTitle) = remember(selectedPeriod, periodOffset) {
        computeDateRange(selectedPeriod, periodOffset)
    }

    val totalExpense by dao.getTotalAmountInRange(RecordType.EXPENSE, startMs, endMs)
        .collectAsState(initial = 0.0)
    val totalIncome by dao.getTotalAmountInRange(RecordType.INCOME, startMs, endMs)
        .collectAsState(initial = 0.0)
    val stats by dao.getCategoryStatsInRange(selectedType, startMs, endMs)
        .collectAsState(initial = emptyList())
    val transactions by dao.getTransactionsInRange(selectedType, startMs, endMs)
        .collectAsState(initial = emptyList())

    val currentTotal = if (selectedType == RecordType.EXPENSE) totalExpense else totalIncome
    val themeColor = if (selectedType == RecordType.EXPENSE) Color(0xFFFF8FA3) else Color(0xFF5EC99F)

    Scaffold(
        containerColor = Color(0xFFFFFBF5),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onOpenManualBook,
                containerColor = Color(0xFFFF8FA3),
                contentColor = Color.White,
                shape = RoundedCornerShape(24.dp)
            ) {
                Text("✨ 记一笔", fontWeight = FontWeight.Bold)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 88.dp)
        ) {
            // 1. 顶部标题与自动记账权限入口
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🌱 清 · 自动记账",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF3E3229)
                    )
                    Surface(
                        onClick = onOpenPermissions,
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFFFFE5B4)
                    ) {
                        Text(
                            text = "⚙️ 自动弹窗权限",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF6B4F1D),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // 2. 周账单 / 月账单 / 年账单 三合一切换
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFFF3EAE0))
                        .padding(4.dp)
                ) {
                    BillPeriod.entries.forEach { period ->
                        val active = selectedPeriod == period
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (active) Color.White else Color.Transparent)
                                .clickable {
                                    selectedPeriod = period
                                    periodOffset = 0
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = period.label,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color(0xFF3E3229) else Color(0xFF8C7A6B)
                            )
                        }
                    }
                }
            }

            // 3. 周期翻页 + 支出/收入切换 + 汇总数据
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    shadowElevation = 2.dp
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("◀", modifier = Modifier.clickable { periodOffset-- }.padding(6.dp))
                                Text(periodTitle, fontWeight = FontWeight.Bold, color = Color(0xFF4A3F35))
                                Text("▶", modifier = Modifier.clickable { if (periodOffset < 0) periodOffset++ }.padding(6.dp))
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFFF6EFE7))
                                    .padding(3.dp)
                            ) {
                                listOf(RecordType.EXPENSE, RecordType.INCOME).forEach { type ->
                                    val active = selectedType == type
                                    val pillColor = if (type == RecordType.EXPENSE) Color(0xFFFF8FA3) else Color(0xFF5EC99F)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(13.dp))
                                            .background(if (active) pillColor else Color.Transparent)
                                            .clickable { selectedType = type }
                                            .padding(horizontal = 14.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = type.label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (active) Color.White else Color(0xFF7D6B5D)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "${selectedPeriod.label}总${selectedType.label}",
                            fontSize = 13.sp,
                            color = Color(0xFF8C7A6B)
                        )
                        Text(
                            text = "¥ ${String.format(Locale.US, "%.2f", currentTotal)}",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = themeColor
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text("总支出 ¥${String.format(Locale.US, "%.2f", totalExpense)}", fontSize = 12.sp, color = Color(0xFF8C7A6B))
                            Text("总收入 ¥${String.format(Locale.US, "%.2f", totalIncome)}", fontSize = 12.sp, color = Color(0xFF8C7A6B))
                            Text("结余 ¥${String.format(Locale.US, "%.2f", totalIncome - totalExpense)}", fontSize = 12.sp, color = Color(0xFF5E5045))
                        }
                    }
                }
            }

            // 4. 分类占比统计卡片
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White,
                    shadowElevation = 2.dp
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("🍰 分类占比统计", fontWeight = FontWeight.Bold, color = Color(0xFF3E3229))
                        Spacer(Modifier.height(14.dp))
                        if (stats.isEmpty()) {
                            Text("本周期暂无${selectedType.label}记录，快去记一笔吧~", color = Color(0xFFA09083), fontSize = 13.sp)
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CartoonDonutChart(stats = stats, total = currentTotal, modifier = Modifier.size(110.dp))
                                Spacer(Modifier.width(16.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    stats.take(5).forEach { stat ->
                                        val pct = if (currentTotal > 0) (stat.totalAmount / currentTotal * 100) else 0.0
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("${stat.categoryEmoji} ${stat.categoryName}", fontSize = 13.sp)
                                            Text(
                                                "${String.format(Locale.US, "%.1f", pct)}%  ¥${String.format(Locale.US, "%.2f", stat.totalAmount)}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF5E5045)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. 明细列表
            item {
                Text("📒 ${selectedType.label}明细（${transactions.size} 笔）", fontWeight = FontWeight.Bold, color = Color(0xFF3E3229))
            }
            items(transactions, key = { it.id }) { tx ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(tx.categoryColorHex)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(tx.categoryEmoji, fontSize = 20.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.categoryName, fontWeight = FontWeight.Bold, color = Color(0xFF3E3229))
                            Text(
                                "${tx.sourceApp} · ${SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(tx.timestamp))}",
                                fontSize = 11.sp,
                                color = Color(0xFF9E8E82)
                            )
                        }
                        Text(
                            text = "${if (tx.type == RecordType.EXPENSE) "-" else "+"}¥${String.format(Locale.US, "%.2f", tx.amount)}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = themeColor
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "🗑️",
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    CoroutineScope(Dispatchers.IO).launch {
                                        dao.deleteTransaction(tx)
                                    }
                                }
                                .padding(6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CartoonDonutChart(stats: List<CategoryStat>, total: Double, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        var startAngle = -90f
        stats.forEach { stat ->
            val sweep = if (total > 0) (stat.totalAmount / total * 360.0).toFloat() else 0f
            drawArc(
                color = Color(stat.categoryColorHex),
                startAngle = startAngle,
                sweepAngle = (sweep - 3f).coerceAtLeast(1f),
                useCenter = false,
                style = Stroke(width = 24f, cap = StrokeCap.Round)
            )
            startAngle += sweep
        }
    }
}

fun computeDateRange(period: BillPeriod, offset: Int): Triple<Long, Long, String> {
    val cal = Calendar.getInstance()
    cal.firstDayOfWeek = Calendar.MONDAY
    return when (period) {
        BillPeriod.WEEK -> {
            cal.add(Calendar.WEEK_OF_YEAR, offset)
            cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0)
            val start = cal.timeInMillis
            cal.add(Calendar.DAY_OF_WEEK, 6)
            cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59); cal.set(Calendar.SECOND, 59)
            val fmt = SimpleDateFormat("MM/dd", Locale.CHINA)
            Triple(start, cal.timeInMillis, "${fmt.format(Date(start))} - ${fmt.format(Date(cal.timeInMillis))}")
        }
        BillPeriod.MONTH -> {
            cal.add(Calendar.MONTH, offset)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0)
            val start = cal.timeInMillis
            cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
            cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59); cal.set(Calendar.SECOND, 59)
            Triple(start, cal.timeInMillis, SimpleDateFormat("yyyy年MM月", Locale.CHINA).format(Date(start)))
        }
        BillPeriod.YEAR -> {
            cal.add(Calendar.YEAR, offset)
            cal.set(Calendar.MONTH, Calendar.JANUARY); cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0)
            val start = cal.timeInMillis
            cal.set(Calendar.MONTH, Calendar.DECEMBER); cal.set(Calendar.DAY_OF_MONTH, 31)
            cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59); cal.set(Calendar.SECOND, 59)
            Triple(start, cal.timeInMillis, "${cal.get(Calendar.YEAR)}年")
        }
    }
}
