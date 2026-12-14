package com.example.myandroidapp.ads

import android.app.Activity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.yufeng.ads.banner.YFBannerAd
import com.yufeng.ads.nativeExpress.YFNativeExpressAd
import com.yufeng.listener.AdError
import com.yufeng.listener.YFBannerAdListener
import com.yufeng.listener.YFNativeAdListener

@Composable
fun BannerAdView(
    modifier: Modifier = Modifier,
    adId: String = AdIds.BANNER_HOME,
) {
    val context = LocalContext.current
    val activity = context as? Activity ?: return
    if (!AdManager.isReady(adId)) return

    var adHolder: YFBannerAd? = remember { null }
    DisposableEffect(adId) {
        onDispose { runCatching { adHolder?.destroy() } }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            FrameLayout(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                adHolder = AdManager.loadBanner(activity, this, adId, object : YFBannerAdListener {
                    override fun onLoaded() {}
                    override fun onExposure() {}
                    override fun onError(p0: AdError?) {}
                    override fun onClose() {}
                    override fun onClick() {}
                })
            }
        }
    )
}

@Composable
fun NativeExpressAdView(
    modifier: Modifier = Modifier,
    adId: String = AdIds.NATIVE_FEED,
) {
    val context = LocalContext.current
    val activity = context as? Activity ?: return
    if (!AdManager.isReady(adId)) return

    var adHolder: YFNativeExpressAd? = remember { null }
    DisposableEffect(adId) {
        onDispose { runCatching { adHolder?.destroy() } }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            FrameLayout(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                adHolder = AdManager.loadNativeExpress(activity, this, adId, object : YFNativeAdListener {
                    override fun onLoaded() {}
                    override fun onExposure() {}
                    override fun onError(p0: AdError?) {}
                    override fun onClose() {}
                    override fun onClick() {}
                })
            }
        }
    )
}
