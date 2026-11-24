package com.hilmipjbl.ayobalbalan

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

// ==================== 1. THESPORTSDB API (Explore & Detail Klub) ====================

interface SportsApiService {
    @GET("search_all_teams.php")
    suspend fun getTeamsByLeague(
        @Query("l") league: String
    ): TeamResponse

    @GET("searchteams.php")
    suspend fun searchTeams(
        @Query("t") teamName: String
    ): TeamResponse
}

object RetrofitClient {
    private const val BASE_URL = "https://www.thesportsdb.com/api/v1/json/123/"

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "Mozilla/5.0 (Android; Mobile; AyoBalbalan)")
                .build()
            chain.proceed(request)
        }
        .build()

    val api: SportsApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SportsApiService::class.java)
    }
}

// ==================== 2. ESPN PUBLIC API (Klasemen Liga Lengkap) ====================

data class EspnStandingsResponse(
    val children: List<EspnStandingGroup>?
)

data class EspnStandingGroup(
    val name: String?,
    val standings: EspnStandingTable?
)

data class EspnStandingTable(
    val entries: List<EspnStandingEntry>?
)

data class EspnStandingEntry(
    val team: EspnStandingTeam?,
    val stats: List<EspnStat>?
)

data class EspnStandingTeam(
    val id: String?,
    val displayName: String?,
    val shortDisplayName: String?,
    val abbreviation: String?,
    val logos: List<EspnTeamLogo>?
)

data class EspnTeamLogo(
    val href: String?
)

data class EspnStat(
    val name: String?,
    val displayValue: String?,
    val value: Double?
)

interface EspnApiService {
    @GET("sports/soccer/{leagueCode}/standings")
    suspend fun getStandings(
        @Path("leagueCode") leagueCode: String
    ): EspnStandingsResponse
}

object EspnRetrofitClient {
    private const val BASE_URL = "https://site.api.espn.com/apis/v2/"

    val api: EspnApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(EspnApiService::class.java)
    }
}