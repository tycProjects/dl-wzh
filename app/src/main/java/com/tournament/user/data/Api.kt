package com.tournament.user.data

import okhttp3.MultipartBody
import retrofit2.http.*

interface Api {
    @POST("auth/register") suspend fun register(@Body b: Map<String, String>): AuthRes
    @POST("auth/login") suspend fun login(@Body b: Map<String, String>): AuthRes
    @POST("auth/forgot") suspend fun forgot(@Body b: Map<String, String>): Ok
    @POST("auth/reset") suspend fun reset(@Body b: Map<String, String>): Ok
    @GET("me") suspend fun me(): MeRes
    @PUT("me") suspend fun updateMe(@Body b: Map<String, String>): MeRes
    @Multipart @POST("me/avatar") suspend fun avatar(@Part file: MultipartBody.Part): AvatarRes
    @POST("device") suspend fun registerDevice(@Body b: Map<String, String>): Ok
    @HTTP(method = "DELETE", path = "device", hasBody = true) suspend fun unregisterDevice(@Body b: Map<String, String>): Ok
    @GET("categories") suspend fun categories(): CategoriesRes
    @GET("content") suspend fun content(): ContentRes
    @GET("app/update") suspend fun update(@Query("app") app: String, @Query("version") v: Int): UpdateRes
    @GET("tournaments") suspend fun tournaments(@Query("category") c: String?, @Query("status") s: String?): TournamentsRes
    @GET("tournaments/{id}") suspend fun tournament(@Path("id") id: Int): DetailRes
    @POST("tournaments/{id}/join") suspend fun join(@Path("id") id: Int, @Body b: JoinReq): JoinRes
    @PUT("tournaments/{id}/slots/{slot}") suspend fun renameSlot(@Path("id") id: Int, @Path("slot") slot: Int, @Body b: Map<String, String>): Ok
    @GET("tournaments/{id}/results") suspend fun results(@Path("id") id: Int): ResultsRes
    @GET("my/matches") suspend fun myMatches(): MyMatchesRes
    @GET("leaderboard") suspend fun leaderboard(@Query("period") p: String): LeaderRes
    @GET("wallet") suspend fun wallet(@Query("offset") o: Int = 0): WalletRes
    @GET("deposits") suspend fun deposits(): DepositsRes
    @POST("deposits") suspend fun deposit(@Body b: DepositReq): DepositRes
    @GET("withdrawals") suspend fun withdrawals(): WithdrawalsRes
    @POST("withdrawals") suspend fun withdraw(@Body b: WithdrawReq): Ok
    @GET("notifications") suspend fun notifications(@Query("offset") o: Int = 0): NotifsRes
}
