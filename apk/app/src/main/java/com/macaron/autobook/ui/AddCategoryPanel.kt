package com.macaron.autobook.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macaron.autobook.data.RecordType

private val EMOJI_CHOICES = listOf(
    "🧁", "🧋", "🍓", "🐱", "🎀", "🎵", "🏀", "🚗", "🎁", "🪴", "💡", "🧹", "☕", "🍰", "🏖️", "📦"
)

private val COLOR_CHOICES = listOf(
    0xFFFFD6E0L, 0xFFFFE5B4L, 0xFFCDEAC0L, 0xFFBDE0FEL,
    0xFFE2CFEAL, 0xFFCAF0F8L, 0xFFFFD166L, 0xFFFAD2E1L
)

@Composable
fun AddCustomCategoryInlinePanel(
    type: RecordType,
    onCancel: () -> Unit,
    onConfirm: (name: String, emoji: String, colorHex: Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedEmoji by remember { mutableStateOf(EMOJI_CHOICES.first()) }
    var selectedColor by remember { mutableStateOf(COLOR_CHOICES.first()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFFF3E8DC), RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "✨ 新增「${type.label}」自定义分类",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = Color(0xFF4A3F35)
        )

        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 6) name = it },
            placeholder = { Text("输入分类名称（最多6字）", fontSize = 13.sp) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Text("选择卡通图标", fontSize = 12.sp, color = Color(0xFF8C7A6B))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(EMOJI_CHOICES) { emoji ->
                val active = selectedEmoji == emoji
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (active) Color(selectedColor) else Color(0xFFF7F1EA))
                        .border(
                            width = if (active) 2.dp else 0.dp,
                            color = if (active) Color(0xFFFF8FA3) else Color.Transparent,
                            shape = CircleShape
                        )
                        .clickable { selectedEmoji = emoji },
                    contentAlignment = Alignment.Center
                ) {
                    Text(emoji, fontSize = 18.sp)
                }
            }
        }

        Text("选择马卡龙底色", fontSize = 12.sp, color = Color(0xFF8C7A6B))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(COLOR_CHOICES) { colorHex ->
                val active = selectedColor == colorHex
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(colorHex))
                        .border(
                            width = if (active) 2.5.dp else 1.dp,
                            color = if (active) Color(0xFF4A3F35) else Color(0xFFE5D9CC),
                            shape = CircleShape
                        )
                        .clickable { selectedColor = colorHex }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onCancel) {
                Text("取消", color = Color(0xFF8C7A6B))
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) {
                        onConfirm(trimmed, selectedEmoji, selectedColor)
                    }
                },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF8FA3)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("保存分类", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}
