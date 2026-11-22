package com.hilmipjbl.ayobalbalan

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
    private const val BASE_URL = "https://www.thesportsdb.com/api/v1/json/3/"

    val api: SportsApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SportsApiService::class.java)
    }
}