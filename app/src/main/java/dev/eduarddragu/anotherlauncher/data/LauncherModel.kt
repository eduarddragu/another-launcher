package dev.eduarddragu.anotherlauncher.data

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.eduarddragu.anotherlauncher.R
import dev.eduarddragu.anotherlauncher.domain.App
import dev.eduarddragu.anotherlauncher.domain.Due
import dev.eduarddragu.anotherlauncher.domain.Frame
import dev.eduarddragu.anotherlauncher.domain.Habit
import dev.eduarddragu.anotherlauncher.domain.Item
import dev.eduarddragu.anotherlauncher.domain.Today
import dev.eduarddragu.anotherlauncher.domain.frame
import dev.eduarddragu.anotherlauncher.domain.glyph
import dev.eduarddragu.anotherlauncher.domain.opened
import dev.eduarddragu.anotherlauncher.domain.opensOn
import dev.eduarddragu.anotherlauncher.domain.regrouped
import dev.eduarddragu.anotherlauncher.domain.sortName
import dev.eduarddragu.anotherlauncher.domain.without
import java.text.Collator
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
  data object Home : Screen

  data object Apps : Screen

  /** "What are you opening it for?" */
  data class Ask(val app: App) : Screen
}

/** An app's icon in one colour, to tint, or the full one when it can't be drawn that way. */
class Icon(val image: ImageBitmap, val tintable: Boolean)

const val HABITS = "dev.eduarddragu.anotherhabittracker"
const val REMINDERS = "dev.eduarddragu.anotherreminderapp"
const val LEDGER = "dev.eduarddragu.anotherledger"

private const val CLOCK = "com.google.android.deskclock"

/** Feeds kept out of sight from the start, installed or not. YouTube is left out: it's also a tool. */
private val FEEDS =
  setOf("com.instagram.android", "com.instagram.barcelona", "com.zhiliaoapp.musically", "com.facebook.katana", "com.reddit.frontpage", "com.twitter.android", "com.snapchat.android")

/** As many tiles as Home fits without scrolling: four rows of four. */
const val MAX_HOME = 16

/** A tile on Home with the apps behind it that are installed right now. */
data class HomeTile(val item: Item, val apps: List<App>)

class LauncherModel(application: Application) : AndroidViewModel(application) {
  private val prefs = application.getSharedPreferences("launcher", Application.MODE_PRIVATE)
  private val launcherApps = application.getSystemService(LauncherApps::class.java)
  private val user = Process.myUserHandle()
  private val icons = ConcurrentHashMap<String, Icon>()

  var screen by mutableStateOf<Screen>(Screen.Home)
  var apps by mutableStateOf(emptyList<App>())
    private set

  /** What's on Home, in order. An uninstalled app keeps its place here, so an update doesn't lose it. */
  var home by mutableStateOf(prefs.getString(KEY_HOME, null)?.lines()?.filter(String::isNotEmpty)?.map(Item::parse).orEmpty())
    private set

  /** Packages kept out of the list, which ask before they open. */
  var hidden by mutableStateOf(prefs.getStringSet(KEY_HIDDEN, null)?.toSet() ?: FEEDS)
    private set

  private val callback =
    object : LauncherApps.Callback() {
      override fun onPackageAdded(packageName: String, user: UserHandle) = reload()

      override fun onPackageRemoved(packageName: String, user: UserHandle) = reload()

      override fun onPackageChanged(packageName: String, user: UserHandle) = reload()

      override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()

      override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload()
    }

  /** Null until the siblings have answered the first time. */
  var today by mutableStateOf<Today?>(null)
    private set

  private var reading: Job? = null

  private val siblings =
    object : ContentObserver(Handler(Looper.getMainLooper())) {
      override fun onChange(selfChange: Boolean) = refreshToday()
    }

  init {
    launcherApps.registerCallback(callback)
    reload()
  }

  override fun onCleared() {
    launcherApps.unregisterCallback(callback)
    getApplication<Application>().contentResolver.unregisterContentObserver(siblings)
  }

  fun refreshToday() {
    reading?.cancel()
    reading = viewModelScope.launch { today = withContext(Dispatchers.IO) { readToday(getApplication()) } }
  }

