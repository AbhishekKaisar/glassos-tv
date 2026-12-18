package io.github.abhishekkaisar.glassos

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import java.util.concurrent.Executors

/** Device admin with force-lock only: lets Glass put the TV to sleep (`DevicePolicyManager.lockNow`). */
class AdminReceiver : DeviceAdminReceiver()

/**
 * Notification access, used for two things only: reading the active media sessions (Now Playing) and switching
 * Do Not Disturb. Glass reads no notifications. Enabled in setup or over ADB (see README.md).
 */
class MediaListener : NotificationListenerService() {
    override fun onListenerConnected() { instance = this }
    override fun onListenerDisconnected() { if (instance === this) instance = null }
    override fun onDestroy() { if (instance === this) instance = null; super.onDestroy() }

    companion object {
        @Volatile var instance: MediaListener? = null
        fun component(ctx: Context) = ComponentName(ctx, MediaListener::class.java)
    }
}

/** Fires the sleep timer. */
class SleepReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        WLog.init(context)
        WLog.i("sleep timer fired")
        SleepTimer.clear(context)
        Power.sleep(context)
    }
}

/** What Control Center does to the TV itself. */
object Power {
    fun admin(ctx: Context) = ComponentName(ctx, AdminReceiver::class.java)

    fun removeAdmin(ctx: Context) {
        try { (ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager).removeActiveAdmin(admin(ctx)) } catch (e: Throwable) { }
    }

    /**
     * False on TVs with no device admin at all (the Nvidia Shield declares no android.software.device_admin): there
     * `dpm set-active-admin` prints Success and changes nothing, so the grant and Sleep are not offered.
     */
    fun supported(ctx: Context): Boolean = try {
        ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_DEVICE_ADMIN)
    } catch (e: Throwable) { true }

    fun adminActive(ctx: Context): Boolean = try {
        (ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager).isAdminActive(admin(ctx))
    } catch (e: Throwable) { false }

    /** Puts the TV to sleep with the device admin; without it, opens Amazon's quick settings on Fire TV, which has Sleep. */
    fun sleep(ctx: Context): Boolean {
        if (adminActive(ctx)) try {
            (ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager).lockNow()
            WLog.i("lockNow")
            return true
        } catch (e: Throwable) { WLog.i("lockNow failed: $e") }
        if (Platform.isFireTv(ctx)) try {
            ctx.startActivity(Intent(FireIntents.HUD).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Throwable) { }
        else android.widget.Toast.makeText(ctx, "Sleep needs the device admin permission (Settings > Permissions)", android.widget.Toast.LENGTH_LONG).show()
        return false
    }
}

/** Glass's own sleep timer: an exact alarm that calls [Power.sleep]. The end time is kept in prefs. */
object SleepTimer {
    private fun pi(ctx: Context) = PendingIntent.getBroadcast(ctx, 41, Intent(ctx, SleepReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT)
    private fun sp(ctx: Context) = ctx.getSharedPreferences("glass", Context.MODE_PRIVATE)

    /** Wall clock end time, or 0 when no timer runs. A timer set before the TV last restarted lost its alarm. */
    fun endsAt(ctx: Context): Long {
        val t = sp(ctx).getLong("sleepAt", 0L)
        return if (t > System.currentTimeMillis() && !fromEarlierBoot(ctx)) t else 0L
    }

    /** Android's boot count (Android 7 and later), or -1. */
    private fun bootCount(ctx: Context): Int = if (Build.VERSION.SDK_INT >= 24) try {
        android.provider.Settings.Global.getInt(ctx.contentResolver, android.provider.Settings.Global.BOOT_COUNT, -1)
    } catch (e: Throwable) { -1 } else -1

    /**
     * True when the saved timer was set in an earlier boot: a restart drops the alarm, not the saved end time. Without a
     * boot count (Fire OS 5), uptime restarts at boot, so a timer set at a later uptime than now is from before.
     */
    private fun fromEarlierBoot(ctx: Context): Boolean {
        val sp = sp(ctx)
        val boot = bootCount(ctx)
        val setIn = sp.getInt("sleepBoot", -1)
        if (boot >= 0 && setIn >= 0) return boot != setIn
        return sp.getLong("sleepUptime", 0L) > android.os.SystemClock.elapsedRealtime()
    }

    fun start(ctx: Context, ms: Long) {
        val end = System.currentTimeMillis() + ms
        sp(ctx).edit().putLong("sleepAt", end).putInt("sleepBoot", bootCount(ctx))
            .putLong("sleepUptime", android.os.SystemClock.elapsedRealtime()).apply()
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pi(ctx))
        else am.setExact(AlarmManager.RTC_WAKEUP, end, pi(ctx))
        WLog.i("sleep timer set for ${ms / 1000} s")
    }

