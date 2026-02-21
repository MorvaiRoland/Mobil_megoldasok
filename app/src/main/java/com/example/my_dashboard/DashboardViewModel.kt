package com.example.my_dashboard

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ==========================================
// ALAPVETŐ TÍPUSOK ÉS ÁLLAPOTOK
// ==========================================
enum class ThemeMode { LIGHT, DARK, SYSTEM }

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Home : Screen("home")
    object Market : Screen("market")
    object Tasks : Screen("tasks")
    object Expenses : Screen("expenses")
    object Goals : Screen("goals")
    object Settings : Screen("settings")
    object Onboarding : Screen("onboarding") // Ha esetleg később bekerül
}

sealed class DashboardUiState {
    object Loading : DashboardUiState()
    data class Success(
        val weather: WeatherResponse,
        val forecast: ForecastResponse,
        val news: List<Article>,
        val crypto: List<CryptoResponse>
    ) : DashboardUiState()
    data class Error(val message: String) : DashboardUiState()
}

// ==========================================
// VIEWMODEL
// ==========================================
class DashboardViewModel : ViewModel() {

    // --- Rendszer és Biztonsági Állapotok ---
    private var isInitialized = false
    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var db: AppDatabase

    // --- Téma és Beállítások ---
    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode = _themeMode.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(true)
    val notificationsEnabled = _notificationsEnabled.asStateFlow()

    private val _isHungarian = MutableStateFlow(true)
    val isHungarian = _isHungarian.asStateFlow()

    // --- Hálózati Adatok (API) ---
    private val _uiState = MutableStateFlow<DashboardUiState>(DashboardUiState.Loading)
    val uiState = _uiState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    // --- Helyi Adatbázis (Room) ---
    private val _todos = MutableStateFlow<List<Todo>>(emptyList())
    val todos = _todos.asStateFlow()

    private val _expenses = MutableStateFlow<List<Expense>>(emptyList())
    val expenses = _expenses.asStateFlow()

    val totalExpense = _expenses.map { list ->
        list.sumOf { it.amount }
    }.stateIn(viewModelScope, SharingStarted.Lazily, 0)

    // --- Napi Célok (Goals) ---
    private val _waterGoal = MutableStateFlow(0f)
    val waterGoal = _waterGoal.asStateFlow()

    private val _readingGoal = MutableStateFlow(0f)
    val readingGoal = _readingGoal.asStateFlow()

    private val _exerciseGoal = MutableStateFlow(0f)
    val exerciseGoal = _exerciseGoal.asStateFlow()

    // --- Extra Események (UI effektek) ---
    private val _triggerConfetti = MutableSharedFlow<Unit>()
    val triggerConfetti = _triggerConfetti.asSharedFlow()

    // API Kulcsok
    private val WEATHER_API_KEY = "0c0893886dd2a3b96c002e20635778f9"
    private val NEWS_API_KEY = "29bde3c4f39043b8904eb51cb4f5a776"

    // ==========================================
    // INICIALIZÁLÁS
    // ==========================================
    fun init(context: Context) {
        if (isInitialized) return // Megakadályozzuk a többszöri lefutást recompose esetén
        isInitialized = true

        sharedPreferences = context.getSharedPreferences("DashboardPrefs", Context.MODE_PRIVATE)

        // Beállítások betöltése
        loadSettings()

        // Napi célok ellenőrzése és betöltése
        checkAndResetDailyGoals()

        // Adatbázis inicializálása
        db = Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "dashboard-db"
        ).fallbackToDestructiveMigration().build()

        // Adatbázis figyelése (Flow)
        viewModelScope.launch { db.todoDao().getAllTodos().collect { _todos.value = it } }
        viewModelScope.launch { db.expenseDao().getAllExpenses().collect { _expenses.value = it } }

