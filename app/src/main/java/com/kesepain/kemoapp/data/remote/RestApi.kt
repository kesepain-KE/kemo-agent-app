package com.kesepain.kemoapp.data.remote

import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Multipart
import retrofit2.http.Part
import retrofit2.http.Query
import retrofit2.http.Streaming

interface RestApi {
    @GET("v1/health") suspend fun health(): Response<ResponseBody>
    @GET("v1/history/tags") suspend fun tags(@Query("offset") offset: Int): Response<ResponseBody>
    @GET("v1/runtime/tokens") suspend fun report(@retrofit2.http.QueryMap filters: Map<String, String>): Response<ResponseBody>
    @GET("v1/memory/summary") suspend fun memory(): Response<ResponseBody>
    @POST("v1/memory/summary") suspend fun searchMemory(@Body body: RequestBody): Response<ResponseBody>
    @GET("v1/memory/item") suspend fun memoryItem(@Query("tier") tier: String, @Query("filename") file: String): Response<ResponseBody>
    @GET("v1/memory/sources") suspend fun sources(
        @Query("memory_ref") ref: String, @Query("archive_id") archive: String?, @Query("offset") offset: Int,
    ): Response<ResponseBody>
    @GET("v1/conversations/{id}/summary-card") suspend fun summary(@Path("id") id: String): Response<ResponseBody>
    @GET("v1/conversations/{id}/todo") suspend fun board(@Path("id") id: String): Response<ResponseBody>
    @GET("v1/conversations/{id}/decisions") suspend fun decisions(@Path("id") id: String): Response<ResponseBody>
    @POST("v1/conversations/{id}/decisions/{decision}/answer") suspend fun answer(
        @Path("id") id: String, @Path("decision") decision: String, @Body body: RequestBody,
    ): Response<ResponseBody>
    @GET("v1/conversations") suspend fun conversations(
        @Query("limit") limit: Int = 50,
        @Query("before") before: String = "",
        @Query("query") query: String = "",
        @Query("archive_date") date: String? = null, @Query("tag_id") tag: Long? = null,
    ): Response<ResponseBody>
    @GET("v1/conversations/active") suspend fun activeConversation(@Query("client_id") clientId: String): Response<ResponseBody>
    @POST("v1/conversations/bulk-delete") suspend fun deleteAllConversations(): Response<ResponseBody>
    @retrofit2.http.PATCH("v1/conversations/{id}") suspend fun renameConversation(@Path("id") id: String, @Body body: RequestBody): Response<ResponseBody>
    @GET("v1/conversations/{id}/messages") suspend fun conversationMessages(
        @Path("id") id: String, @Query("limit") limit: Int = 20, @Query("view") view: String = "turns",
        @Query("integration_id") turn: String? = null, @Query("before") before: Long? = null,
        @Query("after") after: Long? = null, @Query("tool_seq") tool: Long? = null,
    ): Response<ResponseBody>
    @DELETE("v1/conversations/{id}") suspend fun deleteConversation(
        @Path("id") id: String,
        @Query("client_id") clientId: String = "",
    ): Response<ResponseBody>
    @POST("v1/conversations/{id}/close") suspend fun closeConversation(
        @Path("id") id: String,
        @Query("client_id") clientId: String = "",
    ): Response<ResponseBody>
    @POST("v1/conversations/{id}/reopen") suspend fun reopenConversation(
        @Path("id") id: String,
        @Query("client_id") clientId: String,
    ): Response<ResponseBody>
    @POST("v1/conversations/{id}/compress") suspend fun compressConversation(@Path("id") id: String): Response<ResponseBody>
    @POST("v1/conversations/{id}/withdraw-integration") suspend fun withdrawIntegration(@Path("id") id: String, @Body body: RequestBody): Response<ResponseBody>
    @POST("v1/guidance") suspend fun submitGuidance(@Body body: RequestBody): Response<ResponseBody>
    @POST("v1/runs/{id}/cancel") suspend fun cancelRun(
        @Path("id") id: String,
        @Query("session_id") sessionId: String,
    ): Response<ResponseBody>
    @GET("v1/runs/active") suspend fun activeRuns(
        @Query("client_id") clientId: String = "",
        @Query("session_id") sessionId: String = "",
    ): Response<ResponseBody>
    @GET("v1/runs/{id}/snapshot") suspend fun runSnapshot(
        @Path("id") id: String,
        @Query("session_id") sessionId: String,
        @Query("after") after: Long = 0,
    ): Response<ResponseBody>
    @GET("v1/task_plans") suspend fun taskPlans(@Query("session_id") sessionId: String): Response<ResponseBody>
    @POST("v1/task_plans/{id}/{action}") suspend fun taskAction(
        @Path("id") id: String,
        @Path("action") action: String,
        @Query("session_id") sessionId: String,
    ): Response<ResponseBody>
    @GET("v1/cron") suspend fun cron(): Response<ResponseBody>
    @GET("v1/cron/{id}") suspend fun cronDetail(@Path("id") id: String): Response<ResponseBody>
    @POST("v1/cron") suspend fun createCron(@Body body: RequestBody): Response<ResponseBody>
    @PUT("v1/cron/{id}") suspend fun updateCron(@Path("id") id: String, @Body body: RequestBody): Response<ResponseBody>
    @DELETE("v1/cron/{id}") suspend fun deleteCron(@Path("id") id: String): Response<ResponseBody>
    @GET("v1/status") suspend fun sections(
        @Query("sections") sections: String, @Query("session_id") session: String?,
    ): Response<ResponseBody>
    @GET("v1/status") suspend fun status(
        @Query("session_id") sessionId: String = "",
        @Query("client_id") clientId: String = "",
    ): Response<ResponseBody>
    @GET("v1/expands") suspend fun expands(): Response<ResponseBody>
    @GET("v1/expands/data") suspend fun expandsData(): Response<ResponseBody>
    @GET("v1/senses") suspend fun senses(): Response<ResponseBody>
    @GET("v1/files") suspend fun files(
        @Query("scope") scope: String = "download",
        @Query("path") path: String = "",
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 100,
        @Query("refresh") refresh: Boolean = false,
    ): Response<ResponseBody>
    @Multipart @POST("v1/upload") suspend fun uploadFile(@Part file: MultipartBody.Part): Response<ResponseBody>
    @GET("v1/files/download/grant") suspend fun fileGrant(@Query("path") path: String): Response<ResponseBody>
    @POST("v1/files/{scope}/change") suspend fun changeFile(
        @Path("scope") scope: String, @Query("path") path: String, @Body body: RequestBody,
    ): Response<ResponseBody>
    @POST("v1/knowledge/user/change") suspend fun changeKnowledge(
        @Query("path") path: String, @Body body: RequestBody,
    ): Response<ResponseBody>
    @GET("v1/knowledge") suspend fun knowledge(): Response<ResponseBody>
    @GET("v1/skills") suspend fun skills(): Response<ResponseBody>
    @GET("v1/artifacts") suspend fun artifacts(): Response<ResponseBody>
    @POST("v1/artifacts/{id}/revoke") suspend fun revokeArtifact(@Path("id") id: String): Response<ResponseBody>
    @GET("v1/token_usage") suspend fun tokenUsage(
        @Query("group_by") group: String,
    ): Response<ResponseBody>
    @GET("v1/models") suspend fun models(@Query("refresh") refresh: Boolean = false): Response<ResponseBody>
    @GET("v1/models/capabilities") suspend fun modelCapabilities(@Query("model") model: String, @Query("refresh") refresh: Boolean = false): Response<ResponseBody>
    @PUT("v1/provider/model") suspend fun setModel(@Body body: RequestBody): Response<ResponseBody>
    @GET("v1/config") suspend fun config(): Response<ResponseBody>
    @retrofit2.http.PATCH("v1/config") suspend fun patchConfig(@Body body: RequestBody): Response<ResponseBody>
    @Streaming @GET("v1/avatar") suspend fun avatar(): Response<ResponseBody>
    @GET("v1/framework/version") suspend fun frameworkVersion(): Response<ResponseBody>
    @GET("v1/version") suspend fun version(): Response<ResponseBody>
}
