package com.example.my_dashboard

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query as RetrofitQuery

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

data class NewsResponse(val articles: List<Article>)
data class Article(val title: String, val description: String?, val urlToImage: String?, val source: Source, val url: String?)
data class Source(val name: String)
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
data class Expense(@PrimaryKey(autoGenerate = true) val id: Int = 0, val title: String, val amount: Int)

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

@Database(entities = [Todo::class, Expense::class], version = 3)
abstract class AppDatabase : RoomDatabase() {
    abstract fun todoDao(): TodoDao
    abstract fun expenseDao(): ExpenseDao
}

// ==========================================
// 3. API INTERFÉSZEK ÉS KLIENS
// ==========================================
interface WeatherApi {
    @GET("data/2.5/weather")
    suspend fun getWeatherByCity(@RetrofitQuery("q") city: String, @RetrofitQuery("appid") apiKey: String, @RetrofitQuery("units") units: String = "metric", @RetrofitQuery("lang") lang: String = "hu"): WeatherResponse

    @GET("data/2.5/weather")
    suspend fun getWeatherByCoords(@RetrofitQuery("lat") lat: Double, @RetrofitQuery("lon") lon: Double, @RetrofitQuery("appid") apiKey: String, @RetrofitQuery("units") units: String = "metric", @RetrofitQuery("lang") lang: String = "hu"): WeatherResponse

    @GET("data/2.5/forecast")
    suspend fun getForecastByCity(@RetrofitQuery("q") city: String, @RetrofitQuery("appid") apiKey: String, @RetrofitQuery("units") units: String = "metric", @RetrofitQuery("lang") lang: String = "hu"): ForecastResponse

    @GET("data/2.5/forecast")
    suspend fun getForecastByCoords(@RetrofitQuery("lat") lat: Double, @RetrofitQuery("lon") lon: Double, @RetrofitQuery("appid") apiKey: String, @RetrofitQuery("units") units: String = "metric", @RetrofitQuery("lang") lang: String = "hu"): ForecastResponse
}

interface NewsApi {
    @GET("v2/top-headlines")
    suspend fun getTopHeadlines(@RetrofitQuery("country") country: String?, @RetrofitQuery("q") query: String?, @RetrofitQuery("apiKey") apiKey: String): NewsResponse
}

interface CryptoApi {
    @GET("api/v3/coins/markets")
    suspend fun getMarketData(@RetrofitQuery("vs_currency") currency: String = "huf", @RetrofitQuery("ids") ids: String = "bitcoin,ethereum,tether,binancecoin,solana,cardano,ripple,polkadot", @RetrofitQuery("order") order: String = "market_cap_desc", @RetrofitQuery("per_page") perPage: Int = 20): List<CryptoResponse>
}

object RetrofitClient {
    private const val WEATHER_BASE_URL = "https://api.openweathermap.org/"
    private const val NEWS_BASE_URL = "https://newsapi.org/"
    private const val CRYPTO_BASE_URL = "https://api.coingecko.com/"

    val weatherApi: WeatherApi by lazy { Retrofit.Builder().baseUrl(WEATHER_BASE_URL).addConverterFactory(GsonConverterFactory.create()).build().create(WeatherApi::class.java) }
    val newsApi: NewsApi by lazy { Retrofit.Builder().baseUrl(NEWS_BASE_URL).addConverterFactory(GsonConverterFactory.create()).build().create(NewsApi::class.java) }
    val cryptoApi: CryptoApi by lazy { Retrofit.Builder().baseUrl(CRYPTO_BASE_URL).addConverterFactory(GsonConverterFactory.create()).build().create(CryptoApi::class.java) }
}