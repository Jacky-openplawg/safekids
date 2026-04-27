package com.safekids.parent.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

class TokenRepository(context: Context) {

    private val sp: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "safekids_auth"
        private const val KEY_TOKEN = "jwt_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USER_PHONE = "user_phone"
    }

    // Synchronous read for OkHttp interceptor
    fun getTokenSync(): String? = sp.getString(KEY_TOKEN, null)

    val tokenFlow: Flow<String?> = flow {
        emit(sp.getString(KEY_TOKEN, null))
    }

    suspend fun saveToken(token: String, userId: String, phone: String) {
        withContext(Dispatchers.IO) {
            sp.edit {
                putString(KEY_TOKEN, token)
                putString(KEY_USER_ID, userId)
                putString(KEY_USER_PHONE, phone)
            }
        }
    }

    suspend fun clearToken() {
        withContext(Dispatchers.IO) {
            sp.edit { clear() }
        }
    }

    suspend fun getToken(): String? {
        return withContext(Dispatchers.IO) {
            sp.getString(KEY_TOKEN, null)
        }
    }

    val isLoggedIn: Boolean
        get() = sp.getString(KEY_TOKEN, null) != null

    val userId: String?
        get() = sp.getString(KEY_USER_ID, null)

    val userPhone: String?
        get() = sp.getString(KEY_USER_PHONE, null)
}
