package com.card.learn.android

import android.app.Application

class CardLearnApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: CardLearnApp
            private set
    }
}
