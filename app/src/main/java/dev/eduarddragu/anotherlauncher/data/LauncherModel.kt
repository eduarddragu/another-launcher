package dev.eduarddragu.anotherlauncher.data

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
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
import androidx.compose.runtime.mutableIntStateOf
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
import dev.eduarddragu.anotherlauncher.domain.HabitState
import dev.eduarddragu.anotherlauncher.domain.Item
import dev.eduarddragu.anotherlauncher.domain.MAX_ROWS
import dev.eduarddragu.anotherlauncher.domain.Today
import dev.eduarddragu.anotherlauncher.domain.arranged
import dev.eduarddragu.anotherlauncher.domain.cells
import dev.eduarddragu.anotherlauncher.domain.fits
import dev.eduarddragu.anotherlauncher.domain.frame
import dev.eduarddragu.anotherlauncher.domain.glyph
import dev.eduarddragu.anotherlauncher.domain.leavesEdge
import dev.eduarddragu.anotherlauncher.domain.opened
import dev.eduarddragu.anotherlauncher.domain.opensOn
import dev.eduarddragu.anotherlauncher.domain.regrouped
import dev.eduarddragu.anotherlauncher.domain.renewed
import dev.eduarddragu.anotherlauncher.domain.shrink
import dev.eduarddragu.anotherlauncher.domain.sortName
import dev.eduarddragu.anotherlauncher.domain.ungrouped
import dev.eduarddragu.anotherlauncher.domain.without
import dev.eduarddragu.anotherlauncher.domain.withoutShadow
import java.text.Collator
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
  data object Home : Screen

  data object Apps : Screen

  /** "What are you opening it for?" */
  data class Ask(val app: App) : Screen
}

const val HABITS = "dev.eduarddragu.anotherhabittracker"
const val REMINDERS = "dev.eduarddragu.anotherreminderapp"
const val LEDGER = "dev.eduarddragu.anotherledger"

/** Apps whose own icon says nothing in one colour, or something wrong, and what's drawn instead. */
private val DRAWN =
  mapOf(
    "com.google.android.deskclock" to R.drawable.ic_clock,
    "com.google.android.calendar" to R.drawable.ic_calendar,
    "com.android.stk" to R.drawable.ic_sim,
    "com.duolingo" to R.drawable.ic_owl,
    "com.alibaba.aliexpresshd" to R.drawable.ic_bag,
    "it.aruba.pec.mobile" to R.drawable.ic_sealed_mail,
  )

/** Changes its name with its mood, as it does its icon ("Duolingo🚨"): it goes by the app's own. */
private const val MOODY = "com.duolingo"

/** Feeds kept out of sight from the start, installed or not. YouTube is left out: it's also a tool. */
private val FEEDS =
  setOf("com.instagram.android", "com.instagram.barcelona", "com.zhiliaoapp.musically", "com.facebook.katana", "com.reddit.frontpage", "com.twitter.android", "com.snapchat.android")

/** A tile on Home with the apps behind it that are installed right now. */
data class HomeTile(val item: Item, val apps: List<App>)

class LauncherModel(application: Application) : AndroidViewModel(application) {
  private val prefs = application.getSharedPreferences("launcher", Application.MODE_PRIVATE)
  private val launcherApps = application.getSystemService(LauncherApps::class.java)
  private val user = Process.myUserHandle()
  private val icons = ConcurrentHashMap<String, ImageBitmap>()

  var screen by mutableStateOf<Screen>(Screen.Home)

  /** The last reading, so Home comes back from the list with its alarm and events already there. */
  var now = Now(LocalDateTime.now())

  /** Nothing else is in front. Otherwise the screen changes at once: an animation would be seen halfway. */
  var onTop = true

  /** An app is on its way over this one, so what's here stays until it's covered. */
  var opening = false

  /** Goes up with the home button, so what's open over Home closes. */
  var homePressed by mutableIntStateOf(0)
    private set

  fun goHome() {
    screen = Screen.Home
    homePressed++
  }

  var apps by mutableStateOf(emptyList<App>())
    private set

