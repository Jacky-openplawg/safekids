package com.safekids.child

import android.app.Application
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class ChildApp : Application() {

    companion object {
        const val BASE_URL = "http://139.224.165.227:3000/"
        lateinit var instance: ChildApp
            private set
        lateinit var api: ChildApi
            private set
        var deviceToken: String? = null
        var childId: String? = null
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val client = OkHttpClient.Builder()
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
            .create(ChildApi::class.java)

        // Load saved device info
        val prefs = getSharedPreferences("safekids_child", MODE_PRIVATE)
        deviceToken = prefs.getString("device_token", null)
        childId = prefs.getString("child_id", null)
    }

    fun saveDeviceInfo(token: String, id: String) {
        val prefs = getSharedPreferences("safekids_child", MODE_PRIVATE)
        prefs.edit()
            .putString("device_token", token)
            .putString("child_id", id)
            .apply()
        deviceToken = token
        childId = id
    }
}