  /** Again whenever an app comes or goes: a sibling that isn't installed can't be watched. */
  private fun watchSiblings() {
    val resolver = getApplication<Application>().contentResolver
    resolver.unregisterContentObserver(siblings)
    listOf(HABITS_URI, REMINDERS_URI).forEach { uri -> runCatching { resolver.registerContentObserver(uri, false, siblings) }.onFailure { Log.w(TAG, "Can't watch $uri", it) } }
    refreshToday()
  }

  private fun reload() {
    viewModelScope.launch {
      val found = withContext(Dispatchers.IO) {
        icons.clear()
        val byName = compareBy(Collator.getInstance(), ::sortName)
        launcherApps.getActivityList(null, user).filter { it.componentName.packageName != getApplication<Application>().packageName }
          .map { App(it.componentName.flattenToString(), it.componentName.packageName, it.label.toString()) }.sortedWith(byName)
      }
      apps = found
      watchSiblings()
      if (!prefs.contains(KEY_HOME) && found.isNotEmpty()) saveHome(firstHome(found))
    }
  }

  /** The first Home: a few common apps, if they're there, with the mail ones together. */
  private fun firstHome(apps: List<App>): List<Item> {
    val context = getApplication<Application>()
    fun handler(intent: Intent) = intent.resolveActivity(context.packageManager)?.packageName
    fun ids(vararg pkgs: String?) = pkgs.mapNotNull { pkg -> apps.firstOrNull { it.pkg == pkg }?.id }
    val single = ids(
      handler(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
      "com.spotify.music",
      "com.whatsapp",
      "org.telegram.messenger",
      handler(Intent(Intent.ACTION_VIEW, "https://example.com".toUri())),
      "de.traderepublic.app",
      "com.duolingo",
    ).distinct().map { Item(listOf(it)) }
    val mail = ids("com.google.android.gm", "ch.protonmail.android")
    return single + listOf(Item.group("Email", mail)).filter { mail.isNotEmpty() }
  }

  /** Off the main thread. */
  fun icon(app: App): Icon? =
    icons[app.id] ?: runCatching { info(app)?.let(::render) }.onFailure { Log.w(TAG, "No icon for ${app.id}", it) }.getOrNull()?.also { icons[app.id] = it }

  private fun info(app: App): LauncherActivityInfo? = launcherApps.getActivityList(app.pkg, user).firstOrNull { it.componentName.flattenToString() == app.id }

  private fun render(info: LauncherActivityInfo): Icon {
    val icon = info.getIcon(0)
    val mono = if (info.componentName.packageName == CLOCK) getApplication<Application>().getDrawable(R.drawable.ic_clock) else (icon as? AdaptiveIconDrawable)?.monochrome
    val full = Bitmap.createBitmap(DRAW_PX, DRAW_PX, Bitmap.Config.ARGB_8888)
    (mono ?: icon).apply { setBounds(0, 0, DRAW_PX, DRAW_PX) }.draw(Canvas(full))
    val pixels = IntArray(DRAW_PX * DRAW_PX).also { full.getPixels(it, 0, DRAW_PX, 0, 0, DRAW_PX, DRAW_PX) }
    val drawing = if (mono != null) pixels else glyph(pixels, DRAW_PX)
    if (drawing != null) full.setPixels(drawing, 0, DRAW_PX, 0, 0, DRAW_PX, DRAW_PX)
    val from = frame(drawing ?: pixels, DRAW_PX) ?: Frame(0, 0, DRAW_PX)
    val image = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
    Canvas(image).apply {
      val scale = (ICON_PX - 2f * MARGIN_PX) / from.side
      translate(MARGIN_PX.toFloat(), MARGIN_PX.toFloat())
      scale(scale, scale)
      drawBitmap(full, -from.left.toFloat(), -from.top.toFloat(), Paint(Paint.FILTER_BITMAP_FLAG))
    }
    return Icon(image.asImageBitmap(), drawing != null)
  }

  fun app(pkg: String) = apps.firstOrNull { it.pkg == pkg }

  /** Opens an app, or asks why first when it's one of those kept out of sight. */
  fun open(app: App) {
    if (app.pkg in hidden) screen = Screen.Ask(app) else launch(app)
  }

  /** Opens an app that asked, and counts it. */
  fun openAnyway(app: App) {
    val key = KEY_OPENS + app.pkg
    prefs.edit { putString(key, opened(LocalDate.now(), prefs.getString(key, null))) }
    launch(app)
  }

  fun opensToday(app: App) = opensOn(LocalDate.now(), prefs.getString(KEY_OPENS + app.pkg, null))

  private fun launch(app: App) = start { launcherApps.startMainActivity(ComponentName.unflattenFromString(app.id), user, null, null) }

  fun start(intent: Intent) = start { getApplication<Application>().startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

  /** The habit's page, or the habit tracker's home. */
  fun openHabits(habit: Habit? = null) = openSibling(HABITS) { if (habit != null) putExtra("open_habit_id", habit.id) else putExtra("open_home", true) }

  /** Starts the habit's usual session and shows it. */
  fun startHabit(habit: Habit) = ask(HABITS_URI, "start", habit.id.toString()) { openHabits() }

  /** The place's list, or the reminder app. */
  fun openDue(due: Due) = openSibling(REMINDERS) { due.placeId?.let { putExtra("place_id", it) } }

  fun finishDue(due: Due) = ask(REMINDERS_URI, "done", due.id.toString(), Bundle().apply { due.at?.let { putLong("at", it) } })

  private fun openSibling(pkg: String, extras: Intent.() -> Unit) = start(Intent().setClassName(pkg, "$pkg.MainActivity").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP).apply(extras))

  private fun ask(uri: Uri, method: String, arg: String, extras: Bundle? = null, then: () -> Unit = {}) {
    viewModelScope.launch {
      val answer = withContext(Dispatchers.IO) { runCatching { getApplication<Application>().contentResolver.call(uri, method, arg, extras) } }
      start { answer.getOrThrow() }
      if (answer.isSuccess) then()
    }
  }

  fun showInfo(app: App) = start { launcherApps.startAppDetailsActivity(ComponentName.unflattenFromString(app.id), user, null, null) }

  /** Whatever fails to open says so: the home screen itself never crashes over it. */
  private fun start(action: () -> Unit) {
    runCatching(action).onFailure {
      Log.w(TAG, "Couldn't open", it)
      Toast.makeText(getApplication(), "That didn't open.", Toast.LENGTH_SHORT).show()
    }
  }

  fun homeTiles(): List<HomeTile> =
    home.map { item -> HomeTile(item, item.ids.mapNotNull { id -> apps.firstOrNull { it.id == id } }) }.filter { it.apps.isNotEmpty() }.take(MAX_HOME)

  /** Everything Home already shows, inside a group or not. */
  fun idsOnHome(): Set<String> = (homeTiles().flatMap { it.apps } + listOfNotNull(app(REMINDERS), app(HABITS), app(LEDGER))).map { it.id }.toSet()

  /** On Home with a tile of its own. */
  fun onHome(app: App) = Item(listOf(app.id)) in home

  fun toggleHome(app: App) = Item(listOf(app.id)).let { saveHome(if (it in home) home - it else home + it) }

  /** Swaps places with the neighbour you can see, [by] one step. */
  fun move(tile: HomeTile, by: Int) {
    val shown = homeTiles()
    val other = shown.getOrNull(shown.indexOf(tile) + by)?.item ?: return
    saveHome(home.map { if (it == tile.item) other else if (it == other) tile.item else it })
  }

  fun group(tile: HomeTile, name: String, ids: List<String>) = saveHome(home.regrouped(tile.item, Item.group(name, ids)))

  /** Gives every app of a group its own tile back. */
  fun ungroup(tile: HomeTile) = saveHome(home.flatMap { item -> if (item == tile.item) item.ids.map { Item(listOf(it)) } else listOf(item) })

  /** Keeping an app out of sight also takes it off Home. */
  fun toggleHidden(app: App) {
    hidden = if (app.pkg in hidden) hidden - app.pkg else hidden + app.pkg
    prefs.edit { putStringSet(KEY_HIDDEN, hidden) }
    if (app.pkg in hidden) saveHome(home.without { ComponentName.unflattenFromString(it)?.packageName == app.pkg })
  }

  private fun saveHome(items: List<Item>) {
    home = items
    prefs.edit { putString(KEY_HOME, items.joinToString("\n", transform = Item::line)) }
  }

  private companion object {
    const val TAG = "Launcher"
    const val KEY_HOME = "tiles"
    const val KEY_HIDDEN = "hidden"
    const val KEY_OPENS = "opens_"
    const val DRAW_PX = 324
    const val ICON_PX = 132
    const val MARGIN_PX = 7
  }
}
