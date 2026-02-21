data class WeatherResponse(
    val main: MainStats,
    val weather: List<WeatherDescription>,
    val name: String // Város neve
)

data class MainStats(val temp: Double, val humidity: Int)
data class WeatherDescription(val description: String, val icon: String)