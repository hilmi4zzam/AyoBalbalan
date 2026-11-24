package com.hilmipjbl.ayobalbalan

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

interface SportsApiService {
    // 1. Ambil semua klub berdasarkan liga
    @GET("search_all_teams.php")
    suspend fun getTeamsByLeague(
        @Query("l") league: String
    ): TeamResponse

    // 2. Cari klub berdasarkan nama
    @GET("searchteams.php")
    suspend fun searchTeams(
        @Query("t") teamName: String
    ): TeamResponse
}

object RetrofitClient {
    // Update free API key dari '3' menjadi '123'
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