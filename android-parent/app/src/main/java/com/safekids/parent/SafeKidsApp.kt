package com.safekids.parent

import android.app.Application
import com.safekids.parent.data.api.AuthInterceptor
import com.safekids.parent.data.api.SafeKidsApi
import com.safekids.parent.data.repository.SafeKidsRepository
import com.safekids.parent.data.repository.TokenRepository
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class SafeKidsApp : Application() {

    companion object {
        const val BASE_URL = "http://139.224.165.227:3000/"
        lateinit var instance: SafeKidsApp
            private set
    }

    lateinit var tokenRepository: TokenRepository
        private set

    lateinit var api: SafeKidsApi
        private set

    lateinit var repository: SafeKidsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        tokenRepository = TokenRepository(this)

        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokenRepository))
            .addInterceptor(logging)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        api = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SafeKidsApi::class.java)

        repository = SafeKidsRepository(api, tokenRepository)
    }
}
