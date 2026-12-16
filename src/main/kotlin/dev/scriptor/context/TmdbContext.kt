package dev.scriptor.context

import dev.scriptor.*
import dev.scriptor.server.Provider
import dev.scriptor.server.jvm.annotation.Context
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.logging.Logger

@Context
class TmdbContext {

    @JsonSerializable
    data class ConfigurationImages(
        @all:JsonProperty("base_url")
        val baseUrl: String? = null,
        @all:JsonProperty("secure_base_url")
        val secureBaseUrl: String? = null,
        @all:JsonProperty("backdrop_sizes")
        val backdropSizes: List<String> = emptyList(),
        @all:JsonProperty("logo_sizes")
        val logoSizes: List<String> = emptyList(),
        @all:JsonProperty("poster_sizes")
        val posterSizes: List<String> = emptyList(),
        @all:JsonProperty("profile_sizes")
        val profileSizes: List<String> = emptyList(),
        @all:JsonProperty("still_sizes")
        val stillSizes: List<String> = emptyList(),
    )

    @JsonSerializable
    data class Configuration(
        @all:JsonProperty("change_keys")
        val changeKeys: List<String> = emptyList(),
        @all:JsonProperty
        val images: ConfigurationImages? = null,
    )

    @JsonSerializable
    data class ImageReference(
        @all:JsonProperty("aspect_ratio")
        val aspectRatio: Double? = null,
        @all:JsonProperty("file_path")
        val filePath: String? = null,
        @all:JsonProperty
        val height: Int? = null,
        @all:JsonProperty("iso_639_1")
        val iso6391: String? = null,
        @all:JsonProperty("vote_average")
        val voteAverage: Double? = null,
        @all:JsonProperty("vote_count")
        val voteCount: Int? = null,
        @all:JsonProperty
        val width: Int? = null,
    )

    @JsonSerializable
    data class ImageReferences(
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val logos: List<ImageReference> = listOf(),
        @all:JsonProperty
        val posters: List<ImageReference> = listOf(),
        @all:JsonProperty
        val backdrops: List<ImageReference> = listOf(),
    )

    @JsonSerializable
    data class AlternativeTitle(
        @all:JsonProperty("iso_3166_1")
        val iso31661: String? = null,
        @all:JsonProperty
        val title: String? = null,
        @all:JsonProperty
        val type: String? = null,
    )

    @JsonSerializable
    data class NamedReference(
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val name: String? = null,
    )

    @JsonSerializable
    data class LanguageReference(
        @all:JsonProperty("english_name")
        val englishName: String? = null,
        @all:JsonProperty("iso_639_1")
        val iso6391: String? = null,
        @all:JsonProperty
        val name: String? = null,
    )

    @JsonSerializable
    data class CountryReference(
        @all:JsonProperty("iso_3166_1")
        val iso31661: String? = null,
        @all:JsonProperty
        val name: String? = null,
    )

    @JsonSerializable
    data class CompanyReference(
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty("logo_path")
        val logoPath: String? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty("origin_country")
        val originCountry: String? = null,
    )

    @JsonSerializable
    data class AggregateCreditsCastRole(
        @all:JsonProperty
        val character: String? = null,
        @all:JsonProperty("credit_id")
        val creditId: String? = null,
        @all:JsonProperty("episode_count")
        val episodeCount: Int? = null,
    )

    @JsonSerializable
    data class AggregateCreditsCast(
        @all:JsonProperty
        val adult: Boolean? = null,
        @all:JsonProperty
        val gender: Int? = null,
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty("known_for_department")
        val knownForDepartment: String? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty
        val order: Int? = null,
        @all:JsonProperty("original_name")
        val originalName: String? = null,
        @all:JsonProperty
        val popularity: Double? = null,
        @all:JsonProperty("profile_path")
        val profilePath: String? = null,
        @all:JsonProperty
        val roles: List<AggregateCreditsCastRole> = emptyList(),
        @all:JsonProperty("total_episode_count")
        val totalEpisodeCount: Int? = null,
    )

    @JsonSerializable
    data class AggregateCreditsCrewJob(
        @all:JsonProperty("credit_id")
        val creditId: String? = null,
        @all:JsonProperty("episode_count")
        val episodeCount: Int? = null,
        @all:JsonProperty
        val job: String? = null,
    )

    @JsonSerializable
    data class AggregateCreditsCrew(
        @all:JsonProperty
        val adult: Boolean? = null,
        @all:JsonProperty
        val department: String? = null,
        @all:JsonProperty
        val gender: Int? = null,
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val jobs: List<AggregateCreditsCrewJob> = emptyList(),
        @all:JsonProperty("known_for_department")
        val knownForDepartment: String? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty("original_name")
        val originalName: String? = null,
        @all:JsonProperty
        val popularity: Double? = null,
        @all:JsonProperty("profile_path")
        val profilePath: String? = null,
        @all:JsonProperty("total_episode_count")
        val totalEpisodeCount: Int? = null,
    )

    @JsonSerializable
    data class AggregateCredits(
        @all:JsonProperty
        val cast: List<AggregateCreditsCast> = emptyList(),
        @all:JsonProperty
        val crew: List<AggregateCreditsCrew> = emptyList(),
        @all:JsonProperty
        val id: Int? = null,
    )

