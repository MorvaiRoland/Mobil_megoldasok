package com.example.my_dashboard

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query as RetrofitQuery

// ==========================================
// API KULCSOK
// ==========================================
object ApiKeys {
    const val WEATHER_API_KEY = "0c0893886dd2a3b96c002e20635778f9"
    const val NEWS_API_KEY = "pub_3e1d861f8c2242108d3da61e6abdaabd"
}

// ==========================================
// API INTERFÉSZEK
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
    @GET("api/1/news")
    suspend fun getTopHeadlines(@RetrofitQuery("country") country: String?, @RetrofitQuery("language") language: String?, @RetrofitQuery("apikey") apiKey: String): NewsResponse
}

interface CryptoApi {
    @GET("api/v3/coins/markets")
    suspend fun getMarketData(@RetrofitQuery("vs_currency") currency: String = "huf", @RetrofitQuery("ids") ids: String = "bitcoin,ethereum,tether,binancecoin,solana,cardano,ripple,polkadot", @RetrofitQuery("order") order: String = "market_cap_desc", @RetrofitQuery("per_page") perPage: Int = 20): List<CryptoResponse>
}

// ==========================================
// RETROFIT KLIENS
// ==========================================
object RetrofitClient {
    private const val WEATHER_BASE_URL = "https://api.openweathermap.org/"
    private const val NEWS_BASE_URL = "https://newsdata.io/"
    private const val CRYPTO_BASE_URL = "https://api.coingecko.com/"

    val weatherApi: WeatherApi by lazy { Retrofit.Builder().baseUrl(WEATHER_BASE_URL).addConverterFactory(GsonConverterFactory.create()).build().create(WeatherApi::class.java) }
    val newsApi: NewsApi by lazy { Retrofit.Builder().baseUrl(NEWS_BASE_URL).addConverterFactory(GsonConverterFactory.create()).build().create(NewsApi::class.java) }
    val cryptoApi: CryptoApi by lazy { Retrofit.Builder().baseUrl(CRYPTO_BASE_URL).addConverterFactory(GsonConverterFactory.create()).build().create(CryptoApi::class.java) }
}