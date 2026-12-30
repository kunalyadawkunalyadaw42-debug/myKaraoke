package com.dotmelo.music.ui

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.dotmelo.music.R
import com.dotmelo.music.databinding.FragmentMusicBinding
import com.dotmelo.music.music.DotBorderDrawable
import com.dotmelo.music.music.MusicHaptics
import com.dotmelo.music.music.MusicTheme
import com.dotmelo.music.music.MusicThemeManager

/**
 * Pure UI-only DotMelo (DotWave) Home Design screen.
 * Contains ONLY layout, theming, widgets, and visual design —
 * no song library, no network requests, no audio playback.
 */
class MusicFragment : Fragment() {

    enum class UiSection { HOME, SEARCH, LIBRARY, DOWNLOADS, SETTINGS }

    private var _binding: FragmentMusicBinding? = null
    private val binding get() = _binding!!

    private var currentSection = UiSection.HOME
    private var selectedCategoryIndex = 0
    private var selectedChipIndex = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMusicBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        ViewCompat.setOnApplyWindowInsetsListener(binding.musicRoot) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            val d = resources.displayMetrics.density
            v.setPadding(
                (16 * d).toInt(),
                top + (8 * d).toInt(),
                (16 * d).toInt(),
                (112 * d).toInt()
            )
            insets
        }

        // Hide action buttons tied to removed audio/library features
        binding.btnMusicRefresh.visibility = View.GONE
        binding.btnAudioFx.visibility = View.GONE
        binding.btnOpenKaraoke.visibility = View.GONE
        binding.btnRandomMix.visibility = View.GONE
        binding.btnMusicAccount.visibility = View.GONE
        binding.btnMusicSettings.visibility = View.GONE
        binding.btnQuickHistory.visibility = View.GONE
        binding.btnQuickLiked.visibility = View.GONE
        binding.btnLocalMp3.visibility = View.GONE

        binding.btnThemeToggle.setOnClickListener {
            val ctx = requireContext()
            MusicHaptics.tick(it)
            MusicThemeManager.toggleNothingDarkLight(ctx)
            applyTheme()
        }

        binding.btnMusicTopSearch.setOnClickListener {
            showSection(UiSection.SEARCH)
            (activity as? MainActivity)?.findViewById<com.google.android.material.bottomnavigation.BottomNavigationView>(
                R.id.bottomNav
            )?.selectedItemId = R.id.nav_music_search
        }

        binding.musicConsolePlayPause.setOnClickListener { MusicHaptics.tick(it) }
        binding.musicConsolePrev.setOnClickListener { MusicHaptics.tick(it) }
        binding.musicConsoleNext.setOnClickListener { MusicHaptics.tick(it) }

        applyTheme()
        showSection(UiSection.HOME)
    }

    fun showSection(section: UiSection) {
        currentSection = section
        val b = _binding ?: return

        val isHome = section == UiSection.HOME
        val isSearch = section == UiSection.SEARCH
        val isLibrary = section == UiSection.LIBRARY
        val isDownloads = section == UiSection.DOWNLOADS
        val isSettings = section == UiSection.SETTINGS

        b.musicPlatformScroll.visibility = View.GONE
        b.musicSourceRow.visibility = View.GONE
        b.musicSkeletonWrap.visibility = View.GONE
        b.musicRecentSection.visibility = View.GONE
        b.musicHeroWrap.visibility = View.GONE
        b.musicHeroDots.visibility = View.GONE
        b.musicMixStrip.visibility = View.GONE
        b.musicArtistsTitle.visibility = View.GONE
        b.musicArtistsRecycler.visibility = View.GONE
        b.musicVideosTitle.visibility = View.GONE
        b.musicVideosRecycler.visibility = View.GONE
        b.musicCollectionsTitle.visibility = View.GONE
        b.musicCollectionsRecycler.visibility = View.GONE
        b.musicInlineDetailCard.visibility = View.GONE
        b.musicTracksHeader.visibility = View.GONE
        b.musicTracksRecycler.visibility = View.GONE
        b.musicOpenFullListCard.visibility = View.GONE
        b.musicProgress.visibility = View.GONE
        b.musicEndlessProgress.visibility = View.GONE
        b.musicEndlessShelvesWrap.visibility = View.GONE

        b.musicSearchBox.visibility = if (isSearch) View.VISIBLE else View.GONE
        b.musicSearchCatScroll.visibility = View.GONE
        b.musicDiscoverWrap.visibility = if (isSearch) View.VISIBLE else View.GONE

        b.musicCategoryScroll.visibility = if (isHome) View.VISIBLE else View.GONE
        b.musicChipScroll.visibility = if (isHome) View.VISIBLE else View.GONE
        b.musicHomeConsoleCard.visibility = if (isHome) View.VISIBLE else View.GONE
        b.musicQuickDialSection.visibility = if (isHome) View.VISIBLE else View.GONE

        b.musicLibraryContainer.visibility = if (isLibrary) View.VISIBLE else View.GONE
        b.musicDownloadsContainer.visibility = if (isDownloads) View.VISIBLE else View.GONE
        b.musicSettingsContainer.visibility = if (isSettings) View.VISIBLE else View.GONE

        b.musicEmptyText.visibility = if (isHome || isLibrary || isDownloads) View.VISIBLE else View.GONE
        b.musicEmptyText.text = when (section) {
            UiSection.HOME -> "DOTMELO HOME UI SHELL\nNo song library connected."
            UiSection.LIBRARY -> "LIBRARY UI\nEmpty design template — no songs stored."
            UiSection.DOWNLOADS -> "DOWNLOADS UI\nEmpty design template — offline mode."
            else -> ""
        }

        renderSectionContent(MusicThemeManager.current(requireContext()))
    }

    private fun applyTheme() {
        val ctx = requireContext()
        val theme = MusicThemeManager.current(ctx)
        val d = resources.displayMetrics.density
        val b = _binding ?: return

        (activity as? MainActivity)?.applyThemeChrome(theme)
        b.musicScroll.background = MusicThemeManager.screenBackgroundDrawable(theme)

        b.musicHeaderTitle.text = "DOTMELO"
        b.musicHeaderTitle.setTextColor(theme.primaryTextColor)
        b.musicHeaderSub.text = "UI ONLY • DOT-MATRIX DESIGN"
        b.musicHeaderSub.setTextColor(theme.mutedTextColor)

        b.btnThemeToggle.text = if (theme.isLight) "● LIGHT" else "● DARK"
        b.btnThemeToggle.setTextColor(theme.primaryTextColor)
        b.btnThemeToggle.background = MusicThemeManager.pillDrawable(
            theme.elevatedColor,
            theme.strokeColor,
            16f,
            d
        )

        b.btnMusicTopSearch.setColorFilter(theme.primaryTextColor)
        b.btnMusicTopSearch.background = MusicThemeManager.pillDrawable(
            theme.elevatedColor,
            theme.strokeColor,
            18f,
            d
        )

        // Search Box
        b.musicSearchBox.background = MusicThemeManager.pillDrawable(
            theme.surfaceColor,
            theme.strokeColor,
            24f,
            d
        )
        b.musicSearchIcon.setColorFilter(theme.mutedTextColor)
        b.musicSearchInput.setTextColor(theme.primaryTextColor)
        b.musicSearchInput.setHintTextColor(theme.mutedTextColor)

        // Home Console Card (Nothing-OS signature Dot-Matrix widget)
        b.musicHomeConsoleCard.background = DotBorderDrawable(
            fillColor = theme.surfaceColor,
            dotStrokeColor = theme.strokeColor,
            radiusDp = 22f,
            density = d
        )
        b.musicConsoleLed.background = MusicThemeManager.pillDrawable(
            theme.accentColor,
            theme.accentColor,
            4f,
            d
        )
        b.musicConsoleStatus.text = "UI SHELL • DESIGN PREVIEW"
        b.musicConsoleStatus.setTextColor(theme.accentColor)
        b.musicConsoleTrackTitle.text = "DotMelo Home Design"
        b.musicConsoleTrackTitle.setTextColor(theme.primaryTextColor)
        b.musicConsolePrev.setColorFilter(theme.primaryTextColor)
        b.musicConsoleNext.setColorFilter(theme.primaryTextColor)
        b.musicConsolePlayPause.background = MusicThemeManager.ctaDrawable(theme, 20f, d)
        b.musicConsolePlayPause.setColorFilter(MusicThemeManager.ctaTextColor(theme))
        b.musicHomeDotWidget.applyTheme(theme)
        b.musicHomeDotWidget.seedFromTrackKey("dotmelo_home_ui_only")

        // Quick Dial header
        b.musicQuickDialTitle.text = "UI COMPONENTS"
        b.musicQuickDialTitle.setTextColor(theme.mutedTextColor)

        // Empty state label
        b.musicEmptyText.setTextColor(theme.mutedTextColor)

        // Search / Library / Downloads labels
        b.musicRecentSearchTitle.setTextColor(theme.primaryTextColor)
        b.musicTrendingSearchTitle.setTextColor(theme.primaryTextColor)
        b.musicDiscoverTitle.setTextColor(theme.primaryTextColor)
        b.musicClearSearchHistoryBtn.visibility = View.GONE
        b.musicSearchHistorySection.visibility = View.GONE
        b.musicDlStorageTitle.text = "Downloads UI Shell"
        b.musicDlStorageTitle.setTextColor(theme.primaryTextColor)
        b.musicDlStorageSub.text = "0 MB • No media library included"
        b.musicDlStorageSub.setTextColor(theme.mutedTextColor)
        b.musicDlStorageCard.background = MusicThemeManager.cardDrawable(theme, 18f, d)
        b.musicLibraryFilterBox.background = MusicThemeManager.pillDrawable(theme.surfaceColor, theme.strokeColor, 18f, d)
        b.musicLibraryFilterInput.setTextColor(theme.primaryTextColor)
        b.musicLibraryFilterInput.setHintTextColor(theme.mutedTextColor)

        // Settings preview card
        b.musicPlayerPreviewCard.background = MusicThemeManager.cardDrawable(theme, 20f, d, highlighted = true)
        b.musicPreviewTitle.text = "${theme.name} • ${theme.modeBadge}"
        b.musicPreviewTitle.setTextColor(theme.primaryTextColor)
        b.musicPreviewSub.text = "DotMelo Home UI Template (v1.0.0)"
        b.musicPreviewSub.setTextColor(theme.mutedTextColor)
        b.musicPreviewArtBox.background = MusicThemeManager.ctaDrawable(theme, 12f, d)
        b.musicPreviewPlayBadge.background = MusicThemeManager.ctaDrawable(theme, 10f, d)
        b.musicPreviewTitleBar.background = MusicThemeManager.pillDrawable(theme.primaryTextColor, theme.primaryTextColor, 4f, d)
        b.musicPreviewSubBar.background = MusicThemeManager.pillDrawable(theme.mutedTextColor, theme.mutedTextColor, 4f, d)
        b.musicPreviewSeekBar.background = MusicThemeManager.pillDrawable(theme.accentColor, theme.accentColor, 4f, d)
        b.musicSettingsSearchBox.visibility = View.GONE
        b.musicSettingsFilterRow.visibility = View.GONE
        b.musicSettingsCleanList.visibility = View.GONE
        b.musicSettingsQualityTitle.visibility = View.GONE
        b.musicQualityRow.visibility = View.GONE
        b.musicSettingsVideoTitle.visibility = View.GONE
        b.musicVideoQualityRow.visibility = View.GONE
        b.musicSettingsStyleTitle.visibility = View.GONE
        b.musicPlayerStyleRow.visibility = View.GONE
        b.musicSettingsBottomTitle.visibility = View.GONE
        b.musicBottomStyleRow.visibility = View.GONE
        b.musicSettingsSeekTitle.visibility = View.GONE
        b.musicSeekStyleRow.visibility = View.GONE
        b.musicSettingsLyricsTitle.visibility = View.GONE
        b.musicLyricsStyleRow.visibility = View.GONE
        b.musicSettingsIconTitle.visibility = View.GONE
        b.musicAppIconRow.visibility = View.GONE
        b.musicSettingsActions.visibility = View.GONE
        b.musicSettingsThemeTitle.setTextColor(theme.primaryTextColor)
        b.musicSettingsThemeSub.text = "Switch DotMelo home UI appearance"
        b.musicSettingsThemeSub.setTextColor(theme.mutedTextColor)

        renderSectionContent(theme)
    }

    private fun renderSectionContent(theme: MusicTheme) {
        val b = _binding ?: return
        val d = resources.displayMetrics.density

        // Category filter chips
        b.musicCategoryRow.removeAllViews()
        listOf("All", "Design", "Widgets", "Layout").forEachIndexed { idx, label ->
            b.musicCategoryRow.addView(makeChip(label, idx == selectedCategoryIndex, theme, d) {
                selectedCategoryIndex = idx
                renderSectionContent(theme)
            })
        }

        // Secondary mood/style chips
        b.musicChipsRow.removeAllViews()
        listOf("Nothing OS", "Minimal", "Cards", "Grid", "Monospace", "Dark").forEachIndexed { idx, label ->
            b.musicChipsRow.addView(makeChip(label, idx == selectedChipIndex, theme, d) {
                selectedChipIndex = idx
                renderSectionContent(theme)
            })
        }

        // Quick Dial 2x2 UI placeholder tiles (design only, zero songs)
        b.musicQuickDialGrid.removeAllViews()
        val tiles = listOf(
            "Home Layout" to "DotMelo Grid",
            "Theme Engine" to if (theme.isLight) "Light Mono" else "Dark Mono",
            "Dot Matrix" to "Animated UI",
            "Pure Shell" to "No Library"
        )
        for (rowIdx in 0..1) {
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = if (rowIdx == 0) 0 else (8 * d).toInt() }
            }
            for (colIdx in 0..1) {
                val (title, sub) = tiles[rowIdx * 2 + colIdx]
                val card = LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding((14 * d).toInt(), (14 * d).toInt(), (14 * d).toInt(), (14 * d).toInt())
                    background = MusicThemeManager.cardDrawable(theme, 16f, d)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (colIdx == 0) marginEnd = (4 * d).toInt() else marginStart = (4 * d).toInt()
                    }
                    setOnClickListener { MusicHaptics.tick(this) }
                }
                card.addView(TextView(requireContext()).apply {
                    text = title
                    setTextColor(theme.primaryTextColor)
                    textSize = 13f
                    typeface = Typeface.MONOSPACE
                    setTypeface(typeface, Typeface.BOLD)
                })
                card.addView(TextView(requireContext()).apply {
                    text = sub
                    setTextColor(theme.mutedTextColor)
                    textSize = 11f
                    setPadding(0, (3 * d).toInt(), 0, 0)
                })
                row.addView(card)
            }
            b.musicQuickDialGrid.addView(row)
        }

        // Settings Theme Switcher Grid
        b.musicThemeGrid.removeAllViews()
        val presetRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        listOf(
            "nothing_dark" to "Dark Mono",
            "nothing_light" to "Light Mono",
            "apple_music" to "Crimson"
        ).forEach { (id, label) ->
            val active = theme.id == id || (id == "nothing_dark" && !theme.isLight && theme.isNothingMono) ||
                (id == "nothing_light" && theme.isLight && theme.isNothingMono)
            presetRow.addView(makeChip(label, active, theme, d) {
                if (id == "nothing_light" && !theme.isLight) {
                    MusicThemeManager.toggleNothingDarkLight(requireContext())
                } else if (id == "nothing_dark" && theme.isLight) {
                    MusicThemeManager.toggleNothingDarkLight(requireContext())
                } else {
                    MusicThemeManager.setHomeLayout(requireContext(), if (id == "apple_music") "apple_music" else "nothing_os")
                }
                applyTheme()
            })
        }
        b.musicThemeGrid.addView(presetRow)

        // Discover placeholders
        b.musicTrendingSearchChips.removeAllViews()
        listOf("UI Shell", "Nothing OS", "Minimal", "Cards").forEach { label ->
            b.musicTrendingSearchChips.addView(makeChip(label, false, theme, d) {})
        }
        b.musicDiscoverGrid.removeAllViews()
        val note = TextView(requireContext()).apply {
            text = "Search UI Template — No song library connected."
            setTextColor(theme.mutedTextColor)
            textSize = 12f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            setPadding((16 * d).toInt(), (24 * d).toInt(), (16 * d).toInt(), (24 * d).toInt())
            background = MusicThemeManager.cardDrawable(theme, 16f, d)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        b.musicDiscoverGrid.addView(note)
    }

    private fun makeChip(
        label: String,
        selected: Boolean,
        theme: MusicTheme,
        d: Float,
        onClick: () -> Unit
    ): TextView {
        val fill = if (selected) theme.accentColor else ColorUtils.setAlphaComponent(theme.elevatedColor, 235)
        val stroke = if (selected) theme.accentColor else theme.strokeColor
        val textColor = if (selected) MusicThemeManager.ctaTextColor(theme) else theme.primaryTextColor
        return TextView(requireContext()).apply {
            text = label
            textSize = 12f
            typeface = Typeface.MONOSPACE
            if (selected) setTypeface(typeface, Typeface.BOLD)
            setTextColor(textColor)
            background = MusicThemeManager.pillDrawable(fill, stroke, 18f, d)
            setPadding((14 * d).toInt(), (8 * d).toInt(), (14 * d).toInt(), (8 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = (8 * d).toInt() }
            setOnClickListener {
                MusicHaptics.tick(this)
                onClick()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