    @JsonSerializable
    data class Translation<Data : Any>(
        @all:JsonProperty
        val data: Data? = null,
        @all:JsonProperty("english_name")
        val englishName: String? = null,
        @all:JsonProperty("iso_3166_1")
        val iso31661: String? = null,
        @all:JsonProperty("iso_639_1")
        val iso6391: String? = null,
        @all:JsonProperty
        val name: String? = null,
    )

    @JsonSerializable
    data class Translations<Data : Any>(
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val translations: List<Translation<Data>> = emptyList(),
    )

    @JsonSerializable
    data class VideoReference(
        @all:JsonProperty
        val id: String? = null,
        @all:JsonProperty("iso_3166_1")
        val iso31661: String? = null,
        @all:JsonProperty("iso_639_1")
        val iso6391: String? = null,
        @all:JsonProperty
        val key: String? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty
        val official: Boolean? = null,
        @all:JsonProperty("published_at")
        val publishedAt: String? = null,
        @all:JsonProperty
        val site: String? = null,
        @all:JsonProperty
        val size: Int? = null,
        @all:JsonProperty
        val type: String? = null,
    )

    @JsonSerializable
    data class VideoReferences(
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val results: List<VideoReference> = emptyList(),
    )

    @JsonSerializable
    data class CastReference(
        @all:JsonProperty
        val adult: Boolean? = null,
        @all:JsonProperty("cast_id")
        val castId: Int? = null,
        @all:JsonProperty
        val character: String? = null,
        @all:JsonProperty("credit_id")
        val creditId: String? = null,
        @all:JsonProperty
        val gender: Int? = null,
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty("known_for_department")
        val knownForDepartment: String? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty
        val order: Int? = null,
        @all:JsonProperty("original_name")
        val originalName: String? = null,
        @all:JsonProperty
        val popularity: Double? = null,
        @all:JsonProperty("profile_path")
        val profilePath: String? = null,
    )

    @JsonSerializable
    data class CrewReference(
        @all:JsonProperty
        val adult: Boolean? = null,
        @all:JsonProperty("credit_id")
        val creditId: String? = null,
        @all:JsonProperty
        val department: String? = null,
        @all:JsonProperty
        val gender: Int? = null,
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val job: String? = null,
        @all:JsonProperty("known_for_department")
        val knownForDepartment: String? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty("original_name")
        val originalName: String? = null,
        @all:JsonProperty
        val popularity: Double? = null,
        @all:JsonProperty("profile_path")
        val profilePath: String? = null,
    )

    @JsonSerializable
    data class CreditDetailsMediaSeason(
        @all:JsonProperty("air_date")
        val airDate: String? = null,
        @all:JsonProperty("episode_count")
        val episodeCount: Int? = null,
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty
        val overview: String? = null,
        @all:JsonProperty("poster_path")
        val posterPath: String? = null,
        @all:JsonProperty("season_number")
        val seasonNumber: Int? = null,
        @all:JsonProperty("show_id")
        val showId: Int? = null,
    )

    @JsonSerializable
    data class CreditDetailsMedia(
        @all:JsonProperty
        val adult: Boolean? = null,
        @all:JsonProperty("backdrop_path")
        val backdropPath: String? = null,
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty("original_language")
        val originalLanguage: String? = null,
        @all:JsonProperty("original_name")
        val originalName: String? = null,
        @all:JsonProperty
        val overview: String? = null,
        @all:JsonProperty("poster_path")
        val posterPath: String? = null,
        @all:JsonProperty("media_type")
        val mediaType: String? = null,
        @all:JsonProperty("genre_ids")
        val genreIds: List<Int> = emptyList(),
        @all:JsonProperty
        val popularity: Double? = null,
        @all:JsonProperty("first_air_date")
        val firstAirDate: String? = null,
        @all:JsonProperty("vote_average")
        val voteAverage: Double? = null,
        @all:JsonProperty("vote_count")
        val voteCount: Int? = null,
        @all:JsonProperty("origin_country")
        val originCountry: List<String> = emptyList(),
        @all:JsonProperty
        val character: String? = null,
        @all:JsonProperty
        val episodes: List<Any> = emptyList(),
        @all:JsonProperty
        val seasons: List<CreditDetailsMediaSeason> = emptyList(),
    )

    @JsonSerializable
    data class CreditDetailsPerson(
        @all:JsonProperty
        val adult: Boolean? = null,
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty("original_name")
        val originalName: String? = null,
        @all:JsonProperty("media_type")
        val mediaType: String? = null,
        @all:JsonProperty
        val popularity: Double? = null,
        @all:JsonProperty
        val gender: Int? = null,
        @all:JsonProperty("known_for_department")
        val knownForDepartment: String? = null,
        @all:JsonProperty("profile_path")
        val profilePath: String? = null,
    )

    @JsonSerializable
    data class CreditDetails(
        @all:JsonProperty("credit_type")
        val creditType: String? = null,
        @all:JsonProperty
        val department: String? = null,
        @all:JsonProperty
        val id: String? = null,
        @all:JsonProperty
        val job: String? = null,
        @all:JsonProperty
        val media: CreditDetailsMedia? = null,
        @all:JsonProperty("media_type")
        val mediaType: String? = null,
        @all:JsonProperty
        val person: CreditDetailsPerson? = null,
    )

