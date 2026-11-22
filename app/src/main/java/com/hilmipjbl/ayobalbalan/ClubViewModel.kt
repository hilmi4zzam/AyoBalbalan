package com.hilmipjbl.ayobalbalan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ClubUiState(
    val teams: List<Team> = emptyList(),
    val selectedLeague: String = "English Premier League",
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    // State khusus fitur PES Gacha
    val playerCount: Int = 2,
    val randomClubs: List<Team> = emptyList()
)

class ClubViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ClubUiState())
    val uiState: StateFlow<ClubUiState> = _uiState.asStateFlow()

    // Daftar 5 liga top Eropa buat tombol filter
    val availableLeagues = listOf(
        "English Premier League",
        "Spanish La Liga",
        "Italian Serie A",
        "German Bundesliga",
        "French Ligue 1"
    )

    init {
        // Pas app pertama kali dibuka, langsung tarik data Premier League
        fetchTeamsByLeague("English Premier League")
    }

    fun fetchTeamsByLeague(league: String) {
        _uiState.update {
            it.copy(
                selectedLeague = league,
                searchQuery = "",
                isLoading = true,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            try {
                val response = RetrofitClient.api.getTeamsByLeague(league)
                val teamList = response.teams ?: emptyList()
                _uiState.update {
                    it.copy(
                        teams = teamList,
                        isLoading = false,
                        randomClubs = emptyList() // reset hasil gacha kalau ganti liga
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "Gagal memuat data"
                    )
                }
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        if (query.isBlank()) {
            // Kalau search bar dikosongin, balikin ke liga yang lagi dipilih
            fetchTeamsByLeague(_uiState.value.selectedLeague)
        }
    }

    fun searchTeams() {
        val query = _uiState.value.searchQuery.trim()
        if (query.isBlank()) return

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                val response = RetrofitClient.api.searchTeams(query)
                // Filter biar cuma klub SEPAK BOLA yang muncul, bukan NBA/F1
                val footballOnly = response.teams?.filter {
                    it.strSport.equals("Soccer", ignoreCase = true)
                } ?: emptyList()

                _uiState.update {
                    it.copy(
                        teams = footballOnly,
                        isLoading = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "Gagal mencari klub"
                    )
                }
            }
        }
    }

    // Atur jumlah pemain PES (minimal 2, maksimal 8)
    fun updatePlayerCount(delta: Int) {
        _uiState.update { current ->
            val maxPlayers = minOf(8, current.teams.size.coerceAtLeast(2))
            val newCount = (current.playerCount + delta).coerceIn(2, maxPlayers)
            current.copy(playerCount = newCount)
        }
    }

    // Logika Gacha PES: acak klub anti-dobel!
    fun randomizeClubs() {
        _uiState.update { current ->
            val picked = current.teams.shuffled().take(current.playerCount)
            current.copy(randomClubs = picked)
        }
    }
}