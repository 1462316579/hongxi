package com.example.myandroidapp.ads

import android.app.Activity
import android.app.Application
import android.util.Log
import android.view.ViewGroup
import com.yufeng.AdConfig
import com.yufeng.YFSdk
import com.yufeng.ads.YFAdBuilder
import com.yufeng.ads.banner.YFBannerAd
import com.yufeng.ads.interstitial.YFInterstitialAd
import com.yufeng.ads.nativeExpress.YFNativeExpressAd
import com.yufeng.ads.reward.YFRewardAd
import com.yufeng.ads.splash.YFSplashAd
import com.yufeng.listener.YFBannerAdListener
import com.yufeng.listener.YFInterstitialAdListener
import com.yufeng.listener.YFNativeAdListener
import com.yufeng.listener.YFRewardAdListener
import com.yufeng.listener.YFSplashAdListener

object AdManager {
    private const val TAG = "AdManager"

    @Volatile
    var initialized: Boolean = false
        private set

    fun init(app: Application) {
        if (AdIds.APP_ID.isBlank() || AdIds.APP_ID == "YOUR_APP_ID") {
            Log.w(TAG, "skip init: APP_ID not configured")
            return
        }
        val config = AdConfig.Builder()
            .appId(AdIds.APP_ID)
            .build()
        YFSdk.initSdk(app, config, object : YFSdk.InitCallback {
            override fun success() {
                initialized = true
                Log.i(TAG, "YFSdk init success")
            }

            override fun fail(code: Int, msg: String?) {
                initialized = false
                Log.w(TAG, "YFSdk init fail: $code $msg")
            }
        })
    }

    fun isReady(adId: String): Boolean {
        return initialized && adId.isNotBlank() && !adId.startsWith("YOUR_")
    }

    fun loadSplash(activity: Activity, container: ViewGroup, adId: String = AdIds.SPLASH, listener: YFSplashAdListener) {
        if (!isReady(adId)) return
        val builder = YFAdBuilder.Builder().setAdId(adId).build()
        YFSplashAd(builder, activity, container, listener)
    }

    fun loadBanner(activity: Activity, container: ViewGroup, adId: String = AdIds.BANNER_HOME, listener: YFBannerAdListener): YFBannerAd? {
        if (!isReady(adId)) return null
        val builder = YFAdBuilder.Builder().setAdId(adId).build()
        return YFBannerAd(builder, activity, container, listener)
    }

    fun loadNativeExpress(activity: Activity, container: ViewGroup, adId: String = AdIds.NATIVE_FEED, listener: YFNativeAdListener): YFNativeExpressAd? {
        if (!isReady(adId)) return null
        val builder = YFAdBuilder.Builder().setAdId(adId).build()
        return YFNativeExpressAd(builder, activity, container, listener)
    }

    fun loadInterstitial(activity: Activity, adId: String = AdIds.INTERSTITIAL_DETAIL, listener: YFInterstitialAdListener): YFInterstitialAd? {
        if (!isReady(adId)) return null
        val builder = YFAdBuilder.Builder().setAdId(adId).build()
        return YFInterstitialAd(builder, activity, listener)
    }

    fun loadReward(activity: Activity, adId: String = AdIds.REWARD_TASK, listener: YFRewardAdListener): YFRewardAd? {
        if (!isReady(adId)) return null
        val builder = YFAdBuilder.Builder().setAdId(adId).build()
        return YFRewardAd(builder, activity, listener)
    }
}