    @JsonSerializable
    data class MovieCollection(
        @all:JsonProperty("backdrop_path")
        val backdropPath: String? = null,
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty("poster_path")
        val posterPath: String? = null,
    )

    @JsonSerializable
    data class MovieDetails(
        @all:JsonProperty
        val adult: Boolean? = null,
        @all:JsonProperty("backdrop_path")
        val backdropPath: String? = null,
        @all:JsonProperty("belongs_to_collection")
        val belongsToCollection: MovieCollection? = null,
        @all:JsonProperty
        val budget: Int? = null,
        @all:JsonProperty
        val genres: List<NamedReference> = emptyList(),
        @all:JsonProperty
        val homepage: String? = null,
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty("imdb_id")
        val imdbId: String? = null,
        @all:JsonProperty("origin_country")
        val originCountry: List<String> = emptyList(),
        @all:JsonProperty("original_language")
        val originalLanguage: String? = null,
        @all:JsonProperty("original_title")
        val originalTitle: String? = null,
        @all:JsonProperty
        val overview: String? = null,
        @all:JsonProperty
        val popularity: Double? = null,
        @all:JsonProperty("poster_path")
        val posterPath: String? = null,
        @all:JsonProperty("production_companies")
        val productionCompanies: List<CompanyReference> = emptyList(),
        @all:JsonProperty("production_countries")
        val productionCountries: List<CountryReference> = emptyList(),
        @all:JsonProperty("release_date")
        val releaseDate: String? = null,
        @all:JsonProperty
        val revenue: Int? = null,
        @all:JsonProperty
        val runtime: Int? = null,
        @all:JsonProperty
        val softcore: Boolean? = null,
        @all:JsonProperty("spoken_languages")
        val spokenLanguages: List<LanguageReference> = emptyList(),
        @all:JsonProperty
        val status: String? = null,
        @all:JsonProperty
        val tagline: String? = null,
        @all:JsonProperty
        val title: String? = null,
        @all:JsonProperty
        val video: Boolean? = null,
        @all:JsonProperty("vote_average")
        val voteAverage: Double? = null,
        @all:JsonProperty("vote_count")
        val voteCount: Int? = null,
    )

    @JsonSerializable
    data class MovieAlternativeTitles(
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val titles: List<AlternativeTitle> = emptyList(),
    )

    @JsonSerializable
    data class MovieCredits(
        @all:JsonProperty
        val cast: List<CastReference> = emptyList(),
        @all:JsonProperty
        val crew: List<CrewReference> = emptyList(),
        @all:JsonProperty
        val id: Int? = null,
    )

    @JsonSerializable
    data class MovieExternalIds(
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty("imdb_id")
        val imdbId: String? = null,
        @all:JsonProperty("wikidata_id")
        val wikidataId: String? = null,
        @all:JsonProperty("facebook_id")
        val facebookId: String? = null,
        @all:JsonProperty("instagram_id")
        val instagramId: String? = null,
        @all:JsonProperty("twitter_id")
        val twitterId: String? = null,
    )

    @JsonSerializable
    data class MovieKeywords(
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val keywords: List<NamedReference> = emptyList(),
    )

    @JsonSerializable
    data class MovieRecommendation(
        @all:JsonProperty
        val adult: Boolean? = null,
        @all:JsonProperty("backdrop_path")
        val backdropPath: String? = null,
        @all:JsonProperty("genre_ids")
        val genreIds: List<Int> = emptyList(),
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty("original_language")
        val originalLanguage: String? = null,
        @all:JsonProperty("original_title")
        val originalTitle: String? = null,
        @all:JsonProperty
        val overview: String? = null,
        @all:JsonProperty
        val popularity: Double? = null,
        @all:JsonProperty("poster_path")
        val posterPath: String? = null,
        @all:JsonProperty("release_date")
        val releaseDate: String? = null,
        @all:JsonProperty
        val title: String? = null,
        @all:JsonProperty
        val video: Boolean? = null,
        @all:JsonProperty("vote_average")
        val voteAverage: Double? = null,
        @all:JsonProperty("vote_count")
        val voteCount: Int? = null,
    )

    @JsonSerializable
    data class MovieRecommendations(
        @all:JsonProperty
        val page: Int? = null,
        @all:JsonProperty
        val results: List<MovieRecommendation> = emptyList(),
        @all:JsonProperty("total_pages")
        val totalPages: Int? = null,
        @all:JsonProperty("total_results")
        val totalResults: Int? = null,
    )

    @JsonSerializable
    data class MovieTranslationData(
        @all:JsonProperty
        val homepage: String? = null,
        @all:JsonProperty
        val overview: String? = null,
        @all:JsonProperty
        val runtime: Int? = null,
        @all:JsonProperty
        val tagline: String? = null,
        @all:JsonProperty
        val title: String? = null,
    )

    typealias MovieTranslations = Translations<MovieTranslationData>

