package com.example.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GitHubUserDto(
  val id: Long,
  val login: String,
  val name: String? = null,
  @SerialName("avatar_url") val avatarUrl: String = "",
  @SerialName("html_url") val htmlUrl: String = "",
  val email: String? = null,
)

@Serializable
data class GitHubRepoDto(
  val id: Long,
  val name: String,
  @SerialName("full_name") val fullName: String,
  val description: String? = null,
  @SerialName("private") val isPrivate: Boolean = false,
  @SerialName("default_branch") val defaultBranch: String = "main",
  @SerialName("updated_at") val updatedAt: String = "",
  @SerialName("html_url") val htmlUrl: String = "",
  val owner: GitHubOwnerDto,
  val size: Long = 0L,
)

@Serializable
data class GitHubOwnerDto(
  val login: String,
  @SerialName("avatar_url") val avatarUrl: String = "",
)

@Serializable
data class CreateRepoRequestDto(
  val name: String,
  val description: String? = null,
  @SerialName("private") val isPrivate: Boolean = false,
  @SerialName("auto_init") val autoInit: Boolean = true,
)

@Serializable
data class GitHubBranchDto(
  val name: String,
  val commit: GitHubBranchCommitRefDto,
  @SerialName("protected") val isProtected: Boolean = false,
)

@Serializable
data class GitHubBranchCommitRefDto(
  val sha: String,
  val url: String = "",
)

@Serializable
data class GitHubCommitDetailDto(
  val sha: String,
  @SerialName("html_url") val htmlUrl: String = "",
  val commit: GitHubCommitMetaDto,
)

@Serializable
data class GitHubCommitMetaDto(
  val message: String = "",
  val author: GitHubCommitAuthorDto? = null,
  val tree: GitHubTreePointerDto? = null,
)

@Serializable
data class GitHubCommitAuthorDto(
  val name: String = "",
  val email: String = "",
  val date: String = "",
)

@Serializable
data class GitHubTreePointerDto(
  val sha: String,
)

@Serializable
data class GitTreeResponseDto(
  val sha: String,
  val tree: List<GitTreeItemDto> = emptyList(),
  val truncated: Boolean = false,
)

@Serializable
data class GitTreeItemDto(
  val path: String,
  val mode: String = "100644",
  val type: String = "blob",
  val sha: String? = null,
  val size: Long? = null,
)

@Serializable
data class CreateTreeRequestDto(
  @SerialName("base_tree") val baseTree: String? = null,
  val tree: List<CreateTreeItemDto>,
)

@Serializable
data class CreateTreeItemDto(
  val path: String,
  val mode: String = "100644",
  val type: String = "blob",
  val sha: String? = null,
)

@Serializable
data class GitBlobRequestDto(
  val content: String,
  val encoding: String = "base64",
)

@Serializable
data class GitBlobResponseDto(
  val sha: String,
  val url: String = "",
)

@Serializable
data class GitBlobContentDto(
  val sha: String,
  val size: Long = 0L,
  val content: String = "",
  val encoding: String = "base64",
)

@Serializable
data class GitCommitRequestDto(
  val message: String,
  val tree: String,
  val parents: List<String>,
)

@Serializable
data class GitCommitResponseDto(
  val sha: String,
  @SerialName("html_url") val htmlUrl: String = "",
  val message: String = "",
)

@Serializable
data class GitRefResponseDto(
  val ref: String,
  @SerialName("object") val refObject: GitRefObjectDto,
)

@Serializable
data class GitRefObjectDto(
  val sha: String,
  val type: String = "commit",
)

@Serializable
data class UpdateRefRequestDto(
  val sha: String,
  val force: Boolean = false,
)

@Serializable
data class PutContentRequestDto(
  val message: String,
  val content: String,
  val branch: String? = null,
)

@Serializable
data class PutContentResponseDto(
  val commit: GitCommitResponseDto? = null,
)

@Serializable
data class GitHubApiErrorDto(
  val message: String? = null,
  val errors: List<GitHubApiSubErrorDto> = emptyList(),
)

@Serializable
data class GitHubApiSubErrorDto(
  val resource: String? = null,
  val field: String? = null,
  val code: String? = null,
  val message: String? = null,
)

@Serializable
data class OAuthExchangeRequestDto(
  val code: String,
  val state: String,
  @SerialName("code_verifier") val codeVerifier: String,
  @SerialName("redirect_uri") val redirectUri: String,
)

@Serializable
data class OAuthExchangeResponseDto(
  @SerialName("access_token") val accessToken: String,
  @SerialName("token_type") val tokenType: String = "bearer",
  val scope: String = "",
  @SerialName("expires_in") val expiresIn: Long? = null,
  val user: GitHubUserDto? = null,
)

@Serializable
data class OAuthRevokeRequestDto(
  @SerialName("access_token") val accessToken: String,
)

@Serializable
data class BackendErrorDto(
  val error: String? = null,
  val message: String? = null,
)
