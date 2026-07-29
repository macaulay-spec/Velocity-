package com.velocity.navigation

import android.net.Uri

object VelocityRoutes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    const val PROFILE = "profile"

    const val ARG_SUBJECT_ID = "subjectId"
    const val ARG_DETAIL_PATH = "detailPath"
    const val ARG_SEASON = "season"
    const val ARG_EPISODE = "episode"

    const val DETAILS = "details/{$ARG_SUBJECT_ID}/{$ARG_DETAIL_PATH}"
    const val PLAYER =
        "player/{$ARG_SUBJECT_ID}/{$ARG_DETAIL_PATH}?season={$ARG_SEASON}&episode={$ARG_EPISODE}"

    fun details(subjectId: String, detailPath: String): String =
        "details/${Uri.encode(subjectId)}/${Uri.encode(detailPath)}"

    fun player(
        subjectId: String,
        detailPath: String,
        season: Int = 0,
        episode: Int = 0,
    ): String = "player/${Uri.encode(subjectId)}/${Uri.encode(detailPath)}" +
        "?season=$season&episode=$episode"
}
