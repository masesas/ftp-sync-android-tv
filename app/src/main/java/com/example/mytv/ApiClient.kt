package com.example.mytv

import android.content.Intent
import android.util.Log
import android.widget.Toast
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.Date

object RetrofitClient {
	private const val BASE_URL = "https://www.googleapis.com"
	private const val OAUTH2_URL = "https://oauth2.googleapis.com"

	val retrofit: Retrofit by lazy {
		val interceptor = HttpLoggingInterceptor()
		interceptor.setLevel(HttpLoggingInterceptor.Level.BODY)
		val client = OkHttpClient.Builder().addInterceptor(interceptor).build()

		Retrofit.Builder()
			.baseUrl(BASE_URL)
			.client(client)
			.addConverterFactory(GsonConverterFactory.create())
			.build()
	}

	val retrofitOauth2: Retrofit by lazy {
		val interceptor = HttpLoggingInterceptor()
		interceptor.setLevel(HttpLoggingInterceptor.Level.BODY)
		val client = OkHttpClient.Builder().addInterceptor(interceptor).build()

		Retrofit.Builder()
			.baseUrl(OAUTH2_URL)
			.client(client)
			.addConverterFactory(GsonConverterFactory.create())
			.build()
	}
}

object ApiClient {
	val apiService: ApiService by lazy {
		RetrofitClient.retrofit.create(ApiService::class.java)
	}

	private val oauth2ApiService: Oauth2ApiService by lazy {
		RetrofitClient.retrofitOauth2.create(Oauth2ApiService::class.java)
	}

	private var token = ""
	private var updatedToken = Date()

	suspend fun getFolder(id: String = "root"): List<DriveFile> {
		return handleError {
			apiService.searchFolders(
				getHeaders(),
				"'${id}' in parents and mimeType = 'application/vnd.google-apps.folder' and 'me' in owners and trashed = false"
			).files
		} ?: emptyList()
	}

	private suspend fun <B> handleError(execue: suspend () -> B): B? {
		return try {
			execue()
		} catch (e: Exception) {
			if (e is HttpException && e.code() == 401) {
				storage.logout()
				activeActivity()?.let {
					it.startActivity(Intent(it, LoginActivity::class.java).apply {
						flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
					})
				}
			} else {
				Toast.makeText(activeActivity(), e.toString(), Toast.LENGTH_SHORT).show()
			}
			null
		}
	}

	suspend fun getFile(id: String = storage.folderID): MutableList<DriveFile> {
		return handleError {
			apiService.searchFolders(
				getHeaders(),
				"'${id}' in parents and (mimeType contains 'image/' or mimeType contains 'video/') and trashed = false and 'me' in owners"
			).files
		} ?: mutableListOf()
	}

	suspend fun getUserInfo(): String? {
		return handleError {
			apiService.getInfo(
				getHeaders()
			).email
		}
	}

	suspend fun getHeaders(): MutableMap<String, String> {

		if (isTokenExpired()) {
			try {
				val driveToken = oauth2ApiService.token(
					mapOf(
						"client_id" to "870977603734-uvb9g8immg5me88uphv8uorg0ovejnjq.apps.googleusercontent.com",
						"client_secret" to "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",
						"grant_type" to "refresh_token",
						"refresh_token" to storage.token
					)
				)

				token = driveToken.accessToken
				updatedToken = Date()
			} catch (e: Exception) {
				if (e is HttpException && e.code() == 400) {
					storage.logout()
					activeActivity()?.let {
						it.startActivity(Intent(it, LoginActivity::class.java).apply {
							flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
						})
					}
				} else {
					Log.e("APP LOG ERROR", e.toString())
					Toast.makeText(activeActivity(), e.toString(), Toast.LENGTH_SHORT).show()
				}
			}
		}

		val headers: MutableMap<String, String> = mutableMapOf()
		headers["Content-Type"] = "application/json"
		headers["Accept"] = "application/json"
		headers["Authorization"] = "Bearer $token"

		return headers
	}

	private fun isTokenExpired(): Boolean {
		if (token.isEmpty()) {
			return true
		}

		val diff: Long = Date().time - updatedToken.time
		val seconds = diff / 1000
		val minutes = seconds / 60

		return minutes > 50
	}
}