    fun cancel(ctx: Context) {
        (ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi(ctx))
        clear(ctx)
    }

    fun clear(ctx: Context) { sp(ctx).edit().remove("sleepAt").apply() }

    /** "24:59" style countdown, or null when no timer runs. */
    fun remaining(ctx: Context): String? {
        val end = endsAt(ctx)
        if (end == 0L) return null
        val s = ((end - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
        return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
    }
}

/** Fire OS 7 screens Control Center opens (all checked with `cmd package resolve-activity` on the TV). */
object FireIntents {
    const val SETTINGS_PKG = "com.amazon.tv.settings.v2"
    const val HUD = "com.amazon.device.settings.action.SHOW_HUD"

    /** The stand-alone Settings grid. android.settings.SETTINGS instead opens the Settings tab inside Amazon's home. */
    fun settings() = Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.LEANBACK_SETTINGS")
        .setClassName(HomeWatcher.AMAZON, "com.amazon.tv.launcher.ui.MainSettingsActivity")

    fun wifi() = Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)
    fun audio() = Intent("com.amazon.device.settings.action.AUDIO")
    fun controllers() = Intent("android.settings.CONTROLLERS_SETTINGS")
    fun accessibility() = Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
    fun parental() = Intent("com.amazon.settings.PARENTAL_SETTINGS")
    fun profiles() = Intent("com.amazon.tv.action.LAUNCH_PROFILE_PICKER").setPackage("com.amazon.ftv.profilepicker")
}

/** Network state for the Wi-Fi button and the VPN tab. */
object Net {
    private fun cm(ctx: Context) = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private fun anyTransport(ctx: Context, t: Int): Boolean = try {
        cm(ctx).allNetworks.any { cm(ctx).getNetworkCapabilities(it)?.hasTransport(t) == true }
    } catch (e: Throwable) { false }

    fun vpnActive(ctx: Context) = anyTransport(ctx, NetworkCapabilities.TRANSPORT_VPN)

    /** The Wi-Fi network's name, "Ethernet", or "Not connected". */
    fun networkName(ctx: Context): String {
        try {
            val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val ssid = wm.connectionInfo?.ssid?.trim('"')
            if (wm.isWifiEnabled && !ssid.isNullOrBlank() && ssid != "<unknown ssid>" && ssid != "0x") return ssid
        } catch (e: Throwable) { }
        if (anyTransport(ctx, NetworkCapabilities.TRANSPORT_ETHERNET)) return "Ethernet"
        return if (anyTransport(ctx, NetworkCapabilities.TRANSPORT_WIFI)) "Wi-Fi" else "Not connected"
    }
}

/**
 * What the home and Control Center show about the system, read off the main thread. Each read is a call into the
 * system, and a busy TV can take seconds to answer one (the Wi-Fi name took over 5 s right after boot): on the main
 * thread that froze the remote until Android reported GlassOS not responding. The UI shows the last answer and
 * updates when [refresh] brings a new one.
 */
object Status {
    /** The network's name for the Wi-Fi button: see [Net.networkName]. */
    @Volatile var network = "Wi-Fi"
        private set
    @Volatile var vpn = false
        private set
    /** A session Now Playing shows (playing, buffering or paused with a title). */
    @Volatile var hasSession = false
        private set
    /** That session is playing or buffering. */
    @Volatile var playing = false
        private set

    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    /** Main thread only, like [refresh]. */
    private val waiting = ArrayList<() -> Unit>()
    private var reading = false

    /**
     * Reads everything again off the main thread; [then] runs on the main thread once it is done. Calls while a read
     * is under way wait for that one, so a stalled system cannot pile reads up. Main thread only.
     */
    fun refresh(ctx: Context, then: (() -> Unit)? = null) {
        if (then != null) waiting.add(then)
        if (reading) return
        reading = true
        val app = ctx.applicationContext
        worker.execute {
            network = Net.networkName(app)
            vpn = Net.vpnActive(app)
            val now = NowPlaying.current(app)
            hasSession = now != null
            playing = now?.playing == true
            main.post {
                reading = false
                val done = ArrayList(waiting)
                waiting.clear()
                done.forEach { it() }
            }
        }
    }
}

/** Do Not Disturb through notification access (or notification policy access, if that was granted instead). */
object Dnd {
    private fun nm(ctx: Context) = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun isOn(ctx: Context): Boolean = Build.VERSION.SDK_INT >= 23 &&
        nm(ctx).currentInterruptionFilter.let { it != NotificationManager.INTERRUPTION_FILTER_ALL && it != NotificationManager.INTERRUPTION_FILTER_UNKNOWN }

