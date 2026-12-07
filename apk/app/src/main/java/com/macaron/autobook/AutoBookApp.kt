package com.macaron.autobook

import android.app.Application
import com.macaron.autobook.data.BookDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AutoBookApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // 首次启动即初始化数据库与 22 项预设支出分类
        CoroutineScope(Dispatchers.IO).launch {
            BookDatabase.getInstance(this@AutoBookApp).ensureSeeded()
        }
    }
}