    @JsonSerializable
    data class ShowDetailsCreatedBy(
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty("credit_id")
        val creditId: String? = null,
        @all:JsonProperty
        val gender: Int? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty("profile_path")
        val profilePath: String? = null,
    )

    @JsonSerializable
    data class ShowDetailsLastEpisodeToAir(
        @all:JsonProperty("air_date")
        val airDate: String? = null,
        @all:JsonProperty("episode_number")
        val episodeNumber: Int? = null,
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty
        val overview: String? = null,
        @all:JsonProperty("production_code")
        val productionCode: String? = null,
        @all:JsonProperty
        val runtime: Int? = null,
        @all:JsonProperty("show_id")
        val showId: Int? = null,
        @all:JsonProperty("still_path")
        val stillPath: String? = null,
        @all:JsonProperty("vote_average")
        val voteAverage: Double? = null,
        @all:JsonProperty("vote_count")
        val voteCount: Int? = null,
        @all:JsonProperty("season_number")
        val seasonNumber: Int? = null,
    )

    @JsonSerializable
    data class ShowDetailsSeason(
        @all:JsonProperty("air_date")
        val airDate: String? = null,
        @all:JsonProperty("episode_count")
        val episodeCount: Int? = null,
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty
        val overview: String? = null,
        @all:JsonProperty("poster_path")
        val posterPath: String? = null,
        @all:JsonProperty("season_number")
        val seasonNumber: Int? = null,
        @all:JsonProperty("vote_average")
        val voteAverage: Double? = null,
    )

    @JsonSerializable
    data class ShowDetails(
        @all:JsonProperty
        val adult: Boolean? = null,
        @all:JsonProperty("backdrop_path")
        val backdropPath: String? = null,
        @all:JsonProperty("created_by")
        val createdBy: List<ShowDetailsCreatedBy> = emptyList(),
        @all:JsonProperty("episode_runtime")
        val episodeRuntime: List<Int> = emptyList(),
        @all:JsonProperty("first_air_date")
        val firstAirDate: String? = null,
        @all:JsonProperty
        val genres: List<NamedReference> = emptyList(),
        @all:JsonProperty
        val homepage: String? = null,
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty("in_production")
        val inProduction: Boolean? = null,
        @all:JsonProperty
        val languages: List<String> = emptyList(),
        @all:JsonProperty("last_air_date")
        val lastAirDate: String? = null,
        @all:JsonProperty("last_episode_to_air")
        val lastEpisodeToAir: ShowDetailsLastEpisodeToAir? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty("next_episode_to_air")
        val nextEpisodeToAir: String? = null,
        @all:JsonProperty
        val networks: List<CompanyReference> = emptyList(),
        @all:JsonProperty("number_of_episodes")
        val numberOfEpisodes: Int? = null,
        @all:JsonProperty("number_of_seasons")
        val numberOfSeasons: Int? = null,
        @all:JsonProperty("origin_country")
        val originCountry: List<String> = emptyList(),
        @all:JsonProperty("original_language")
        val originalLanguage: String? = null,
        @all:JsonProperty("original_name")
        val originalName: String? = null,
        @all:JsonProperty
        val overview: String? = null,
        @all:JsonProperty
        val popularity: Double? = null,
        @all:JsonProperty("poster_path")
        val posterPath: String? = null,
        @all:JsonProperty("production_companies")
        val productionCompanies: List<CompanyReference> = emptyList(),
        @all:JsonProperty("production_countries")
        val productionCountries: List<CountryReference> = emptyList(),
        @all:JsonProperty
        val seasons: List<ShowDetailsSeason> = emptyList(),
        @all:JsonProperty("spoken_languages")
        val spokenLanguages: List<LanguageReference> = emptyList(),
        @all:JsonProperty
        val status: String? = null,
        @all:JsonProperty
        val tagline: String? = null,
        @all:JsonProperty
        val type: String? = null,
        @all:JsonProperty("vote_average")
        val voteAverage: Double? = null,
        @all:JsonProperty("vote_count")
        val voteCount: Int? = null,
    )

    @JsonSerializable
    data class ShowAlternativeTitles(
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val results: List<AlternativeTitle> = emptyList(),
    )

    @JsonSerializable
    data class ShowContentRating(
        @all:JsonProperty
        val descriptors: List<Any> = emptyList(),
        @all:JsonProperty("iso_3166_1")
        val iso31661: String? = null,
        @all:JsonProperty
        val rating: String? = null,
    )

    @JsonSerializable
    data class ShowContentRatings(
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val results: List<ShowContentRating> = emptyList(),
    )

    @JsonSerializable
    data class ShowEpisodeGroup(
        @all:JsonProperty
        val description: String? = null,
        @all:JsonProperty("episode_count")
        val episodeCount: Int? = null,
        @all:JsonProperty("group_count")
        val groupCount: Int? = null,
        @all:JsonProperty
        val id: String? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty
        val network: CompanyReference? = null,
        @all:JsonProperty
        val type: Int? = null,
    )

    @JsonSerializable
    data class ShowEpisodeGroups(
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val results: List<ShowEpisodeGroup> = emptyList(),
    )

