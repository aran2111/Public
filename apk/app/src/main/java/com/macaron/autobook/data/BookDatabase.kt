package com.macaron.autobook.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

enum class RecordType(val label: String) {
    EXPENSE("支出"),
    INCOME("收入"),
    OTHER("其他")
}

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    val colorHex: Long,
    val type: RecordType,
    val isCustom: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val type: RecordType,
    val categoryId: Long,
    val categoryName: String,
    val categoryEmoji: String,
    val categoryColorHex: Long,
    val sourceApp: String,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class CategoryStat(
    val categoryName: String,
    val categoryEmoji: String,
    val categoryColorHex: Long,
    val totalAmount: Double
)

@Dao
interface BookDao {
    @Query("SELECT COUNT(*) FROM categories")
    suspend fun getCategoryCount(): Int

    @Query("SELECT * FROM categories WHERE type = :type ORDER BY sortOrder ASC, id ASC")
    fun getCategoriesByType(type: RecordType): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(list: List<CategoryEntity>)

    @Insert
    suspend fun insertTransaction(tx: TransactionEntity)

    @Delete
    suspend fun deleteTransaction(tx: TransactionEntity)

    @Query("""
        SELECT * FROM transactions
        WHERE type = :type AND timestamp BETWEEN :startMs AND :endMs
        ORDER BY timestamp DESC
    """)
    fun getTransactionsInRange(
        type: RecordType,
        startMs: Long,
        endMs: Long
    ): Flow<List<TransactionEntity>>

    @Query("""
        SELECT COALESCE(SUM(amount), 0.0) FROM transactions
        WHERE type = :type AND timestamp BETWEEN :startMs AND :endMs
    """)
    fun getTotalAmountInRange(
        type: RecordType,
        startMs: Long,
        endMs: Long
    ): Flow<Double>

    @Query("""
        SELECT categoryName, categoryEmoji, categoryColorHex, SUM(amount) AS totalAmount
        FROM transactions
        WHERE type = :type AND timestamp BETWEEN :startMs AND :endMs
        GROUP BY categoryName
        ORDER BY totalAmount DESC
    """)
    fun getCategoryStatsInRange(
        type: RecordType,
        startMs: Long,
        endMs: Long
    ): Flow<List<CategoryStat>>
}

@Database(
    entities = [CategoryEntity::class, TransactionEntity::class],
    version = 1,
    exportSchema = false
)
abstract class BookDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao

    suspend fun ensureSeeded() {
        val dao = bookDao()
        if (dao.getCategoryCount() == 0) {
            dao.insertCategories(defaultCategories())
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: BookDatabase? = null

        fun getInstance(context: Context): BookDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BookDatabase::class.java,
                    "qing_autobook.db"
                ).build().also { INSTANCE = it }
            }

        /** 完整覆盖 22 项预设支出分类 + 收入/其他分类 */
        fun defaultCategories(): List<CategoryEntity> {
            val expensePresets = listOf(
                // 基础分类（15 项）
                Triple("其他", "🧩", 0xFFE2E8F0),
                Triple("消费", "🛍️", 0xFFFFD6E0),
                Triple("餐饮", "🍜", 0xFFFFE5B4),
                Triple("购物", "🛒", 0xFFFFC8DD),
                Triple("转账", "💸", 0xFFCDEAC0),
                Triple("投资", "📈", 0xFFBDE0FE),
                Triple("住房", "🏠", 0xFFE2CFEA),
                Triple("交通", "🚌", 0xFFC4F1BE),
                Triple("水费", "💧", 0xFFCAF0F8),
                Triple("通讯", "📱", 0xFFD8E2DC),
                Triple("娱乐", "🎮", 0xFFFFD166),
                Triple("医疗", "💊", 0xFFFFB5A7),
                Triple("教育", "📚", 0xFFA2D2FF),
                Triple("红包", "🧧", 0xFFFFADAD),
                Triple("旅行", "✈️", 0xFFB8F2E6),
                // 扩展分类（7 项）
                Triple("借出", "🤝", 0xFFFDE4CF),
                Triple("还债", "🧾", 0xFFE9ECEF),
                Triple("美容", "💄", 0xFFFFCBF2),
                Triple("亲子", "🧸", 0xFFFFF1A8),
                Triple("人情社交", "🥂", 0xFFFAD2E1),
                Triple("宠物", "🐾", 0xFFE6CCB2),
                Triple("代付", "💳", 0xFFCDB4DB)
            ).mapIndexed { index, (name, emoji, color) ->
                CategoryEntity(
                    name = name,
                    emoji = emoji,
                    colorHex = color,
                    type = RecordType.EXPENSE,
                    sortOrder = index
                )
            }

            val incomePresets = listOf(
                Triple("工资", "💰", 0xFFCDEAC0),
                Triple("奖金", "🏆", 0xFFFFE5B4),
                Triple("兼职收入", "💻", 0xFFBDE0FE),
                Triple("理财收益", "🌱", 0xFFB8F2E6),
                Triple("红包收入", "🧧", 0xFFFFD6E0),
                Triple("报销", "📄", 0xFFE2CFEA)
            ).mapIndexed { index, (name, emoji, color) ->
                CategoryEntity(
                    name = name,
                    emoji = emoji,
                    colorHex = color,
                    type = RecordType.INCOME,
                    sortOrder = index
                )
            }

            val otherPresets = listOf(
                Triple("内部转账", "🔄", 0xFFD8E2DC),
                Triple("余额调整", "⚖️", 0xFFCAF0F8),
                Triple("垫付收回", "📥", 0xFFFDE4CF),
                Triple("代收代付", "🏷️", 0xFFCDB4DB)
            ).mapIndexed { index, (name, emoji, color) ->
                CategoryEntity(
                    name = name,
                    emoji = emoji,
                    colorHex = color,
                    type = RecordType.OTHER,
                    sortOrder = index
                )
            }

            return expensePresets + incomePresets + otherPresets
        }
    }
}
