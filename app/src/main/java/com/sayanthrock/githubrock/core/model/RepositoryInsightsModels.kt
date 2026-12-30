package com.sayanthrock.githubrock.core.model

import kotlinx.serialization.Serializable

/** One day (or week) bucket from GitHub's repository traffic API. */
@Serializable
data class TrafficDay(
    val timestamp: String = "",
    val count: Int = 0,
    val uniques: Int = 0
)

/** GET /repos/{owner}/{repo}/traffic/views — last 14 days, push access required. */
@Serializable
data class TrafficViews(
    val count: Int = 0,
    val uniques: Int = 0,
    val views: List<TrafficDay> = emptyList()
)

/** GET /repos/{owner}/{repo}/traffic/clones — last 14 days, push access required. */
@Serializable
data class TrafficClones(
    val count: Int = 0,
    val uniques: Int = 0,
    val clones: List<TrafficDay> = emptyList()
)

/** GET /repos/{owner}/{repo}/traffic/popular/paths — top 10, last 14 days. */
@Serializable
data class PopularPath(
    val path: String = "",
    val title: String = "",
    val count: Int = 0,
    val uniques: Int = 0
)

/** GET /repos/{owner}/{repo}/traffic/popular/referrers — top 10, last 14 days. */
@Serializable
data class PopularReferrer(
    val referrer: String = "",
    val count: Int = 0,
    val uniques: Int = 0
)

/**
 * Real repository insights. Traffic parts stay null (never invented) when
 * GitHub refuses them; [trafficError] then explains why in plain words.
 * Contributors are public data and load even without traffic permission.
 */
data class RepositoryInsights(
    val views: TrafficViews? = null,
    val clones: TrafficClones? = null,
    val popularPaths: List<PopularPath> = emptyList(),
    val popularReferrers: List<PopularReferrer> = emptyList(),
    val contributors: List<Contributor> = emptyList(),
    val trafficError: String? = null,
    val contributorsError: String? = null
)

object RepositoryInsightsPolicy {
    /** Honest, plain explanation for a failed traffic request. */
    fun trafficErrorMessage(httpCode: Int): String = when (httpCode) {
        401 -> "Sign in to see repository traffic. GitHub only shows views and clones to signed-in users with push (admin/write) access to this repository."
        403, 404 -> "Traffic is not available for your account on this repository. GitHub only shows views, clones, popular pages and referrers to users with push (admin/write) access. No numbers are shown because GitHub did not provide them."
        429 -> "GitHub rate limit reached. Wait a little, then try again."
        else -> "GitHub could not provide traffic data (HTTP $httpCode). No numbers are shown because GitHub did not provide them."
    }
}
