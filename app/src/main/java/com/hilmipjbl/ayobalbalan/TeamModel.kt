package com.hilmipjbl.ayobalbalan

data class TeamResponse(
    val teams: List<Team>?
)

data class Team(
    val idTeam: String,
    val strTeam: String,
    val strTeamShort: String?,
    val strSport: String?,
    val strLeague: String?,
    val intFormedYear: String?,
    val strStadium: String?,
    val strLocation: String?,
    val strBadge: String?,
    val strTeamBadge: String?,
    val strFanart1: String?,
    val strDescriptionEN: String?
) {
    // Pengaman: TheSportsDB kadang pakai 'strBadge', kadang 'strTeamBadge'
    val logoUrl: String?
        get() = strBadge ?: strTeamBadge
}