    fun canSet(ctx: Context): Boolean = MediaListener.instance != null ||
        (Build.VERSION.SDK_INT >= 23 && nm(ctx).isNotificationPolicyAccessGranted)

    /** Turns DND on (priority only) or off. Returns false when Glass may not change it. */
    fun set(ctx: Context, on: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < 23) return false
        val l = MediaListener.instance
        if (l != null) {
            l.requestInterruptionFilter(if (on) NotificationListenerService.INTERRUPTION_FILTER_PRIORITY else NotificationListenerService.INTERRUPTION_FILTER_ALL)
            return true
        }
        if (nm(ctx).isNotificationPolicyAccessGranted) {
            nm(ctx).setInterruptionFilter(if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL)
            return true
        }
        return false
    }
}

/** The media session Control Center shows: playing, buffering or paused with a title. */
class NowPlaying(val controller: MediaController, val title: String, val subtitle: String, val art: Bitmap?, val playing: Boolean) {
    val pkg: String get() = controller.packageName

    companion object {
        fun sessions(ctx: Context): List<MediaController> = try {
            (ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager).getActiveSessions(MediaListener.component(ctx))
        } catch (e: Throwable) { emptyList() }

        /** The session that is playing, else the first paused one: a paused app listed first must not hide one playing. */
        fun current(ctx: Context): NowPlaying? {
            val all = sessions(ctx).mapNotNull { of(it) }
            return all.firstOrNull { it.playing } ?: all.firstOrNull()
        }

        /** [c] when it is playing, buffering or paused with a title, else null. */
        private fun of(c: MediaController): NowPlaying? {
            val st = c.playbackState?.state ?: return null
            val md = c.metadata ?: return null
            val title = md.getString(MediaMetadata.METADATA_KEY_TITLE) ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: return null
            val playing = st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING
            if (!playing && st != PlaybackState.STATE_PAUSED) return null
            val sub = md.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
                ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
            val art = md.getBitmap(MediaMetadata.METADATA_KEY_ART) ?: md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            return NowPlaying(c, title, sub, art, playing)
        }
    }
}

/**
 * The TV's HDMI and other passthrough inputs (Fire TV Edition TVs, the Fire TV Cube, Android TVs with inputs), for
 * Control Center and the app grid ([AppRepo.load] adds each as a tile). Each one opens in the TV's own player.
 */
object TvInputs {
    class Input(val id: String, val label: String, val intent: Intent)

    /** Debug builds: `--ez demoInputs true` lists made-up inputs, for emulators and sticks, which have none. */
    @Volatile var demo = false

    /** Every passthrough input the TV's player can open, by the name the user gave it. Empty on sticks and boxes. */
    fun list(ctx: Context): List<Input> = if (demo) demoList(ctx) else try {
        val tim = ctx.getSystemService(Context.TV_INPUT_SERVICE) as? android.media.tv.TvInputManager
        tim?.tvInputList.orEmpty()
            .filter { it.isPassthroughInput && !(Build.VERSION.SDK_INT >= 24 && it.isHidden(ctx)) }
            .mapNotNull { info ->
                val i = Intent(Intent.ACTION_VIEW, android.media.tv.TvContract.buildChannelUriForPassthroughInput(info.id))
                if (i.resolveActivity(ctx.packageManager) == null) return@mapNotNull null
                val custom = if (Build.VERSION.SDK_INT >= 24) info.loadCustomLabel(ctx)?.toString() else null
                Input(info.id, custom?.takeIf { it.isNotBlank() } ?: info.loadLabel(ctx).toString(), i)
            }
    } catch (e: Throwable) { emptyList() }

    /** Opens Settings in place of a player. */
    private fun demoList(ctx: Context): List<Input> = listOf("HDMI 1", "PS5", "Xbox Series X", "Switch", "Apple TV", "Steam Deck").mapIndexed { n, label ->
        Input("demo/.HdmiInputService/HW${n + 1}", label, Platform.settingsIntent(ctx))
    }
}
