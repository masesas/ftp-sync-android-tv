package com.example.mytv

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HeaderMap
import retrofit2.http.POST
import retrofit2.http.Query

interface ApiService {
	@GET("/drive/v3/files")
	suspend fun searchFolders(
		@HeaderMap headers: Map<String, String> = mapOf(),
		@Query("q") q: String
	): DriveFiles

	@GET("/oauth2/v3/userinfo")
	suspend fun getInfo(
		@HeaderMap headers: Map<String, String> = mapOf()
	): UserInfo
}

interface Oauth2ApiService {
	@POST("/token")
	suspend fun token(
		@Body parameters: Map<String, String>
	): DriveToken
}