package com.sayanthrock.githubrock.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** Organization repository custom property definition (GitHub REST). */
@Serializable
data class CustomPropertySchema(
    @SerialName("property_name") val propertyName: String,
    @SerialName("value_type") val valueType: String = "string",
    val required: Boolean = false,
    @SerialName("default_value") val defaultValue: JsonElement? = null,
    val description: String? = null,
    @SerialName("allowed_values") val allowedValues: List<String>? = null,
    @SerialName("values_editable_by") val valuesEditableBy: String? = null,
    @SerialName("require_explicit_values") val requireExplicitValues: Boolean = false,
    @SerialName("source_type") val sourceType: String? = null,
    val url: String? = null
)

@Serializable
data class CustomPropertyValue(
    @SerialName("property_name") val propertyName: String,
    val value: JsonElement? = null
)

@Serializable
data class OrgRepositoryPropertyValues(
    @SerialName("repository_id") val repositoryId: Long = 0,
    @SerialName("repository_name") val repositoryName: String = "",
    @SerialName("repository_full_name") val repositoryFullName: String = "",
    val properties: List<CustomPropertyValue> = emptyList()
)

@Serializable
data class CustomPropertiesSchemaRequest(val properties: List<CustomPropertySchema>)

@Serializable
data class CustomPropertyValuesRequest(
    @SerialName("repository_names") val repositoryNames: List<String>,
    val properties: List<CustomPropertyValue>
)

@Serializable
data class RepositoryPropertyValuesRequest(val properties: List<CustomPropertyValue>)

@Serializable
data class CustomPropertySearchResponse(
    @SerialName("total_count") val totalCount: Int = 0,
    val items: List<CustomPropertySearchItem> = emptyList()
)

@Serializable
data class CustomPropertySearchItem(
    @SerialName("full_name") val fullName: String = "",
    val description: String? = null,
    @SerialName("html_url") val htmlUrl: String = ""
)

/**
 * Real GitHub REST endpoints for organization custom properties.
 * Creating/editing definitions needs organization admin (or the
 * organization custom-properties admin permission); setting values needs
 * org-level edit permission, or repository-actor permission when the
 * property allows it. GitHub returns 403/404 when the account or plan
 * (for example a non-enterprise organization for some value scopes)
 * does not allow the call — callers must surface that, never fake success.
 */
interface CustomPropertiesApi {
    @GET("orgs/{org}/properties/schema")
    suspend fun schema(@Path("org") org: String): List<CustomPropertySchema>

    @PUT("orgs/{org}/properties/schema/{name}")
    suspend fun createOrUpdateProperty(
        @Path("org") org: String,
        @Path("name") name: String,
        @Body body: CustomPropertySchema
    ): Response<CustomPropertySchema>

    @DELETE("orgs/{org}/properties/schema/{name}")
    suspend fun deleteProperty(
        @Path("org") org: String,
        @Path("name") name: String
    ): Response<Unit>

    @GET("orgs/{org}/properties/values")
    suspend fun organizationValues(
        @Path("org") org: String,
        @Query("repository_query") repositoryQuery: String? = null,
        @Query("per_page") perPage: Int = 100,
        @Query("page") page: Int = 1
    ): List<OrgRepositoryPropertyValues>

    @PATCH("orgs/{org}/properties/values")
    suspend fun setOrganizationValues(
        @Path("org") org: String,
        @Body body: CustomPropertyValuesRequest
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/properties/values")
    suspend fun repositoryValues(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): List<CustomPropertyValue>

    @PATCH("repos/{owner}/{repo}/properties/values")
    suspend fun setRepositoryValues(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: RepositoryPropertyValuesRequest
    ): Response<Unit>

    @GET("search/repositories")
    suspend fun searchRepositories(
        @Query("q") query: String,
        @Query("per_page") perPage: Int = 50
    ): CustomPropertySearchResponse
}