  /** Goes up whenever icons may have changed: an update can bring a new one and leave [apps] the same. */
  var iconsRead by mutableIntStateOf(0)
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
  private var listing: Job? = null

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
    // Two at once could finish in the wrong order, and the older list would stay.
    listing?.cancel()
    listing = viewModelScope.launch {
      icons.clear()
      var found = installed()
      // Home waits for the list, so it can't do without: a phone always has apps, and none means Android couldn't answer.
      while (found.isEmpty()) {
        delay(1_000)
        found = installed()
      }
      apps = found
      iconsRead++
      watchSiblings()
      saveHome(if (prefs.contains(KEY_HOME)) home.renewed(found) else firstHome(found))
    }
  }

  private suspend fun installed(): List<App> = withContext(Dispatchers.IO) {
    runCatching {
      launcherApps.getActivityList(null, user).filter { it.componentName.packageName != getApplication<Application>().packageName }
        .map {
          val pkg = it.componentName.packageName
          App(it.componentName.flattenToString(), pkg, (if (pkg == MOODY) it.applicationInfo.loadLabel(getApplication<Application>().packageManager) else it.label).toString())
        }.sortedWith(compareBy(Collator.getInstance(), ::sortName))
    }.onFailure { Log.w(TAG, "Can't list the apps", it) }.getOrDefault(emptyList())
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

  /** The icon if it has been drawn already. */
  fun drawnIcon(app: App): ImageBitmap? = icons[app.id]

  /** In one colour, to tint. Off the main thread. */
  fun icon(app: App): ImageBitmap? =
    icons[app.id] ?: runCatching { info(app)?.let(::render) }.onFailure { Log.w(TAG, "No icon for ${app.id}", it) }.getOrNull()?.also { icons[app.id] = it }

  private fun info(app: App): LauncherActivityInfo? = launcherApps.getActivityList(app.pkg, user).firstOrNull { it.componentName.flattenToString() == app.id }

  private fun render(info: LauncherActivityInfo): ImageBitmap {
    val icon = info.getIcon(0)
    val layers = icon as? AdaptiveIconDrawable
    val mono = DRAWN[info.componentName.packageName]?.let { getApplication<Application>().getDrawable(it) } ?: layers?.monochrome
    val drawing =
      when {
        mono != null -> withoutShadow(pixels(mono))
        // Without the mask: only the middle two thirds of the layers ever show.
        layers != null -> {
          fun middle(vararg parts: Drawable?) = pixels(*parts, outset = DRAW_PX / 4)
          val foreground = middle(layers.foreground)
          if (leavesEdge(foreground, DRAW_PX)) {
            glyph(middle(layers.background, layers.foreground), DRAW_PX, middle(layers.background))
          } else {
            // A little closer: the faint rim such a picture ends with would count as part of the drawing.
            glyph(pixels(layers.foreground, outset = DRAW_PX * 5 / 16), DRAW_PX)
          }
        }
        else -> glyph(pixels(icon), DRAW_PX)
      } ?: letter(info.label.toString())
    val image = shrink(drawing, DRAW_PX, frame(drawing, DRAW_PX) ?: Frame(0, 0, DRAW_PX), ICON_PX)
    return Bitmap.createBitmap(image, ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888).asImageBitmap()
  }

  private fun pixels(vararg layers: Drawable?, outset: Int = 0) = pixels { canvas ->
    layers.forEach {
      it?.setBounds(-outset, -outset, DRAW_PX + outset, DRAW_PX + outset)
      it?.draw(canvas)
    }
  }

  private fun pixels(draw: (Canvas) -> Unit): IntArray {
    val bitmap = Bitmap.createBitmap(DRAW_PX, DRAW_PX, Bitmap.Config.ARGB_8888)
    draw(Canvas(bitmap))
    return IntArray(DRAW_PX * DRAW_PX).also { bitmap.getPixels(it, 0, DRAW_PX, 0, 0, DRAW_PX, DRAW_PX) }
  }

  /** For an icon that can't be one colour (a photo, a painting): the app's initial, cut out of a disc. */
  private fun letter(label: String) = pixels { canvas ->
    val middle = DRAW_PX / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    canvas.drawCircle(middle, middle, middle, paint)
    paint.apply {
      typeface = getApplication<Application>().resources.getFont(R.font.outfit)
      fontVariationSettings = "'wght' 600"
      textSize = DRAW_PX * 0.62f
      textAlign = Paint.Align.CENTER
      xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }
    val initial = (label.firstOrNull(Char::isLetterOrDigit) ?: '?').uppercase()
    val bounds = Rect().also { paint.getTextBounds(initial, 0, initial.length, it) }
    canvas.drawText(initial, middle, middle - bounds.exactCenterY(), paint)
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

  private fun launch(app: App) = leave { launcherApps.startMainActivity(ComponentName.unflattenFromString(app.id), user, null, null) }

  fun start(intent: Intent) = leave { getApplication<Application>().startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

  /** The habit's page, or the habit tracker's home. */
  fun openHabits(habit: Habit? = null) = openSibling(HABITS) { if (habit != null) putExtra("open_habit_id", habit.id) else putExtra("open_home", true) }

  /** Starts the habit's usual session if it's still to do, and shows the habit tracker. */
  fun goOn(habit: Habit) {
    if (habit.state == HabitState.OPEN) ask(HABITS_URI, "start", habit.id.toString()) { openHabits() } else openHabits()
  }

  /** The place's list, or the reminder app. */
  fun openDue(due: Due?) = openSibling(REMINDERS) { due?.placeId?.let { putExtra("place_id", it) } }

  fun finishDue(due: Due) = ask(REMINDERS_URI, "done", due.id.toString(), Bundle().apply { due.at?.let { putLong("at", it) } })

  /** What's being written in a hurry. Kept until it's saved, so closing the sheet by mistake loses nothing. */
  var draft by mutableStateOf("")

  /** How much of the screen the keyboard took last time, so a sheet can leave room for it before it comes. */
  var keyboardHeight: Int
    get() = prefs.getInt(KEY_KEYBOARD, 0)
    set(value) = prefs.edit { putInt(KEY_KEYBOARD, value) }

  /** Saves [draft] as a reminder with no time or place yet, to sort out later in the reminder app. */
  fun saveDraft() {
    val text = draft.trim()
    if (text.isEmpty()) return
    ask(REMINDERS_URI, "note", text, answers = true) { if (draft.trim() == text) draft = "" }
  }

  /** Takes [draft] to the reminder app's own editor, for a time or a place right away. */
  fun finishDraft() {
    val text = draft.trim()
    if (openSibling(REMINDERS) { if (text.isEmpty()) putExtra("new", "time") else setAction(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, text) }) draft = ""
  }

  private fun openSibling(pkg: String, extras: Intent.() -> Unit) = start(Intent().setClassName(pkg, "$pkg.MainActivity").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP).apply(extras))

  /** [answers]: the sibling confirms it, and silence means it's too old to know [method]. */
  private fun ask(uri: Uri, method: String, arg: String, extras: Bundle? = null, answers: Boolean = false, then: () -> Unit = {}) {
    viewModelScope.launch {
      val answer = withContext(Dispatchers.IO) { runCatching { getApplication<Application>().contentResolver.call(uri, method, arg, extras).also { check(!answers || it != null) } } }
      start { answer.getOrThrow() }
      if (answer.isSuccess) then()
    }
  }

  /** Android itself says it's copied. */
  fun copy(text: String) = start { getApplication<Application>().getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(text, text)) }

  fun showInfo(app: App) = leave { launcherApps.startAppDetailsActivity(ComponentName.unflattenFromString(app.id), user, null, null) }

  private fun leave(action: () -> Unit) = start {
    opening = true
    action()
  }

  /** Whatever fails says so: the home screen itself never crashes over it. Whether it worked. */
  private fun start(action: () -> Unit): Boolean =
    runCatching(action).onFailure {
      Log.w(TAG, "Failed", it)
      Toast.makeText(getApplication(), "That didn't work.", Toast.LENGTH_SHORT).show()
    }.isSuccess

  fun homeTiles(): List<HomeTile> =
    home.map { item -> HomeTile(item, item.ids.mapNotNull { id -> apps.firstOrNull { it.id == id } }) }.filter { it.apps.isNotEmpty() }
      .let { tiles -> tiles.take(tiles.map { it.item }.cells().count { it.row < MAX_ROWS }) }

  /** Everything Home already shows, inside a group or not. */
  fun idsOnHome(): Set<String> = (homeTiles().flatMap { it.apps } + listOfNotNull(app(REMINDERS), app(HABITS), app(LEDGER))).map { it.id }.toSet()

  /** On Home with a tile of its own. */
  fun onHome(app: App) = home.any { it.isJust(app) }

  private fun Item.isJust(app: App) = name == null && ids == listOf(app.id)

  fun toggleHome(app: App) = saveHome(if (onHome(app)) home.filterNot { it.isJust(app) } else home + Item(listOf(app.id)))

  /** Whether Home has room for one more app. */
  fun hasRoom() = (homeTiles().map { it.item } + Item(emptyList())).fits()

  /** Home with the tiles in sight in this [order]. */
  fun arrange(order: List<Item>) = saveHome(home.arranged(order))

  fun group(tile: HomeTile, name: String, ids: List<String>) = saveHome(home.regrouped(tile.item, Item.group(name, ids)))

  /** Gives every app of a group its own tile back. */
  fun ungroup(tile: HomeTile) = saveHome(home.ungrouped(tile.item))

  /** Keeping an app out of sight also takes it off Home. */
  fun toggleHidden(app: App) {
    hidden = if (app.pkg in hidden) hidden - app.pkg else hidden + app.pkg
    prefs.edit { putStringSet(KEY_HIDDEN, hidden) }
    if (app.pkg in hidden) saveHome(home.without { ComponentName.unflattenFromString(it)?.packageName == app.pkg })
  }

  private fun saveHome(items: List<Item>) {
    home = items
    prefs.edit { putString(KEY_HOME, home.joinToString("\n", transform = Item::line)) }
  }

  private companion object {
    const val TAG = "Launcher"
    const val KEY_HOME = "tiles"
    const val KEY_KEYBOARD = "keyboard"
    const val KEY_HIDDEN = "hidden"
    const val KEY_OPENS = "opens_"
    const val DRAW_PX = 288
    const val ICON_PX = 96
  }
}
