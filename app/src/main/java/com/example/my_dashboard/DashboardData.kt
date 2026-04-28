package com.example.my_dashboard

import androidx.room.*
import kotlinx.coroutines.flow.Flow

// ==========================================
// 1. ADATMODELLEK
// ==========================================
data class WeatherResponse(val main: MainStats, val weather: List<WeatherDescription>, val name: String, val wind: WindStats, val sys: SysStats)
data class MainStats(val temp: Double, val feels_like: Double, val humidity: Int, val pressure: Int)
data class WeatherDescription(val main: String, val description: String, val icon: String)
data class WindStats(val speed: Double)
data class SysStats(val sunrise: Long, val sunset: Long, val country: String)

data class ForecastResponse(val list: List<ForecastItem>)
data class ForecastItem(val dt: Long, val main: MainStats, val weather: List<WeatherDescription>, val dt_txt: String)

data class NewsResponse(val results: List<Article>)
data class Article(val title: String, val description: String?, val image_url: String?, val source_id: String, val link: String?)

data class CryptoResponse(val id: String, val symbol: String, val name: String, val current_price: Double, val price_change_percentage_24h: Double, val image: String)

// ==========================================
// 2. HELYI ADATBÁZIS (ROOM)
// ==========================================
@Entity(tableName = "todos")
data class Todo(@PrimaryKey(autoGenerate = true) val id: Int = 0, val title: String, val isCompleted: Boolean = false)

@Dao
interface TodoDao {
    @androidx.room.Query("SELECT * FROM todos ORDER BY id DESC")
    fun getAllTodos(): Flow<List<Todo>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTodo(todo: Todo)

    @Update
    suspend fun updateTodo(todo: Todo)

    @Delete
    suspend fun deleteTodo(todo: Todo)

    @androidx.room.Query("DELETE FROM todos")
    suspend fun deleteAllTodos()
}

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val amount: Int,
    val date: Long,
    val isFixed: Boolean = false // Jelzi, hogy ez egy automata előfizetés-e
)

@Dao
interface ExpenseDao {
    @androidx.room.Query("SELECT * FROM expenses ORDER BY id DESC")
    fun getAllExpenses(): Flow<List<Expense>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: Expense)

    @Delete
    suspend fun deleteExpense(expense: Expense)

    @androidx.room.Query("DELETE FROM expenses")
    suspend fun deleteAllExpenses()
}

@Entity(tableName = "subscriptions")
data class Subscription(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val amount: Int,
    val billingDay: Int // Melyik napon vonják le (1-31)
)

@Dao
interface SubscriptionDao {
    @androidx.room.Query("SELECT * FROM subscriptions ORDER BY billingDay ASC")
    fun getAllSubscriptions(): Flow<List<Subscription>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubscription(sub: Subscription)

    @Delete
    suspend fun deleteSubscription(sub: Subscription)

    @androidx.room.Query("DELETE FROM subscriptions")
    suspend fun deleteAllSubscriptions()
}

@Database(entities = [Todo::class, Expense::class, Subscription::class], version = 5)
abstract class AppDatabase : RoomDatabase() {
    abstract fun todoDao(): TodoDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun subscriptionDao(): SubscriptionDao
}