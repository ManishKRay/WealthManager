package com.example.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class CryptoPriceQuote(
    val coinId: String,
    val priceInr: Double,
    val priceUsd: Double,
    val change24hPercent: Double
)

data class MutualFundNavQuote(
    val schemeCode: String,
    val schemeName: String,
    val nav: Double,
    val navDate: String
)

object LiveMarketApi {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val supportedCoins: List<Triple<String, String, String>> = listOf(
        Triple("bitcoin", "BTC", "Bitcoin"),
        Triple("ethereum", "ETH", "Ethereum"),
        Triple("solana", "SOL", "Solana"),
        Triple("tether", "USDT", "Tether USD"),
        Triple("binancecoin", "BNB", "BNB"),
        Triple("ripple", "XRP", "XRP"),
        Triple("cardano", "ADA", "Cardano"),
        Triple("dogecoin", "DOGE", "Dogecoin"),
        Triple("tron", "TRX", "TRON"),
        Triple("matic-network", "POL", "Polygon"),
        Triple("chainlink", "LINK", "Chainlink"),
        Triple("usd-coin", "USDC", "USD Coin")
    )

    /**
     * Fetches real-time INR, USD prices and 24h % change from CoinGecko free public API.
     */
    suspend fun fetchCryptoPrices(coinIds: List<String>): Result<Map<String, CryptoPriceQuote>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val distinctIds = coinIds.map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct()
                if (distinctIds.isEmpty()) return@runCatching emptyMap()
                val joined = distinctIds.joinToString(",")
                val url =
                    "https://api.coingecko.com/api/v3/simple/price?ids=$joined&vs_currencies=inr,usd&include_24hr_change=true"
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "application/json")
                    .header("User-Agent", "DhanVault-Android/1.0")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("CoinGecko HTTP ${response.code}")
                    }
                    val body = response.body?.string() ?: "{}"
                    val root = JSONObject(body)
                    val quotes = mutableMapOf<String, CryptoPriceQuote>()
                    for (id in distinctIds) {
                        val obj = root.optJSONObject(id) ?: continue
                        quotes[id] = CryptoPriceQuote(
                            coinId = id,
                            priceInr = obj.optDouble("inr", 0.0),
                            priceUsd = obj.optDouble("usd", 0.0),
                            change24hPercent = obj.optDouble("inr_24h_change", obj.optDouble("usd_24h_change", 0.0))
                        )
                    }
                    quotes
                }
            }
        }

    /**
     * Fetches latest Indian Mutual Fund NAV from free public AMFI / MFapi.in endpoint.
     */
    suspend fun fetchMutualFundNav(schemeCode: String): Result<MutualFundNavQuote> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = schemeCode.trim()
                require(clean.isNotEmpty() && clean.all { it.isDigit() }) {
                    "Enter a numeric AMFI scheme code (e.g., 122639)"
                }
                val request = Request.Builder()
                    .url("https://api.mfapi.in/mf/$clean")
                    .header("Accept", "application/json")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("MFapi HTTP ${response.code}")
                    }
                    val root = JSONObject(response.body?.string() ?: "{}")
                    val meta = root.optJSONObject("meta")
                    val data = root.optJSONArray("data")
                    if (data == null || data.length() == 0) {
                        throw IllegalStateException("No NAV data found for scheme $clean")
                    }
                    val latest = data.getJSONObject(0)
                    MutualFundNavQuote(
                        schemeCode = clean,
                        schemeName = meta?.optString("scheme_name", "Scheme $clean") ?: "Scheme $clean",
                        nav = latest.optString("nav", "0").toDoubleOrNull() ?: 0.0,
                        navDate = latest.optString("date", "")
                    )
                }
            }
        }
}
