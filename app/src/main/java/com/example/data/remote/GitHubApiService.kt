package com.example.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface GitHubApiService {

  @GET("user")
  suspend fun getAuthenticatedUser(): GitHubUserDto

  @GET("user/repos")
  suspend fun listUserRepositories(
    @Query("sort") sort: String = "updated",
    @Query("direction") direction: String = "desc",
    @Query("per_page") perPage: Int = 100,
    @Query("page") page: Int = 1,
    @Query("affiliation") affiliation: String = "owner,collaborator",
  ): List<GitHubRepoDto>

  @POST("user/repos")
  suspend fun createRepository(@Body request: CreateRepoRequestDto): GitHubRepoDto

  @GET("repos/{owner}/{repo}/branches")
  suspend fun listBranches(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Query("per_page") perPage: Int = 100,
  ): List<GitHubBranchDto>

  @GET("repos/{owner}/{repo}/commits/{ref}")
  suspend fun getCommit(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("ref") ref: String,
  ): GitHubCommitDetailDto

  @GET("repos/{owner}/{repo}/git/trees/{treeSha}")
  suspend fun getGitTree(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("treeSha") treeSha: String,
    @Query("recursive") recursive: Int = 1,
  ): GitTreeResponseDto

  @GET("repos/{owner}/{repo}/git/blobs/{fileSha}")
  suspend fun getBlob(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("fileSha") fileSha: String,
  ): GitBlobContentDto

  @POST("repos/{owner}/{repo}/git/blobs")
  suspend fun createBlob(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: GitBlobRequestDto,
  ): GitBlobResponseDto

  @POST("repos/{owner}/{repo}/git/trees")
  suspend fun createTree(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: CreateTreeRequestDto,
  ): GitTreeResponseDto

  @POST("repos/{owner}/{repo}/git/commits")
  suspend fun createCommit(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Body request: GitCommitRequestDto,
  ): GitCommitResponseDto

  @GET("repos/{owner}/{repo}/git/ref/heads/{branch}")
  suspend fun getBranchRef(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("branch", encoded = true) branch: String,
  ): GitRefResponseDto

  @PATCH("repos/{owner}/{repo}/git/refs/heads/{branch}")
  suspend fun updateBranchRef(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("branch", encoded = true) branch: String,
    @Body request: UpdateRefRequestDto,
  ): GitRefResponseDto

  @PUT("repos/{owner}/{repo}/contents/{path}")
  suspend fun putFileContent(
    @Path("owner") owner: String,
    @Path("repo") repo: String,
    @Path("path", encoded = true) path: String,
    @Body request: PutContentRequestDto,
  ): PutContentResponseDto
}

interface OAuthBackendService {
  @POST("oauth/github/exchange")
  suspend fun exchangeAuthorizationCode(
    @Body request: OAuthExchangeRequestDto,
  ): OAuthExchangeResponseDto

  @POST("oauth/github/revoke")
  suspend fun revokeToken(
    @Body request: OAuthRevokeRequestDto,
  )
}
