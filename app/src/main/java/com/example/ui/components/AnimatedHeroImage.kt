package com.example.ui.components

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.widget.ImageView
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R

/**
 * Displays Raisa's animated portrait anchored to the top-center so her forehead jewel,
 * glowing eyes, nose, lips, and sparkling earring are never clipped by center-cropping.
 * Uses hardware-accelerated ImageDecoder + AnimatedImageDrawable (animated WebP on API 28+)
 * with a crisp PNG fallback on API 24-27.
 */
@Composable
fun AnimatedHeroImage(
    modifier: Modifier = Modifier
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        AndroidView(
            factory = { ctx ->
                TopCropAnimatedImageView(ctx).apply {
                    contentDescription = ctx.getString(R.string.cd_humu_portrait)
                    loadHeroAnimation()
                }
            },
            onRelease = { view ->
                (view.drawable as? AnimatedImageDrawable)?.stop()
            },
            modifier = modifier
        )
    } else {
        Image(
            painter = painterResource(id = R.drawable.humu_hero),
            contentDescription = stringResource(R.string.cd_humu_portrait),
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = modifier
        )
    }
}

@RequiresApi(Build.VERSION_CODES.P)
private class TopCropAnimatedImageView(context: Context) : ImageView(context) {

    private val cropMatrix = Matrix()
    private var animatedDrawable: AnimatedImageDrawable? = null

    init {
        scaleType = ScaleType.MATRIX
    }

    fun loadHeroAnimation() {
        runCatching {
            val source = ImageDecoder.createSource(resources, R.raw.raisa_hero)
            val decoded = ImageDecoder.decodeDrawable(source)
            setImageDrawable(decoded)
            if (decoded is AnimatedImageDrawable) {
                animatedDrawable = decoded
                decoded.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                decoded.start()
            }
        }.onFailure {
            setImageResource(R.drawable.humu_hero)
        }
        applyTopCropMatrix()
    }

    override fun setImageDrawable(drawable: Drawable?) {
        super.setImageDrawable(drawable)
        applyTopCropMatrix()
    }

    override fun setFrame(l: Int, t: Int, r: Int, b: Int): Boolean {
        val changed = super.setFrame(l, t, r, b)
        applyTopCropMatrix()
        return changed
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        applyTopCropMatrix()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animatedDrawable?.takeIf { !it.isRunning }?.start()
    }

    override fun onDetachedFromWindow() {
        animatedDrawable?.stop()
        super.onDetachedFromWindow()
    }

    private fun applyTopCropMatrix() {
        val d = drawable ?: return
        val viewW = (width - paddingLeft - paddingRight).toFloat()
        val viewH = (height - paddingTop - paddingBottom).toFloat()
        val dw = d.intrinsicWidth.toFloat()
        val dh = d.intrinsicHeight.toFloat()
        if (viewW <= 0f || viewH <= 0f || dw <= 0f || dh <= 0f) return

        val scale = maxOf(viewW / dw, viewH / dh)
        val dx = (viewW - dw * scale) * 0.5f
        val dy = 0f

        cropMatrix.reset()
        cropMatrix.postScale(scale, scale)
        cropMatrix.postTranslate(dx, dy)
        imageMatrix = cropMatrix
    }
}
