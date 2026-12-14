package com.example.myandroidapp.ui.components

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.widget.ImageView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import java.nio.ByteBuffer

@Composable
fun AssetGifImage(assetName: String, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val drawable = remember(assetName) {
            runCatching {
                val source = ImageDecoder.createSource(context.assets, assetName)
                ImageDecoder.decodeDrawable(source)
            }.getOrNull()
        }
        DisposableEffect(drawable) {
            val anim = drawable as? AnimatedImageDrawable
            anim?.start()
            onDispose { anim?.stop() }
        }
        AndroidView(
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription?.let { this.contentDescription = it }
                    setImageDrawable(drawable)
                    (drawable as? AnimatedImageDrawable)?.start()
                }
            },
            update = { view ->
                view.setImageDrawable(drawable)
                (drawable as? AnimatedImageDrawable)?.start()
            },
            modifier = modifier
        )
    } else {
        // Fallback: static decode
        val bmp = remember(assetName) {
            runCatching { context.assets.open(assetName).use { android.graphics.BitmapFactory.decodeStream(it) } }.getOrNull()
        }
        AndroidView(
            factory = { ctx -> ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setImageBitmap(bmp) } },
            update = { it.setImageBitmap(bmp) },
            modifier = modifier
        )
    }
}