    @JsonSerializable
    data class ShowExternalIds(
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty("imdb_id")
        val imdbId: String? = null,
        @all:JsonProperty("freebase_mid")
        val freebaseMId: String? = null,
        @all:JsonProperty("freebase_id")
        val freebaseId: String? = null,
        @all:JsonProperty("tvdb_id")
        val tvdbId: Int? = null,
        @all:JsonProperty("tvrage_id")
        val tvrageId: Int? = null,
        @all:JsonProperty("wikidata_id")
        val wikidataId: String? = null,
        @all:JsonProperty("facebook_id")
        val facebookId: String? = null,
        @all:JsonProperty("instagram_id")
        val instagramId: String? = null,
        @all:JsonProperty("twitter_id")
        val twitterId: String? = null,
    )

    @JsonSerializable
    data class ShowKeywords(
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val results: List<NamedReference> = emptyList(),
    )

    @JsonSerializable
    data class ShowRecommendation(
        @all:JsonProperty
        val adult: Boolean? = null,
        @all:JsonProperty("backdrop_path")
        val backdropPath: String? = null,
        @all:JsonProperty("first_air_date")
        val firstAirDate: String? = null,
        @all:JsonProperty("genre_ids")
        val genreIds: List<Int> = emptyList(),
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty("original_language")
        val originalLanguage: String? = null,
        @all:JsonProperty("original_name")
        val originalName: String? = null,
        @all:JsonProperty("origin_country")
        val originCountry: List<String> = emptyList(),
        @all:JsonProperty
        val overview: String? = null,
        @all:JsonProperty
        val popularity: Double? = null,
        @all:JsonProperty("poster_path")
        val posterPath: String? = null,
        @all:JsonProperty("vote_average")
        val voteAverage: Double? = null,
        @all:JsonProperty("vote_count")
        val voteCount: Int? = null,
    )

    @JsonSerializable
    data class ShowRecommendations(
        @all:JsonProperty
        val page: Int? = null,
        @all:JsonProperty
        val results: List<ShowRecommendation> = emptyList(),
        @all:JsonProperty("total_pages")
        val totalPages: Int? = null,
        @all:JsonProperty("total_results")
        val totalResults: Int? = null,
    )

    @JsonSerializable
    data class ShowSimilar(
        @all:JsonProperty
        val page: Int? = null,
        @all:JsonProperty
        val results: List<ShowRecommendation> = emptyList(),
        @all:JsonProperty("total_pages")
        val totalPages: Int? = null,
        @all:JsonProperty("total_results")
        val totalResults: Int? = null,
    )

    @JsonSerializable
    data class ShowTranslationData(
        @all:JsonProperty
        val homepage: String? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty
        val overview: String? = null,
        @all:JsonProperty
        val tagline: String? = null,
    )

    typealias ShowTranslations = Translations<ShowTranslationData>

    @JsonSerializable
    data class SeasonDetailsEpisode(
        @all:JsonProperty("air_date")
        val airDate: String? = null,
        @all:JsonProperty
        val crew: List<CrewReference> = emptyList(),
        @all:JsonProperty("episode_number")
        val episodeNumber: Int? = null,
        @all:JsonProperty("episode_type")
        val episodeType: String? = null,
        @all:JsonProperty("guest_stars")
        val guestStars: List<CastReference> = emptyList(),
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty
        val overview: String? = null,
        @all:JsonProperty("production_code")
        val productionCode: String? = null,
        @all:JsonProperty
        val runtime: Int? = null,
        @all:JsonProperty("season_number")
        val seasonNumber: Int? = null,
        @all:JsonProperty("show_id")
        val showId: Int? = null,
        @all:JsonProperty("still_path")
        val stillPath: String? = null,
        @all:JsonProperty("vote_average")
        val voteAverage: Double? = null,
        @all:JsonProperty("vote_count")
        val voteCount: Int? = null,
    )

    @JsonSerializable
    data class SeasonDetails(
        @all:JsonProperty("_id")
        val internalId: String? = null,
        @all:JsonProperty("air_date")
        val airDate: String? = null,
        @all:JsonProperty
        val episodes: List<SeasonDetailsEpisode> = emptyList(),
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty
        val networks: List<CompanyReference> = emptyList(),
        @all:JsonProperty
        val overview: String? = null,
        @all:JsonProperty("poster_path")
        val posterPath: String? = null,
        @all:JsonProperty("season_number")
        val seasonNumber: Int? = null,
        @all:JsonProperty("vote_average")
        val voteAverage: Double? = null,
    )

    @JsonSerializable
    data class SeasonExternalIds(
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty("freebase_mid")
        val freebaseMId: String? = null,
        @all:JsonProperty("freebase_id")
        val freebaseId: String? = null,
        @all:JsonProperty("tvdb_id")
        val tvdbId: Int? = null,
        @all:JsonProperty("tvrage_id")
        val tvrageId: String? = null,
        @all:JsonProperty("wikidata_id")
        val wikidataId: String? = null,
    )

    @JsonSerializable
    data class SeasonTranslationData(
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty
        val overview: String? = null,
    )

    typealias SeasonTranslations = Translations<SeasonTranslationData>

