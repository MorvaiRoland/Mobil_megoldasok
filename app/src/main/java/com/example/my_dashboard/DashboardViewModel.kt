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
import java.util.Calendar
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
    object Onboarding : Screen("onboarding")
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

    private var isInitialized = false
    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var db: AppDatabase

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode = _themeMode.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(true)
    val notificationsEnabled = _notificationsEnabled.asStateFlow()

    private val _isHungarian = MutableStateFlow(true)
    val isHungarian = _isHungarian.asStateFlow()

    private val _uiState = MutableStateFlow<DashboardUiState>(DashboardUiState.Loading)
    val uiState = _uiState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _todos = MutableStateFlow<List<Todo>>(emptyList())
    val todos = _todos.asStateFlow()

    private val _expenses = MutableStateFlow<List<Expense>>(emptyList())
    val expenses = _expenses.asStateFlow()

    private val _subscriptions = MutableStateFlow<List<Subscription>>(emptyList())
    val subscriptions = _subscriptions.asStateFlow()

    private val _monthlyBudget = MutableStateFlow(200000) // Alapértelmezett keret
    val monthlyBudget = _monthlyBudget.asStateFlow()

    val totalExpense = _expenses.map { list -> list.sumOf { it.amount } }.stateIn(viewModelScope, SharingStarted.Lazily, 0)
    val fixedExpenseTotal = _expenses.map { list -> list.filter { it.isFixed }.sumOf { it.amount } }.stateIn(viewModelScope, SharingStarted.Lazily, 0)
    val variableExpenseTotal = _expenses.map { list -> list.filter { !it.isFixed }.sumOf { it.amount } }.stateIn(viewModelScope, SharingStarted.Lazily, 0)

    private val _waterGoal = MutableStateFlow(0f)
    val waterGoal = _waterGoal.asStateFlow()

    private val _readingGoal = MutableStateFlow(0f)
    val readingGoal = _readingGoal.asStateFlow()

    private val _exerciseGoal = MutableStateFlow(0f)
    val exerciseGoal = _exerciseGoal.asStateFlow()

    private val _triggerConfetti = MutableSharedFlow<Unit>()
    val triggerConfetti = _triggerConfetti.asSharedFlow()

    // --- Profil Adatok ---
    private val _userName = MutableStateFlow("Morvai Roland")
    val userName = _userName.asStateFlow()

    private val _userStatus = MutableStateFlow("Nexus ID Online")
    val userStatus = _userStatus.asStateFlow()

    fun init(context: Context) {
        if (isInitialized) return
        isInitialized = true

        sharedPreferences = context.getSharedPreferences("DashboardPrefs", Context.MODE_PRIVATE)

        loadSettings()
        checkAndResetDailyGoals()

        db = Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "dashboard-db")
            .fallbackToDestructiveMigration().build()

        viewModelScope.launch { db.todoDao().getAllTodos().collect { _todos.value = it } }
        viewModelScope.launch { db.expenseDao().getAllExpenses().collect { _expenses.value = it } }
        viewModelScope.launch {
            db.subscriptionDao().getAllSubscriptions().collect {
                _subscriptions.value = it
                processAutoDeductions(it) // Levonások ellenőrzése
            }
        }

        val savedCity = sharedPreferences.getString("saved_city", "Debrecen") ?: "Debrecen"
        _searchQuery.value = savedCity
        loadData(city = savedCity)
    }

    private fun loadSettings() {
        val savedTheme = sharedPreferences.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        _themeMode.value = try { ThemeMode.valueOf(savedTheme) } catch (e: Exception) { ThemeMode.SYSTEM }
        _notificationsEnabled.value = sharedPreferences.getBoolean("notifications", true)
        _monthlyBudget.value = sharedPreferences.getInt("monthly_budget", 200000)

        _userName.value = sharedPreferences.getString("user_name", "Morvai Roland") ?: "Morvai Roland"
        _userStatus.value = sharedPreferences.getString("user_status", "Nexus ID Online") ?: "Nexus ID Online"
    }

    // AUTOMATA ELŐFIZETÉS LEVONÓ LOGIKA
    private fun processAutoDeductions(subs: List<Subscription>) {
        viewModelScope.launch {
            val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("Europe/Budapest"))
            val currentDay = cal.get(Calendar.DAY_OF_MONTH)
            val monthKey = "${cal.get(Calendar.YEAR)}_${cal.get(Calendar.MONTH)}"

            subs.forEach { sub ->
                // Ha eljött a fordulónap (vagy már elmúlt ebben a hónapban)
                if (currentDay >= sub.billingDay) {
                    val prefKey = "paid_sub_${sub.id}_$monthKey"
                    if (!sharedPreferences.getBoolean(prefKey, false)) {
                        // Még nem vontuk le ebben a hónapban -> Rögzítjük
                        db.expenseDao().insertExpense(
                            Expense(title = sub.name, amount = sub.amount, date = System.currentTimeMillis(), isFixed = true)
                        )
                        sharedPreferences.edit().putBoolean(prefKey, true).apply()
                    }
                }
            }
        }
    }

    private fun checkAndResetDailyGoals() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale("hu", "HU"))
        sdf.timeZone = java.util.TimeZone.getTimeZone("Europe/Budapest")
        val todayStr = sdf.format(Date())
        val lastSavedDate = sharedPreferences.getString("last_opened_date", "")

        if (todayStr != lastSavedDate) {
            _waterGoal.value = 0f
            _readingGoal.value = 0f
            _exerciseGoal.value = 0f

            sharedPreferences.edit().putFloat("goal_water", 0f).putFloat("goal_reading", 0f).putFloat("goal_exercise", 0f).putString("last_opened_date", todayStr).apply()
        } else {
            _waterGoal.value = sharedPreferences.getFloat("goal_water", 0f)
            _readingGoal.value = sharedPreferences.getFloat("goal_reading", 0f)
            _exerciseGoal.value = sharedPreferences.getFloat("goal_exercise", 0f)
        }
    }

    fun updateMonthlyBudget(newBudget: Int) {
        _monthlyBudget.value = newBudget
        sharedPreferences.edit().putInt("monthly_budget", newBudget).apply()
    }

    fun updateProfile(name: String, status: String) {
        if (name.isNotBlank()) {
            _userName.value = name.trim()
            sharedPreferences.edit().putString("user_name", name.trim()).apply()
        }
        if (status.isNotBlank()) {
            _userStatus.value = status.trim()
            sharedPreferences.edit().putString("user_status", status.trim()).apply()
        }
    }

    fun addSubscription(name: String, amount: Int, billingDay: Int) {
        viewModelScope.launch { db.subscriptionDao().insertSubscription(Subscription(name = name, amount = amount, billingDay = billingDay)) }
    }

    fun deleteSubscription(sub: Subscription) {
        viewModelScope.launch { db.subscriptionDao().deleteSubscription(sub) }
    }

    fun addWater(amount: Float) { val newVal = (_waterGoal.value + amount).coerceAtMost(2000f); _waterGoal.value = newVal; sharedPreferences.edit().putFloat("goal_water", newVal).apply() }
    fun addReadingTime(minutes: Float) { val newVal = (_readingGoal.value + minutes).coerceAtMost(30f); _readingGoal.value = newVal; sharedPreferences.edit().putFloat("goal_reading", newVal).apply() }
    fun addExerciseTime(minutes: Float) { val newVal = (_exerciseGoal.value + minutes).coerceAtMost(60f); _exerciseGoal.value = newVal; sharedPreferences.edit().putFloat("goal_exercise", newVal).apply() }
    fun setThemeMode(mode: ThemeMode) { _themeMode.value = mode; sharedPreferences.edit().putString("theme_mode", mode.name).apply() }
    fun toggleNotifications() { _notificationsEnabled.value = !_notificationsEnabled.value; sharedPreferences.edit().putBoolean("notifications", _notificationsEnabled.value).apply() }

    fun clearAllData() {
        viewModelScope.launch {
            db.todoDao().deleteAllTodos()
            db.expenseDao().deleteAllExpenses()
            db.subscriptionDao().deleteAllSubscriptions()
            _waterGoal.value = 0f; _readingGoal.value = 0f; _exerciseGoal.value = 0f
            sharedPreferences.edit().clear().apply()
        }
    }

    fun addTodo(title: String) { if (title.isNotBlank()) { viewModelScope.launch { db.todoDao().insertTodo(Todo(title = title.trim())) } } }
    fun toggleTodo(todo: Todo) {
        viewModelScope.launch {
            val updatedTodo = todo.copy(isCompleted = !todo.isCompleted)
            db.todoDao().updateTodo(updatedTodo)
            val updatedList = db.todoDao().getAllTodos().first()
            if (updatedList.isNotEmpty() && updatedList.all { it.isCompleted || (it.id == updatedTodo.id && updatedTodo.isCompleted) }) { _triggerConfetti.emit(Unit) }
        }
    }
    fun deleteTodo(todo: Todo) { viewModelScope.launch { db.todoDao().deleteTodo(todo) } }

    fun addExpense(title: String, amount: Int) {
        if (title.isNotBlank() && amount > 0) {
            viewModelScope.launch { db.expenseDao().insertExpense(Expense(title = title.trim(), amount = amount, date = System.currentTimeMillis())) }
        }
    }

    fun deleteExpense(expense: Expense) { viewModelScope.launch { db.expenseDao().deleteExpense(expense) } }
    fun triggerConfettiManually() { viewModelScope.launch { _triggerConfetti.emit(Unit) } }
    fun onSearchQueryChanged(query: String) { _searchQuery.value = query }
    fun searchCity() { if (_searchQuery.value.isNotBlank()) loadData(city = _searchQuery.value.trim()) }
    fun loadByLocation(lat: Double, lon: Double) { loadData(lat = lat, lon = lon) }
    fun toggleLanguage() { _isHungarian.value = !_isHungarian.value; fetchNewsOnly() }

    private fun fetchNewsOnly() {
        val currentState = _uiState.value
        if (currentState is DashboardUiState.Success) {
            viewModelScope.launch {
                try {
                    val countryParam = if (_isHungarian.value) "hu" else "us"
                    val langParam = if (_isHungarian.value) "hu" else "en"

                    // JAVÍTVA: Az ApiKeys object-ből hívjuk a kulcsot
                    val newsData = RetrofitClient.newsApi.getTopHeadlines(countryParam, langParam, ApiKeys.NEWS_API_KEY)

                    _uiState.value = currentState.copy(news = newsData.results)
                } catch (e: Exception) {}
            }
        } else { loadData(city = _searchQuery.value.ifBlank { "Debrecen" }) }
    }

    private fun loadData(city: String? = null, lat: Double? = null, lon: Double? = null) {
        viewModelScope.launch {
            _uiState.value = DashboardUiState.Loading
            try {
                val countryParam = if (_isHungarian.value) "hu" else "us"
                val langParam = if (_isHungarian.value) "hu" else "en"

                // JAVÍTVA: Az ApiKeys object-ből hívjuk a kulcsot mindenhol
                val weatherData = if (lat != null && lon != null) RetrofitClient.weatherApi.getWeatherByCoords(lat, lon, ApiKeys.WEATHER_API_KEY) else RetrofitClient.weatherApi.getWeatherByCity(city ?: "Debrecen", ApiKeys.WEATHER_API_KEY)
                val forecastData = if (lat != null && lon != null) RetrofitClient.weatherApi.getForecastByCoords(lat, lon, ApiKeys.WEATHER_API_KEY) else RetrofitClient.weatherApi.getForecastByCity(city ?: "Debrecen", ApiKeys.WEATHER_API_KEY)

                _searchQuery.value = weatherData.name
                sharedPreferences.edit().putString("saved_city", weatherData.name).apply()

                val cryptoData = try { RetrofitClient.cryptoApi.getMarketData() } catch (e: Exception) { emptyList() }
                val newsData = try { RetrofitClient.newsApi.getTopHeadlines(countryParam, langParam, ApiKeys.NEWS_API_KEY) } catch (e: Exception) { NewsResponse(emptyList()) }

                _uiState.value = DashboardUiState.Success(weather = weatherData, forecast = forecastData, news = newsData.results, crypto = cryptoData)
            } catch (e: Exception) { _uiState.value = DashboardUiState.Error("Hiba történt az adatok betöltésekor.") }
        }
    }
}