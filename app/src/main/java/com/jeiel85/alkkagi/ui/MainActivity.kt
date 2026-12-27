package com.jeiel85.alkkagi.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.jeiel85.alkkagi.core.Breaks
import com.jeiel85.alkkagi.core.Record
import com.jeiel85.alkkagi.shop.NoAds
import com.jeiel85.alkkagi.shop.PlayAds
import com.jeiel85.alkkagi.shop.PlayShop

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    private lateinit var shop: PlayShop
    private val kept by lazy { getSharedPreferences("play", Context.MODE_PRIVATE) }
    private var resumed = false
    private var focused = false
    private var asked = false
    /** Whether the game is in front: resumed, and its window the one that is touched (not under the notification shade, a system dialog or an ad). */
    private var awake by mutableStateOf(false)
    /** In a build that can be debugged, which screen is up and what the shop and the ads do is also written to the log (tag "alkkagi"), for tools/play.py. */
    private val tell: ((String) -> Unit)? by lazy { if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) { words: String -> Log.d("alkkagi", words); Unit } else null }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        shop = PlayShop(this, kept, tell)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        // (A debug build can be started at the table, for tools/play.py: --ez play true; with every new game beginning with a board of its own: --es from "1;0;5000.3000,…"; without ads, so that none comes between its touches:
        // --ez ads false; or with a full-screen ad due after the very first game, to see one: --ez eager true.)
        val play = tell != null && intent.getBooleanExtra("play", false)
        val match = Match(kept.getString("board", "").orEmpty(), Record(kept.getString("record", "").orEmpty()), if (tell != null) intent.getStringExtra("from").orEmpty() else "") { board, record ->
            kept.edit { putString("board", board); putString("record", record) }
        }
        val ads = if (tell != null && !intent.getBooleanExtra("ads", true)) NoAds else PlayAds(this, { shop.free }, if (tell != null && intent.getBooleanExtra("eager", false)) Breaks(1, 0) else Breaks(), tell)
        val taste = Taste(kept.getBoolean("sound", true), kept.getBoolean("feel", true)) { name, on -> kept.edit { putBoolean(name, on) } }
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        setContent {
            sound.on = taste.sound
            MaterialTheme(darkColorScheme(primary = CREAM, onPrimary = PANEL, surface = PANEL, onSurface = CREAM)) {
                App(match, sound, taste, shop, ads, buy = { shop.buy(this) }, version = version, awake = awake, first = if (play) Screen.Play else Screen.Logo, tell = tell)
            }
        }
    }
    // (Coming back, Play is asked again what is owned: a purchase may have been made, or given back, meanwhile.)
    override fun onResume() { super.onResume(); resumed = true; awake = focused; if (asked) shop.ask(); asked = true }
    override fun onPause() { resumed = false; awake = false; super.onPause() }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); focused = hasFocus; awake = resumed && focused }
    override fun onDestroy() { shop.close(); sound.release(); super.onDestroy() }
}