    @JsonSerializable
    data class EpisodeDetails(
        @all:JsonProperty("air_date")
        val airDate: String? = null,
        @all:JsonProperty
        val crew: List<CrewReference> = emptyList(),
        @all:JsonProperty("episode_number")
        val episodeNumber: Int? = null,
        @all:JsonProperty("guest_stars")
        val guestStars: List<CastReference> = emptyList(),
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty
        val overview: String? = null,
        @all:JsonProperty("production_code")
        val productionCode: String? = null,
        @all:JsonProperty
        val runtime: Int? = null,
        @all:JsonProperty("season_number")
        val seasonNumber: Int? = null,
        @all:JsonProperty("still_path")
        val stillPath: String? = null,
        @all:JsonProperty("vote_average")
        val voteAverage: Double? = null,
        @all:JsonProperty("vote_count")
        val voteCount: Int? = null,
    )

    @JsonSerializable
    data class EpisodeCredits(
        @all:JsonProperty
        val cast: List<CastReference> = emptyList(),
        @all:JsonProperty
        val crew: List<CrewReference> = emptyList(),
        @all:JsonProperty("guest_stars")
        val guestStars: List<CastReference> = emptyList(),
        @all:JsonProperty
        val id: Int? = null,
    )

    @JsonSerializable
    data class EpisodeExternalIds(
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty("imdb_id")
        val imdbId: String? = null,
        @all:JsonProperty("freebase_mid")
        val freebaseMId: String? = null,
        @all:JsonProperty("freebase_id")
        val freebaseId: String? = null,
        @all:JsonProperty("tvdb_id")
        val tvdbId: Int? = null,
        @all:JsonProperty("tvrage_id")
        val tvrageId: Int? = null,
        @all:JsonProperty("wikidata_id")
        val wikidataId: String? = null,
    )

    @JsonSerializable
    data class EpisodeTranslationData(
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty
        val overview: String? = null,
    )

    typealias EpisodeTranslations = Translations<EpisodeTranslationData>

    @JsonSerializable
    data class EpisodeGroupEpisode(
        @all:JsonProperty("air_date")
        val airDate: String? = null,
        @all:JsonProperty("episode_number")
        val episodeNumber: Int? = null,
        @all:JsonProperty
        val id: Int? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty
        val order: Int? = null,
        @all:JsonProperty
        val overview: String? = null,
        @all:JsonProperty("production_code")
        val productionCode: String? = null,
        @all:JsonProperty
        val runtime: Int? = null,
        @all:JsonProperty("season_number")
        val seasonNumber: Int? = null,
        @all:JsonProperty("show_id")
        val showId: Int? = null,
        @all:JsonProperty("still_path")
        val stillPath: String? = null,
        @all:JsonProperty("vote_average")
        val voteAverage: Double? = null,
        @all:JsonProperty("vote_count")
        val voteCount: Int? = null,
    )

    @JsonSerializable
    data class EpisodeGroup(
        @all:JsonProperty
        val episodes: List<EpisodeGroupEpisode> = emptyList(),
        @all:JsonProperty
        val id: String? = null,
        @all:JsonProperty
        val locked: Boolean? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty
        val order: Int? = null,
    )

    @JsonSerializable
    data class EpisodeGroupDetails(
        @all:JsonProperty
        val description: String? = null,
        @all:JsonProperty("episode_count")
        val episodeCount: Int? = null,
        @all:JsonProperty("group_count")
        val groupCount: Int? = null,
        @all:JsonProperty
        val groups: List<EpisodeGroup> = emptyList(),
        @all:JsonProperty
        val id: String? = null,
        @all:JsonProperty
        val name: String? = null,
        @all:JsonProperty
        val network: CompanyReference? = null,
        @all:JsonProperty
        val type: Int? = null,
    )

    private val cache = mutableMapOf<String, Any?>()

    context(provider: Provider)
    private inline fun <reified T> getData(
        resource: String,
        params: Map<String, Any?> = mapOf(),
    ): T? {
        val log: Logger = provider.get()
            ?: error("missing log")
        val secret: String = provider["tmdb-secret"]
            ?: run {
                log.warning("missing tmdb-secret")
                return null
            }

        val params = params.toSortedMap()

        val query = buildString {
            var first = true
            for ((key, value) in params) {
                if (value == null) continue
                if (first) {
                    first = false
                    append("?")
                } else {
                    append("&")
                }
                append(key)
                append("=")
                append(value)
            }
        }

        val uri = "https://api.themoviedb.org/3/${resource}${query}"

        if (uri in cache) {
            return cache[uri] as? T
        }

        val client = HttpClient.newHttpClient()
        val request = HttpRequest.newBuilder()
            .GET()
            .uri(URI.create(uri))
            .header("Accept", "application/json")
            .header("Authorization", "Bearer $secret")
            .build()

        val response = client.send(
            request,
            HttpResponse.BodyHandlers.ofString(),
        )

        val text = response.body()
        val json = parseJson(text)

        if (json is JsonObjectNode) {
            val success = json["success"]
            val statusCode = json["status_code"]
            val statusMessage = json["status_message"]

            if (
                success is JsonBooleanNode &&
                statusCode is JsonNumberNode &&
                statusMessage is JsonStringNode
            ) {
                log.warning("at $resource: (success=$success, status_code=$statusCode, status_message=$statusMessage)")

                cache[uri] = null
                return null
            }
        }

        val value = json.deserialize<T>()
        cache[uri] = value
        return value
    }

