package com.card.learn.android.viewmodel

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.card.learn.android.CardLearnApp
import com.card.learn.android.config.AppKey
import com.card.learn.android.models.*
import com.card.learn.android.network.RetrofitClient
import com.google.gson.Gson
import kotlinx.coroutines.launch

class AppViewModel : ViewModel() {
    private val api = RetrofitClient.apiService
    private val prefs: SharedPreferences by lazy {
        CardLearnApp.instance.getSharedPreferences("card_learn", Context.MODE_PRIVATE)
    }
    private val gson = Gson()

    // Auth state
    var isLoggedIn by mutableStateOf(false)
        private set
    var userInfo by mutableStateOf<UserInfo?>(null)
        private set
    var token by mutableStateOf("")
        private set
    var stats by mutableStateOf(StudyStats())
        private set

    // Major selection
    var selectedMajorId by mutableStateOf<Int?>(null)
        private set
    var selectedMajorName by mutableStateOf<String?>(null)
        private set

    init {
        checkLoginStatus()
    }

    fun checkLoginStatus() {
        val savedToken = prefs.getString(AppKey.TOKEN, "") ?: ""
        val savedUser = prefs.getString(AppKey.USER_INFO, null)

        if (savedToken.isNotEmpty() && savedUser != null) {
            try {
                val user = gson.fromJson(savedUser, UserInfo::class.java)
                isLoggedIn = true
                userInfo = user
                token = savedToken
                loadStats()
            } catch (_: Exception) {}
        }

        // Restore major selection
        val savedMajorId = prefs.getInt(AppKey.SELECTED_MAJOR_ID, -1)
        if (savedMajorId != -1) {
            selectedMajorId = savedMajorId
        }
        selectedMajorName = prefs.getString(AppKey.SELECTED_MAJOR_NAME, null)
    }

    fun login(user: UserInfo, token: String) {
        isLoggedIn = true
        userInfo = user
        this.token = token

        prefs.edit()
            .putString(AppKey.TOKEN, token)
            .putString(AppKey.USER_INFO, gson.toJson(user))
            .apply()
    }

    fun logout() {
        isLoggedIn = false
        userInfo = null
        token = ""
        stats = StudyStats()

        prefs.edit()
            .remove(AppKey.TOKEN)
            .remove(AppKey.USER_INFO)
            .remove(AppKey.STATS)
            .apply()
    }

    fun saveSelectedMajor(majorId: Int, majorName: String) {
        selectedMajorId = majorId
        selectedMajorName = majorName
        prefs.edit()
            .putInt(AppKey.SELECTED_MAJOR_ID, majorId)
            .putString(AppKey.SELECTED_MAJOR_NAME, majorName)
            .apply()
    }

    fun clearSelectedMajor() {
        selectedMajorId = null
        selectedMajorName = null
        prefs.edit()
            .remove(AppKey.SELECTED_MAJOR_ID)
            .remove(AppKey.SELECTED_MAJOR_NAME)
            .apply()
    }

    private fun loadStats() {
        val savedStats = prefs.getString(AppKey.STATS, null) ?: return
        try {
            stats = gson.fromJson(savedStats, StudyStats::class.java)
        } catch (_: Exception) {}
    }

    fun saveStats() {
        prefs.edit()
            .putString(AppKey.STATS, gson.toJson(stats))
            .apply()
    }

    fun updateLocalStats(prevStatus: Int, newStatus: Int) {
        var learned = stats.learned
        var mastered = stats.mastered
        var review = stats.review

        if (prevStatus == 0 && newStatus >= 1) learned += 1
        // 0 → 2（直接掌握）同样要计入 mastered；1 → 2 才从 review 中扣减。
        if (newStatus == 2 && prevStatus != 2) {
            mastered += 1
            if (prevStatus == 1) review -= 1
        }
        if (prevStatus == 0 && newStatus == 1) review += 1
        if (prevStatus == 2 && newStatus == 1) {
            mastered -= 1
            review += 1
        }

        // 用 copy 生成新对象，触发 Compose 重组（直接改 var 不会通知 State）。
        stats = stats.copy(
            learned = maxOf(0, learned),
            mastered = maxOf(0, mastered),
            review = maxOf(0, review)
        )

        saveStats()
    }

    val authToken: String
        get() = "Bearer $token"
}
