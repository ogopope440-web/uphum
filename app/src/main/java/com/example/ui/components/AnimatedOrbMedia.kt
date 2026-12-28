package com.example.ui.components

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.widget.ImageView
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R

/**
 * Renders the user's premium spinning cyan-and-gold animated energy orb (R.raw.raisa_orb)
 * with hardware-accelerated ImageDecoder + AnimatedImageDrawable on API 28+ and a crisp
 * static PNG fallback on API 24-27.
 */
@Composable
fun AnimatedOrbMedia(
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        AndroidView(
            factory = { ctx ->
                LoopingOrbImageView(ctx).apply {
                    this.contentDescription = contentDescription
                    loadOrbAnimation()
                }
            },
            onRelease = { view ->
                (view.drawable as? AnimatedImageDrawable)?.stop()
            },
            modifier = modifier
        )
    } else {
        Image(
            painter = painterResource(id = R.drawable.raisa_orb_static),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

@RequiresApi(Build.VERSION_CODES.P)
private class LoopingOrbImageView(context: Context) : ImageView(context) {

    private var animatedDrawable: AnimatedImageDrawable? = null

    init {
        scaleType = ScaleType.CENTER_CROP
    }

    fun loadOrbAnimation() {
        runCatching {
            val source = ImageDecoder.createSource(resources, R.raw.raisa_orb)
            val decoded = ImageDecoder.decodeDrawable(source)
            setImageDrawable(decoded)
            if (decoded is AnimatedImageDrawable) {
                animatedDrawable = decoded
                decoded.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                decoded.start()
            }
        }.onFailure {
            setImageResource(R.drawable.raisa_orb_static)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animatedDrawable?.takeIf { !it.isRunning }?.start()
    }

    override fun onDetachedFromWindow() {
        animatedDrawable?.stop()
        super.onDetachedFromWindow()
    }
}