    context(_: Provider)
    private inline fun <reified T> getMovieData(
        resource: String?,
        movieId: Int,
        params: Map<String, Any?> = mapOf(),
    ): T? {
        val resource =
            if (resource == null) "movie/$movieId"
            else "movie/$movieId/$resource"
        return getData(resource, params)
    }

    context(_: Provider)
    private inline fun <reified T> getShowData(
        resource: String?,
        showId: Int,
        params: Map<String, Any?> = mapOf(),
    ): T? {
        val resource =
            if (resource == null) "tv/$showId"
            else "tv/$showId/$resource"
        return getData(resource, params)
    }

    context(_: Provider)
    private inline fun <reified T> getSeasonData(
        resource: String?,
        showId: Int,
        seasonNumber: Int,
        params: Map<String, Any?> = mapOf(),
    ): T? {
        val resource =
            if (resource == null) "tv/$showId/season/$seasonNumber"
            else "tv/$showId/season/$seasonNumber/$resource"
        return getData(resource, params)
    }

    context(_: Provider)
    private inline fun <reified T> getEpisodeData(
        resource: String?,
        showId: Int,
        seasonNumber: Int,
        episodeNumber: Int,
        params: Map<String, Any?> = mapOf(),
    ): T? {
        val resource =
            if (resource == null) "tv/$showId/season/$seasonNumber/episode/$episodeNumber"
            else "tv/$showId/season/$seasonNumber/episode/$episodeNumber/$resource"
        return getData(resource, params)
    }

    context(_: Provider)
    fun getConfiguration(): Configuration? {
        return getData("configuration")
    }

    context(_: Provider)
    fun getMovieDetails(
        movieId: Int,
        language: String? = null,
    ): MovieDetails? {
        return getMovieData(
            null,
            movieId,
            mapOf(
                "language" to language,
            ),
        )
    }

    context(_: Provider)
    fun getMovieAlternativeTitles(movieId: Int): MovieAlternativeTitles? {
        return getMovieData("alternative_titles", movieId)
    }

    context(_: Provider)
    fun getMovieCredits(
        movieId: Int,
        language: String? = null,
    ): MovieCredits? {
        return getMovieData(
            "credits",
            movieId,
            mapOf(
                "language" to language,
            ),
        )
    }

    context(_: Provider)
    fun getMovieExternalIds(movieId: Int): MovieExternalIds? {
        return getMovieData("external_ids", movieId)
    }

    context(_: Provider)
    fun getMovieImages(
        movieId: Int,
        language: String? = null,
    ): ImageReferences? {
        return getMovieData(
            "images",
            movieId,
            mapOf(
                "language" to language,
            ),
        )
    }

    context(_: Provider)
    fun getMovieKeywords(movieId: Int): MovieKeywords? {
        return getMovieData("keywords", movieId)
    }

    context(_: Provider)
    fun getMovieRecommendations(
        movieId: Int,
        language: String? = null,
        page: Int = 1,
    ): MovieRecommendations? {
        return getMovieData(
            "recommendations",
            movieId,
            mapOf(
                "language" to language,
                "page" to page,
            ),
        )
    }

    context(_: Provider)
    fun getMovieSimilar(
        movieId: Int,
        language: String? = null,
        page: Int = 1,
    ): MovieRecommendations? {
        return getMovieData(
            "similar",
            movieId,
            mapOf(
                "language" to language,
                "page" to page,
            )
        )
    }

    context(_: Provider)
    fun getMovieTranslations(movieId: Int): MovieTranslations? {
        return getMovieData("translations", movieId)
    }

    context(_: Provider)
    fun getMovieVideos(
        movieId: Int,
        language: String? = null,
    ): VideoReferences? {
        return getMovieData(
            "videos",
            movieId,
            mapOf(
                "language" to language,
            ),
        )
    }

    context(_: Provider)
    fun getShowDetails(
        showId: Int,
        language: String? = null,
    ): ShowDetails? {
        return getShowData(
            null,
            showId,
            mapOf(
                "language" to language,
            ),
        )
    }

    context(_: Provider)
    fun getShowAggregateCredits(
        showId: Int,
        language: String? = null,
    ): AggregateCredits? {
        return getShowData(
            "aggregate_credits",
            showId,
            mapOf(
                "language" to language,
            ),
        )
    }

    context(_: Provider)
    fun getShowAlternativeTitles(showId: Int): ShowAlternativeTitles? {
        return getShowData("alternative_titles", showId)
    }

    context(_: Provider)
    fun getShowContentRatings(showId: Int): ShowContentRatings? {
        return getShowData("content_ratings", showId)
    }

    context(_: Provider)
    fun getShowEpisodeGroups(showId: Int): ShowEpisodeGroups? {
        return getShowData("episode_groups", showId)
    }

    context(_: Provider)
    fun getShowExternalIds(showId: Int): ShowExternalIds? {
        return getShowData("external_ids", showId)
    }

