package com.example.myandroidapp

import android.app.Application
import com.example.myandroidapp.ads.AdManager

class MyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AdManager.init(this)
    }
}
