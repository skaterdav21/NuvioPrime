package com.nuvio.tv.core.tmdb

import com.nuvio.tv.BuildConfig
import com.nuvio.tv.data.remote.api.TmdbCastMember
import com.nuvio.tv.data.remote.api.TmdbCreditsResponse
import com.nuvio.tv.domain.model.MetaCastMember
import kotlinx.coroutines.withContext

private const val MAX_XRAY_PEOPLE = 40

/** Who is in a film, or in one episode: its guests too, whom the show's own cast list leaves out. Empty when TMDB has no list. */
internal suspend fun TmdbMetadataService.fetchXRayCast(
    tmdbId: Int,
    season: Int?,
    episode: Int?,
    isSeries: Boolean,
    language: String
): List<MetaCastMember> = withContext(ioDispatcher) {
    val lang = normalizeTmdbLanguage(language)
    val response = when {
        !isSeries -> tmdbApi.getMovieCredits(tmdbId, BuildConfig.TMDB_API_KEY, lang)
        season != null && episode != null -> tmdbApi.getTvEpisodeCredits(tmdbId, season, episode, BuildConfig.TMDB_API_KEY, lang)
        else -> return@withContext emptyList()
    }
    response.takeIf { it.isSuccessful }?.body()?.let { credits -> xRayPeople(credits) { buildImageUrl(it, "w500") } }.orEmpty()
}

/** The regulars in TMDB's order, then the guests, each person once. */
internal fun xRayPeople(credits: TmdbCreditsResponse, photo: (String?) -> String?): List<MetaCastMember> =
    (credits.cast.orEmpty() + credits.guestStars.orEmpty())
        .mapNotNull { it.toMember(photo) }
        .distinctBy { it.tmdbId ?: it.name }
        .take(MAX_XRAY_PEOPLE)

private fun TmdbCastMember.toMember(photo: (String?) -> String?): MetaCastMember? {
    val shown = name?.takeIf { it.isNotBlank() } ?: originalName?.takeIf { it.isNotBlank() } ?: return null
    return MetaCastMember(name = shown, character = character?.takeIf { it.isNotBlank() }, photo = photo(profilePath), tmdbId = id)
}
