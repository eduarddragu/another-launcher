package dev.eduarddragu.anotherlauncher

import android.content.res.Configuration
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
    engines.forEach { it.draw() }
  }

  private inner class Plain : Engine() {
    override fun onCreate(surfaceHolder: SurfaceHolder) {
      super.onCreate(surfaceHolder)
      engines += this
    }

    override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = draw()

    override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) = draw()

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
