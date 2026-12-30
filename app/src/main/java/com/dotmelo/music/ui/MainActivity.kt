package com.dotmelo.music.ui

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.dotmelo.music.R
import com.dotmelo.music.databinding.ActivityMainBinding
import com.dotmelo.music.music.MusicTheme
import com.dotmelo.music.music.MusicThemeManager

/**
 * Pure UI-only host for the DotMelo (DotWave) Home Design.
 * Zero song library, zero network, zero playback backend.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.modeSwitchEdgeBtn.visibility = View.GONE
        binding.miniPlayerCard.visibility = View.GONE

        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomNav) { v, insets ->
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            val lp = v.layoutParams as? android.view.ViewGroup.MarginLayoutParams
            if (lp != null) {
                lp.bottomMargin = navBottom + (6 * resources.displayMetrics.density).toInt()
                v.layoutParams = lp
            }
            insets
        }

        val fragment = (supportFragmentManager.findFragmentById(R.id.fragmentContainer) as? MusicFragment)
            ?: MusicFragment().also {
                supportFragmentManager.beginTransaction()
                    .replace(R.id.fragmentContainer, it)
                    .commitNow()
            }

        binding.bottomNav.setOnItemSelectedListener { item ->
            val section = when (item.itemId) {
                R.id.nav_music_discover -> MusicFragment.UiSection.HOME
                R.id.nav_music_search -> MusicFragment.UiSection.SEARCH
                R.id.nav_music_library -> MusicFragment.UiSection.LIBRARY
                R.id.nav_music_downloads -> MusicFragment.UiSection.DOWNLOADS
                R.id.nav_music_settings -> MusicFragment.UiSection.SETTINGS
                else -> MusicFragment.UiSection.HOME
            }
            fragment.showSection(section)
            true
        }

        applyThemeChrome(MusicThemeManager.current(this))
    }

    fun applyThemeChrome(theme: MusicTheme) {
        val density = resources.displayMetrics.density
        binding.main.background = MusicThemeManager.screenBackgroundDrawable(theme)

        val navFill = theme.surfaceColor
        val navStroke = theme.strokeColor
        binding.bottomNav.background = MusicThemeManager.pillDrawable(navFill, navStroke, 28f, density)

        val states = arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf(-android.R.attr.state_checked)
        )
        val colors = intArrayOf(theme.accentColor, theme.mutedTextColor)
        val tintList = ColorStateList(states, colors)
        binding.bottomNav.itemIconTintList = tintList
        binding.bottomNav.itemTextColor = tintList

        window.statusBarColor = theme.bgTopColor
        window.navigationBarColor = theme.bgBottomColor
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = theme.isLight
        controller.isAppearanceLightNavigationBars = theme.isLight
    }
}
