package com.hilmipjbl.ayobalbalan

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.text.Normalizer
import kotlin.math.roundToInt

data class StandingRow(
    val rank: Int,
    val teamName: String,
    val shortName: String,
    val logoUrl: String?,
    val played: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val goalDiff: String,
    val points: Int
)

data class GachaResult(
    val team: Team,
    val winChance: Int,
    val leagueRank: Int?,
    val leaguePoints: Int?,
    val playerPhoto: Bitmap? = null
)

data class ClubUiState(
    val teams: List<Team> = emptyList(),
    val selectedLeague: String = "English Premier League",
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isRateLimited: Boolean = false,
    // State Klasemen (ESPN)
    val standings: List<StandingRow> = emptyList(),
    val isStandingsLoading: Boolean = false,
    val standingsError: String? = null,
    // State PES Gacha + Prediksi + Selfie
    val playerCount: Int = 2,
    val gachaResults: List<GachaResult> = emptyList(),
    val playerPhotos: Map<Int, Bitmap> = emptyMap(),
)

class ClubViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ClubUiState())
    val uiState: StateFlow<ClubUiState> = _uiState.asStateFlow()

    // In-Memory Cache biar hemat request & anti HTTP 429
    private val leagueTeamsCache = mutableMapOf<String, List<Team>>()
    private val searchCache = mutableMapOf<String, List<Team>>()
    private val standingsCache = mutableMapOf<String, List<StandingRow>>()

    private val leagueCodes = mapOf(
        "English Premier League" to "eng.1",
        "Spanish La Liga" to "esp.1",
        "Italian Serie A" to "ita.1",
        "German Bundesliga" to "ger.1",
        "French Ligue 1" to "fra.1"
    )

    val availableLeagues = leagueCodes.keys.toList()

    init {
        selectLeague("English Premier League")
    }

    fun selectLeague(league: String, forceRefresh: Boolean = false) {
        fetchTeamsByLeague(league, forceRefresh)
        fetchStandingsByLeague(league, forceRefresh)
    }

    fun fetchTeamsByLeague(league: String, forceRefresh: Boolean = false) {
        // 1. Cek cache dulu -> 0 API call kalau udah pernah dibuka!
        val cached = leagueTeamsCache[league]
        if (!forceRefresh && !cached.isNullOrEmpty()) {
            _uiState.update {
                it.copy(
                    selectedLeague = league,
                    searchQuery = "",
                    teams = cached,
                    isLoading = false,
                    errorMessage = null,
                    isRateLimited = false,
                    gachaResults = emptyList()
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                selectedLeague = league,
                searchQuery = "",
                isLoading = true,
                errorMessage = null,
                isRateLimited = false
            )
        }

        viewModelScope.launch {
            try {
                val response = RetrofitClient.api.getTeamsByLeague(league)
                val teamList = response.teams ?: emptyList()
                if (teamList.isNotEmpty()) {
                    leagueTeamsCache[league] = teamList
                }
                _uiState.update {
                    it.copy(
                        teams = teamList,
                        isLoading = false,
                        gachaResults = emptyList()
                    )
                }
            } catch (e: HttpException) {
                val rateLimited = e.code() == 429
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRateLimited = rateLimited,
                        errorMessage = if (rateLimited) null else "HTTP ${e.code()}"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRateLimited = false,
                        errorMessage = e.localizedMessage ?: "Gagal memuat data"
                    )
                }
            }
        }
    }

    fun fetchStandingsByLeague(league: String, forceRefresh: Boolean = false) {
        val cached = standingsCache[league]
        if (!forceRefresh && !cached.isNullOrEmpty()) {
            _uiState.update {
                it.copy(
                    standings = cached,
                    isStandingsLoading = false,
                    standingsError = null
                )
            }
            return
        }

        val code = leagueCodes[league] ?: "eng.1"
        _uiState.update {
            it.copy(isStandingsLoading = true, standingsError = null)
        }

        viewModelScope.launch {
            try {
                val response = EspnRetrofitClient.api.getStandings(code)
                val entries = response.children
                    ?.firstOrNull()
                    ?.standings
                    ?.entries
                    ?: emptyList()

                val rows = entries.mapIndexed { index, entry ->
                    val statsMap = entry.stats.orEmpty().associateBy { it.name.orEmpty() }
                    val rank = statsMap["rank"]?.value?.toInt() ?: (index + 1)
                    val played = statsMap["gamesPlayed"]?.value?.toInt() ?: 0
                    val wins = statsMap["wins"]?.value?.toInt() ?: 0
                    val draws = statsMap["ties"]?.value?.toInt() ?: 0
                    val losses = statsMap["losses"]?.value?.toInt() ?: 0
                    val gd = statsMap["pointDifferential"]?.displayValue ?: "0"
                    val points = statsMap["points"]?.value?.toInt() ?: 0

                    StandingRow(
                        rank = rank,
                        teamName = entry.team?.displayName ?: "-",
                        shortName = entry.team?.shortDisplayName ?: entry.team?.displayName ?: "-",
                        logoUrl = entry.team?.logos?.firstOrNull()?.href,
                        played = played,
                        wins = wins,
                        draws = draws,
                        losses = losses,
                        goalDiff = gd,
                        points = points
                    )
                }.sortedBy { it.rank }

                if (rows.isNotEmpty()) {
                    standingsCache[league] = rows
                }

                _uiState.update {
                    it.copy(
                        standings = rows,
                        isStandingsLoading = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isStandingsLoading = false,
                        standingsError = e.localizedMessage ?: "Gagal memuat klasemen"
                    )
                }
            }
        }
    }

    // Search lokal instan dari cache (0 API request saat ngetik!)
    fun onSearchQueryChange(query: String) {
        val currentLeague = _uiState.value.selectedLeague
        val cachedLeagueTeams = leagueTeamsCache[currentLeague].orEmpty()

        if (query.isBlank()) {
            _uiState.update {
                it.copy(
                    searchQuery = "",
                    teams = cachedLeagueTeams,
                    errorMessage = null,
                    isRateLimited = false
                )
            }
            return
        }

        // Saring dari semua klub yang sudah pernah ter-cache biar cepat
        val allCached = leagueTeamsCache.values.flatten().distinctBy { it.idTeam }
        val localMatches = allCached.filter {
            it.strTeam.contains(query, ignoreCase = true) ||
                    (it.strTeamShort?.contains(query, ignoreCase = true) == true)
        }

        _uiState.update {
            it.copy(
                searchQuery = query,
                teams = localMatches,
                errorMessage = null,
                isRateLimited = false
            )
        }
    }

    // Hanya tembak API search jika user menekan tombol Search di keyboard
    fun searchTeams() {
        val query = _uiState.value.searchQuery.trim()
        if (query.isBlank()) return

        val normalizedQuery = query.lowercase()
        val cachedResult = searchCache[normalizedQuery]
        if (cachedResult != null) {
            _uiState.update {
                it.copy(
                    teams = cachedResult,
                    isLoading = false,
                    errorMessage = null,
                    isRateLimited = false
                )
            }
            return
        }

        _uiState.update {
            it.copy(isLoading = true, errorMessage = null, isRateLimited = false)
        }

        viewModelScope.launch {
            try {
                val response = RetrofitClient.api.searchTeams(query)
                val footballOnly = response.teams?.filter {
                    it.strSport.equals("Soccer", ignoreCase = true)
                } ?: emptyList()

                searchCache[normalizedQuery] = footballOnly
                _uiState.update {
                    it.copy(
                        teams = footballOnly,
                        isLoading = false
                    )
                }
            } catch (e: HttpException) {
                val rateLimited = e.code() == 429
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRateLimited = rateLimited,
                        errorMessage = if (rateLimited) null else "HTTP ${e.code()}"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRateLimited = false,
                        errorMessage = e.localizedMessage ?: "Gagal mencari klub"
                    )
                }
            }
        }
    }

    fun updatePlayerCount(delta: Int) {
        _uiState.update { current ->
            val pool = leagueTeamsCache[current.selectedLeague] ?: current.teams
            val maxPlayers = minOf(8, pool.size.coerceAtLeast(2))
            val newCount = (current.playerCount + delta).coerceIn(2, maxPlayers)
            // Hapus foto kalau jumlah pemain dikurangi
            val filteredPhotos = current.playerPhotos.filterKeys { it < newCount }
            current.copy(
                playerCount = newCount,
                playerPhotos = filteredPhotos,
                gachaResults = emptyList()
            )
        }
    }

    fun savePlayerPhoto(playerIndex: Int, bitmap: Bitmap) {
        _uiState.update { current ->
            val updatedPhotos = current.playerPhotos.toMutableMap().apply {
                put(playerIndex, bitmap)
            }
            current.copy(playerPhotos = updatedPhotos)
        }
    }

    // Acak klub + hitung prediksi peluang menang dari poin klasemen ESPN
    fun randomizeClubs() {
        _uiState.update { current ->
            val pool = leagueTeamsCache[current.selectedLeague] ?: current.teams
            if (pool.isEmpty()) return@update current

            val picked = pool.shuffled().take(current.playerCount)
            val standings = standingsCache[current.selectedLeague] ?: current.standings

            // Cocokkan tiap klub dengan data klasemen ESPN
            val matchedPairs = picked.map { team ->
                val standing = findMatchingStanding(team.strTeam, standings)
                // Base score +10 biar tim papan bawah tetap punya peluang menang (underdog!)
                val powerScore = (standing?.points ?: 15) + 10
                Triple(team, standing, powerScore)
            }

            val totalPower = matchedPairs.sumOf { it.third }.coerceAtLeast(1)
            val rawPercentages = matchedPairs.map { (_, _, power) ->
                ((power.toDouble() / totalPower) * 100.0).roundToInt()
            }.toMutableList()

            // Koreksi pembulatan biar total persennya selalu pas 100%
            val diff = 100 - rawPercentages.sum()
            if (diff != 0 && rawPercentages.isNotEmpty()) {
                val maxIdx = rawPercentages.indices.maxByOrNull { rawPercentages[it] } ?: 0
                rawPercentages[maxIdx] = (rawPercentages[maxIdx] + diff).coerceAtLeast(1)
            }

            val results = matchedPairs.mapIndexed { index, (team, standing, _) ->
                GachaResult(
                    team = team,
                    winChance = rawPercentages[index],
                    leagueRank = standing?.rank,
                    leaguePoints = standing?.points,
                    playerPhoto = current.playerPhotos[index]
                )
            }

            current.copy(gachaResults = results)
        }
    }

    // Pencocokan nama pintar antara TheSportsDB vs ESPN
    private fun findMatchingStanding(clubName: String, standings: List<StandingRow>): StandingRow? {
        if (standings.isEmpty()) return null
        val target = normalizeClubName(clubName)

        // 1. Cek kecocokan langsung atau contains
        standings.firstOrNull { row ->
            val full = normalizeClubName(row.teamName)
            val short = normalizeClubName(row.shortName)
            full == target || short == target ||
                    full.contains(target) || target.contains(full) ||
                    short.contains(target) || target.contains(short)
        }?.let { return it }

        // 2. Cek kecocokan kata kunci utama (misal "Wolverhampton" / "Paris" / "Inter")
        val targetTokens = target.split(" ").filter { it.length >= 4 }
        return standings.firstOrNull { row ->
            val rowText = "${normalizeClubName(row.teamName)} ${normalizeClubName(row.shortName)}"
            targetTokens.any { token -> rowText.contains(token) }
        }
    }

    private fun normalizeClubName(name: String): String {
        val noAccent = Normalizer.normalize(name, Normalizer.Form.NFD)
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
        return noAccent.lowercase()
            .replace("wolverhampton wanderers", "wolves")
            .replace("paris sg", "paris saint germain")
            .replace("inter milan", "internazionale")
            .replace(Regex("\\b(fc|cf|ac|as|sc|afc|rc|ud|cd|sv|tsg|vfb|rb|fsv|ss|us|de|la)\\b"), "")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}