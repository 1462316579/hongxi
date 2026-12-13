package com.example.myandroidapp.ads

import android.app.Activity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.yufeng.base.AdError
import com.yufeng.listener.YFSplashAdListener
import kotlinx.coroutines.delay

@Composable
fun SplashAdScreen(onFinished: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity
    val finished = remember { mutableStateOf(false) }

    fun finishOnce() {
        if (!finished.value) {
            finished.value = true
            onFinished()
        }
    }

    // 未配置广告位时直接跳过
    LaunchedEffect(Unit) {
        if (activity == null || !AdManager.isReady(AdIds.SPLASH)) {
            delay(300)
            finishOnce()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        if (activity != null && AdManager.isReady(AdIds.SPLASH)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        AdManager.loadSplash(activity, this, AdIds.SPLASH, object : YFSplashAdListener {
                            override fun onLoaded() {}
                            override fun onExposure() {}
                            override fun onError(p0: AdError?) { finishOnce() }
                            override fun onClose() { finishOnce() }
                            override fun onClick() {}
                        })
                    }
                }
            )
        } else {
            Text("宏曦影视", color = Color.White)
        }
    }
}