    context(_: Provider)
    fun getShowImages(
        showId: Int,
        language: String? = null,
    ): ImageReferences? {
        return getShowData(
            "images",
            showId,
            mapOf(
                "language" to language,
            ),
        )
    }

    context(_: Provider)
    fun getShowKeywords(showId: Int): ShowKeywords? {
        return getShowData("keywords", showId)
    }

    context(_: Provider)
    fun getShowRecommendations(
        showId: Int,
        language: String? = null,
        page: Int = 1,
    ): ShowRecommendations? {
        return getShowData(
            "recommendations",
            showId,
            mapOf(
                "language" to language,
                "page" to page,
            ),
        )
    }

    context(_: Provider)
    fun getShowSimilar(
        showId: Int,
        language: String? = null,
        page: Int = 1,
    ): ShowSimilar? {
        return getShowData(
            "similar",
            showId,
            mapOf(
                "language" to language,
                "page" to page,
            ),
        )
    }

    context(_: Provider)
    fun getShowTranslations(showId: Int): ShowTranslations? {
        return getShowData("translations", showId)
    }

    context(_: Provider)
    fun getShowVideos(
        showId: Int,
        language: String? = null,
    ): VideoReferences? {
        return getShowData(
            "videos",
            showId,
            mapOf(
                "language" to language,
            ),
        )
    }

    context(_: Provider)
    fun getSeasonDetails(
        showId: Int,
        seasonNumber: Int,
        language: String? = null,
    ): SeasonDetails? {
        return getSeasonData(
            null,
            showId,
            seasonNumber,
            mapOf(
                "language" to language,
            ),
        )
    }

    context(_: Provider)
    fun getSeasonAggregateCredits(
        showId: Int,
        seasonNumber: Int,
        language: String? = null,
    ): AggregateCredits? {
        return getSeasonData(
            "aggregate_credits",
            showId,
            seasonNumber,
            mapOf(
                "language" to language,
            ),
        )
    }

    context(_: Provider)
    fun getSeasonExternalIds(
        showId: Int,
        seasonNumber: Int,
    ): SeasonExternalIds? {
        return getSeasonData(
            "external_ids",
            showId,
            seasonNumber,
        )
    }

    context(_: Provider)
    fun getSeasonImages(
        showId: Int,
        seasonNumber: Int,
        language: String? = null,
    ): ImageReferences? {
        return getSeasonData(
            "images",
            showId,
            seasonNumber,
            mapOf(
                "language" to language,
            ),
        )
    }

    context(_: Provider)
    fun getSeasonTranslations(
        showId: Int,
        seasonNumber: Int,
    ): SeasonTranslations? {
        return getSeasonData(
            "translations",
            showId,
            seasonNumber,
        )
    }

    context(_: Provider)
    fun getSeasonVideos(
        showId: Int,
        seasonNumber: Int,
        language: String? = null,
    ): VideoReferences? {
        return getSeasonData(
            "videos",
            showId,
            seasonNumber,
            mapOf(
                "language" to language,
            ),
        )
    }

    context(_: Provider)
    fun getEpisodeDetails(
        showId: Int,
        seasonNumber: Int,
        episodeNumber: Int,
        language: String? = null,
    ): EpisodeDetails? {
        return getEpisodeData(
            null,
            showId,
            seasonNumber,
            episodeNumber,
            mapOf(
                "language" to language,
            ),
        )
    }

    context(_: Provider)
    fun getEpisodeCredits(
        showId: Int,
        seasonNumber: Int,
        episodeNumber: Int,
        language: String? = null,
    ): EpisodeCredits? {
        return getEpisodeData(
            "credits",
            showId,
            seasonNumber,
            episodeNumber,
            mapOf(
                "language" to language,
            ),
        )
    }

    context(_: Provider)
    fun getEpisodeExternalIds(
        showId: Int,
        seasonNumber: Int,
        episodeNumber: Int,
    ): EpisodeExternalIds? {
        return getEpisodeData(
            "external_ids",
            showId,
            seasonNumber,
            episodeNumber,
        )
    }

    context(_: Provider)
    fun getEpisodeImages(
        showId: Int,
        seasonNumber: Int,
        episodeNumber: Int,
        language: String? = null,
    ): ImageReferences? {
        return getEpisodeData(
            "images",
            showId,
            seasonNumber,
            episodeNumber,
            mapOf(
                "language" to language,
            ),
        )
    }

    context(_: Provider)
    fun getEpisodeTranslations(
        showId: Int,
        seasonNumber: Int,
        episodeNumber: Int,
    ): EpisodeTranslations? {
        return getEpisodeData(
            "translations",
            showId,
            seasonNumber,
            episodeNumber,
        )
    }

    context(_: Provider)
    fun getEpisodeVideos(
        showId: Int,
        seasonNumber: Int,
        episodeNumber: Int,
        language: String? = null,
    ): VideoReferences? {
        return getEpisodeData(
            "videos",
            showId,
            seasonNumber,
            episodeNumber,
            mapOf(
                "language" to language,
            ),
        )
    }

    context(_: Provider)
    fun getEpisodeGroupDetails(groupId: String): EpisodeGroupDetails? {
        return getData("tv/episode_group/$groupId")
    }
}
