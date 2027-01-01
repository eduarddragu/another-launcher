package dev.eduarddragu.anotherlauncher

import android.app.WallpaperColors
import android.content.res.Configuration
import android.graphics.Color
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

/**
 * Home's own background, as a wallpaper. During the swipe home Android shows the wallpaper and only then this launcher:
 * with a picture there, it flashes by every time.
 */
class PlainWallpaper : WallpaperService() {
  private val engines = mutableSetOf<Plain>()

  override fun onCreateEngine(): Engine = Plain()

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    engines.forEach {
      it.draw()
      it.notifyColorsChanged()
    }
  }

  private inner class Plain : Engine() {
    override fun onCreate(surfaceHolder: SurfaceHolder) {
      super.onCreate(surfaceHolder)
      engines += this
    }

    override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = draw()

    override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) = draw()

    /** Without it Android takes the background for a dark one, and writes the clock and the status bar on it in white. */
    override fun onComputeColors(): WallpaperColors {
      val color = Color.valueOf(getColor(R.color.window_background))
      return WallpaperColors(color, null, null, if (color.luminance() > 0.5f) WallpaperColors.HINT_SUPPORTS_DARK_TEXT else WallpaperColors.HINT_SUPPORTS_DARK_THEME)
    }

    override fun onDestroy() {
      engines -= this
      super.onDestroy()
    }

    fun draw() {
      if (!surfaceHolder.surface.isValid) return
      val canvas = surfaceHolder.lockCanvas() ?: return
      canvas.drawColor(getColor(R.color.window_background))
      surfaceHolder.unlockCanvasAndPost(canvas)
    }
  }
}