        // Utolsó keresés betöltése
        val savedCity = sharedPreferences.getString("saved_city", "Budapest") ?: "Budapest"
        _searchQuery.value = savedCity
        loadData(city = savedCity)
    }

    private fun loadSettings() {
        val savedTheme = sharedPreferences.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        _themeMode.value = try { ThemeMode.valueOf(savedTheme) } catch (e: Exception) { ThemeMode.SYSTEM }
        _notificationsEnabled.value = sharedPreferences.getBoolean("notifications", true)
    }

    private fun checkAndResetDailyGoals() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val todayStr = sdf.format(Date())
        val lastSavedDate = sharedPreferences.getString("last_opened_date", "")

        if (todayStr != lastSavedDate) {
            // Új nap: Nullázás
            _waterGoal.value = 0f
            _readingGoal.value = 0f
            _exerciseGoal.value = 0f

            sharedPreferences.edit()
                .putFloat("goal_water", 0f)
                .putFloat("goal_reading", 0f)
                .putFloat("goal_exercise", 0f)
                .putString("last_opened_date", todayStr)
                .apply()
        } else {
            // Ugyanaz a nap: Betöltés
            _waterGoal.value = sharedPreferences.getFloat("goal_water", 0f)
            _readingGoal.value = sharedPreferences.getFloat("goal_reading", 0f)
            _exerciseGoal.value = sharedPreferences.getFloat("goal_exercise", 0f)
        }
    }

    // ==========================================
    // FELHASZNÁLÓI INTERAKCIÓK (INTENT)
    // ==========================================

    // --- Célok (Goals) ---
    fun addWater(amount: Float) {
        val newVal = (_waterGoal.value + amount).coerceAtMost(2000f)
        _waterGoal.value = newVal
        sharedPreferences.edit().putFloat("goal_water", newVal).apply()
    }

    fun addReadingTime(minutes: Float) {
        val newVal = (_readingGoal.value + minutes).coerceAtMost(30f)
        _readingGoal.value = newVal
        sharedPreferences.edit().putFloat("goal_reading", newVal).apply()
    }

    fun addExerciseTime(minutes: Float) {
        val newVal = (_exerciseGoal.value + minutes).coerceAtMost(60f)
        _exerciseGoal.value = newVal
        sharedPreferences.edit().putFloat("goal_exercise", newVal).apply()
    }

    // --- Beállítások ---
    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        sharedPreferences.edit().putString("theme_mode", mode.name).apply()
    }

    fun toggleNotifications() {
        _notificationsEnabled.value = !_notificationsEnabled.value
        sharedPreferences.edit().putBoolean("notifications", _notificationsEnabled.value).apply()
    }

    fun clearAllData() {
        viewModelScope.launch {
            db.todoDao().deleteAllTodos()
            db.expenseDao().deleteAllExpenses()

            _waterGoal.value = 0f
            _readingGoal.value = 0f
            _exerciseGoal.value = 0f

            sharedPreferences.edit().clear().apply()
        }
    }

    // --- Teendők (Todos) ---
    fun addTodo(title: String) {
        if (title.isNotBlank()) {
            viewModelScope.launch { db.todoDao().insertTodo(Todo(title = title.trim())) }
        }
    }

    fun toggleTodo(todo: Todo) {
        viewModelScope.launch {
            val updatedTodo = todo.copy(isCompleted = !todo.isCompleted)
            db.todoDao().updateTodo(updatedTodo)

            // Konfetti robbantása, ha az összes feladat elkészült
            val updatedList = db.todoDao().getAllTodos().first()
            val isAllCompleted = updatedList.isNotEmpty() && updatedList.all {
                it.isCompleted || (it.id == updatedTodo.id && updatedTodo.isCompleted)
            }

            if (isAllCompleted) {
                _triggerConfetti.emit(Unit)
            }
        }
    }

    fun deleteTodo(todo: Todo) {
        viewModelScope.launch { db.todoDao().deleteTodo(todo) }
    }

    // --- Kiadások (Expenses) ---
    fun addExpense(title: String, amount: Int) {
        if (title.isNotBlank() && amount > 0) {
            viewModelScope.launch { db.expenseDao().insertExpense(Expense(title = title.trim(), amount = amount)) }
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch { db.expenseDao().deleteExpense(expense) }
    }

    // --- Egyéb interakciók ---
    fun triggerConfettiManually() {
        viewModelScope.launch { _triggerConfetti.emit(Unit) }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun searchCity() {
        if (_searchQuery.value.isNotBlank()) loadData(city = _searchQuery.value.trim())
    }

    fun loadByLocation(lat: Double, lon: Double) {
        loadData(lat = lat, lon = lon)
    }

    fun toggleLanguage() {
        _isHungarian.value = !_isHungarian.value
        loadData(city = _searchQuery.value.ifBlank { "Budapest" })
    }

    // ==========================================
    // HÁLÓZATI LEKÉRÉSEK (RETROFIT)
    // ==========================================
    private fun loadData(city: String? = null, lat: Double? = null, lon: Double? = null) {
        viewModelScope.launch {
            _uiState.value = DashboardUiState.Loading

            try {
                // Hírek API paraméterei nyelv alapján
                val countryParam = if (_isHungarian.value) null else "us"
                val queryParam = if (_isHungarian.value) "Hungary" else null

                // Időjárás lekérése (Koordináta vagy Városnév alapján)
                val weatherData = if (lat != null && lon != null) {
                    RetrofitClient.weatherApi.getWeatherByCoords(lat, lon, WEATHER_API_KEY)
                } else {
                    RetrofitClient.weatherApi.getWeatherByCity(city ?: "Budapest", WEATHER_API_KEY)
                }

                // Előrejelzés lekérése
                val forecastData = if (lat != null && lon != null) {
                    RetrofitClient.weatherApi.getForecastByCoords(lat, lon, WEATHER_API_KEY)
                } else {
                    RetrofitClient.weatherApi.getForecastByCity(city ?: "Budapest", WEATHER_API_KEY)
                }

                // Sikeres város keresés után mentjük az állapotot
                _searchQuery.value = weatherData.name
                sharedPreferences.edit().putString("saved_city", weatherData.name).apply()

                // Pénzügyi adatok (Ha elbukik, üres listát ad vissza, de nem omlik össze az app)
                val cryptoData = try {
                    RetrofitClient.cryptoApi.getMarketData()
                } catch (e: Exception) { emptyList() }

                // Hírek adatok
                val newsData = try {
                    RetrofitClient.newsApi.getTopHeadlines(countryParam, queryParam, NEWS_API_KEY)
                } catch (e: Exception) { NewsResponse(emptyList()) }

                // UI Állapot frissítése a sikeres adatokkal
                _uiState.value = DashboardUiState.Success(
                    weather = weatherData,
                    forecast = forecastData,
                    news = newsData.articles,
                    crypto = cryptoData
                )

            } catch (e: HttpException) {
                _uiState.value = DashboardUiState.Error(
                    if (e.code() == 404) "Nem található ilyen város." else "Szerver hiba: ${e.code()}"
                )
            } catch (e: IOException) {
                _uiState.value = DashboardUiState.Error("Nincs internetkapcsolat. Kérlek, ellenőrizd a hálózatot!")
            } catch (e: Exception) {
                _uiState.value = DashboardUiState.Error("Váratlan hiba történt az adatok betöltésekor.")
            }
        }
    }
}