package dev.aegis.browser.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import dev.aegis.browser.R
import dev.aegis.browser.home.HomeBackgroundStore
import dev.aegis.browser.ui.AppLanguage
import dev.aegis.browser.ui.ScreenOrientation
import dev.aegis.browser.ui.ThemeManager
import dev.aegis.browser.ui.ThemeSettings

/**
 * 壁纸中心：当前壁纸预览、内置壁纸、我的相册（含已选相册壁纸）、恢复默认。
 * 与主页设置里的“壁纸”读写同一份 HomeBackgroundStore。
 */
class WallpaperActivity : Activity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    private lateinit var backgroundStore: HomeBackgroundStore
    private var dark = false
    private var surfaceColor = Color.WHITE
    private var spacerColor = 0xFFF2F3F5.toInt()
    private var primaryColor = 0xFF1A73E8.toInt()
    private var dividerColor = 0x12000000

    override fun onCreate(savedInstanceState: Bundle?) {
        val themeSettings = ThemeSettings(this)
        dark = ThemeManager.apply(this, themeSettings, settingsScreen = true)
        super.onCreate(savedInstanceState)
        ScreenOrientation.apply(this)
        setContentView(R.layout.activity_wallpaper)
        ThemeManager.applyStatusBarAppearance(this, dark)
        findViewById<View>(R.id.button_top_back).setOnClickListener { finish() }
        findViewById<TextView>(R.id.topbar_title).setText(R.string.wallpaper)

        backgroundStore = HomeBackgroundStore(this)
        if (dark) {
            surfaceColor = 0xFF1B1E23.toInt()
            spacerColor = 0xFF0E1013.toInt()
            primaryColor = 0xFF8AB4F8.toInt()
            dividerColor = 0x18FFFFFF
        }
        findViewById<View>(R.id.wallpaper_scroll).setBackgroundColor(spacerColor)

        buildUi()
    }

    private fun buildUi() {
        val container = findViewById<LinearLayout>(R.id.wallpaper_container)
        container.removeAllViews()

        container.addView(sectionHeader(getString(R.string.wallpaper_current)))
        container.addView(currentCard())

        container.addView(sectionHeader(getString(R.string.wallpaper_builtin)))
        container.addView(builtinCard())

        container.addView(sectionHeader(getString(R.string.wallpaper_gallery)))
        container.addView(galleryCard())

        container.addView(restoreCard())
    }

    // ---------- 当前壁纸 ----------

    private fun currentCard(): View {
        val card = card(surfaceColor)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        row.addView(previewBox(56, 74))

        val custom = backgroundStore.backgroundUri()
        val title = when {
            custom != null -> getString(R.string.wallpaper_custom)
            backgroundStore.builtinRes() != 0 -> getString(
                R.string.wallpaper_builtin_n,
                BUILTIN_WALLS.indexOf(backgroundStore.builtinRes()) + 1
            )
            else -> getString(R.string.wallpaper_default)
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .also { it.marginStart = dp(14) }
        }
        column.addView(TextView(this).apply {
            text = title
            textSize = 16f
            setTextColor(if (dark) 0xFFF2F4F7.toInt() else 0xFF22262C.toInt())
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        column.addView(TextView(this).apply {
            text = getString(R.string.wallpaper_in_use)
            textSize = 13f
            setTextColor(subtitleColor())
            setPadding(0, dp(3), 0, 0)
        })
        row.addView(column)
        row.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_wallpaper_check)
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
        })
        card.addView(row)
        return card
    }

    /** 圆角缩略图容器：内置壁纸、相册壁纸都能按同一尺寸显示 */
    private fun previewBox(wDp: Int, hDp: Int): View {
        val frame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(wDp), dp(hDp))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(if (dark) 0xFF2A2E34.toInt() else 0xFFF0F1F3.toInt())
            }
            clipToOutline = true
        }
        val bitmap = currentBitmap(dp(wDp), dp(hDp))
        if (bitmap != null) {
            frame.addView(ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                setImageBitmap(bitmap)
            })
        }
        return frame
    }

    // ---------- 内置壁纸 ----------

    private fun builtinCard(): View {
        val card = card(surfaceColor)
        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }
        val width = resources.displayMetrics.widthPixels
        val cellW = (width - dp(32) - dp(28) - dp(24)) / 4
        val cellH = cellW * 4 / 3
        val ids = BUILTIN_WALLS
        var cursor = 0
        while (cursor < ids.size) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).also { if (cursor > 0) it.topMargin = dp(8) }
            }
            val slice = ids.subList(cursor, minOf(cursor + 4, ids.size))
            slice.forEach { resId ->
                row.addView(wallpaperCell(resId, cellW, cellH))
            }
            repeat(4 - slice.size) {
                row.addView(View(this), LinearLayout.LayoutParams(cellW, cellH).also { it.marginEnd = dp(8) })
            }
            grid.addView(row)
            cursor += 4
        }
        card.addView(grid)
        return card
    }

    private fun wallpaperCell(resId: Int, cellW: Int, cellH: Int): View {
        val selected = backgroundStore.backgroundUri() == null && backgroundStore.builtinRes() == resId
        val cell = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(cellW, cellH).also { it.marginEnd = dp(8) }
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(if (dark) 0xFF2A2E34.toInt() else 0xFFF0F1F3.toInt())
                if (selected) setStroke(dp(2), primaryColor)
            }
            clipToOutline = true
            isClickable = true
            setOnClickListener {
                backgroundStore.setBuiltin(resId)
                buildUi()
                Toast.makeText(this@WallpaperActivity, R.string.wallpaper_changed, Toast.LENGTH_SHORT).show()
            }
        }
        cell.addView(ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setImageBitmap(decodeThumb(resId, cellW, cellH))
        })
        if (selected) {
            cell.addView(ImageView(this).apply {
                setImageResource(R.drawable.ic_wallpaper_check)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER)
            })
        }
        return cell
    }

    // ---------- 我的相册 ----------

    private fun galleryCard(): View {
        val card = card(surfaceColor)
        val custom = backgroundStore.backgroundUri()

        if (custom != null) {
            val selected = backgroundStore.builtinRes() == 0
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                setBackgroundResource(rippleRes())
                isClickable = true
                setOnClickListener {
                    backgroundStore.setBackground(custom)
                    buildUi()
                    Toast.makeText(this@WallpaperActivity, R.string.wallpaper_changed, Toast.LENGTH_SHORT).show()
                }
            }
            row.addView(previewBox(56, 74))
            val column = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    .also { it.marginStart = dp(14) }
            }
            column.addView(TextView(this).apply {
                text = getString(R.string.wallpaper_custom)
                textSize = 16f
                setTextColor(if (dark) 0xFFF2F4F7.toInt() else 0xFF22262C.toInt())
            })
            column.addView(TextView(this).apply {
                text = getString(if (selected) R.string.wallpaper_in_use else R.string.wallpaper_tap_to_use)
                textSize = 13f
                setTextColor(subtitleColor())
                setPadding(0, dp(3), 0, 0)
            })
            row.addView(column)
            if (selected) {
                row.addView(ImageView(this).apply {
                    setImageResource(R.drawable.ic_wallpaper_check)
                    layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
                })
            }
            card.addView(row)
            card.addView(divider())
        }

        val pick = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(58)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setBackgroundResource(rippleRes())
            isClickable = true
            setOnClickListener { pickImage() }
        }
        val label = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        label.addView(TextView(this).apply {
            text = getString(R.string.choose_from_gallery)
            textSize = 16f
            setTextColor(primaryColor)
        })
        label.addView(TextView(this).apply {
            text = getString(R.string.wallpaper_gallery_hint)
            textSize = 12f
            setTextColor(subtitleColor())
            setPadding(0, dp(2), 0, 0)
        })
        pick.addView(label)
        pick.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_chevron_right)
            imageTintList = android.content.res.ColorStateList.valueOf(subtitleColor())
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18))
        })
        card.addView(pick)
        return card
    }

    // ---------- 恢复默认 ----------

    private fun restoreCard(): View {
        val card = card(surfaceColor)
        card.addView(TextView(this).apply {
            text = getString(R.string.restore_default_wallpaper)
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(if (dark) 0xFFFF8A80.toInt() else 0xFFD93025.toInt())
            setPadding(dp(16), dp(17), dp(16), dp(17))
            setBackgroundResource(rippleRes())
            isClickable = true
            setOnClickListener { restoreDefault() }
        })
        return card
    }

    // ---------- 通用样式 ----------

    private fun sectionHeader(title: String): View = TextView(this).apply {
        text = title
        textSize = 13f
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        setTextColor(primaryColor)
        setPadding(dp(24), dp(16), dp(24), dp(8))
    }

    private fun card(fill: Int): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            cornerRadius = dp(20).toFloat()
            setColor(fill)
        }
        clipToOutline = true
        elevation = dp(1).toFloat()
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).also {
            it.marginStart = dp(16)
            it.marginEnd = dp(16)
            it.bottomMargin = dp(4)
        }
    }

    private fun divider(): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1)
        ).also {
            it.marginStart = dp(16)
            it.marginEnd = dp(16)
        }
        setBackgroundColor(dividerColor)
    }

    private fun rippleRes(): Int = if (dark) R.drawable.bg_m3_ripple_dark else R.drawable.bg_m3_ripple

    private fun subtitleColor(): Int = if (dark) 0xFF9AA0A6.toInt() else 0xFF5F6368.toInt()

    // ---------- 图片解码 ----------

    /** 当前生效壁纸的缩略图：相册图片优先，其次内置壁纸 */
    private fun currentBitmap(w: Int, h: Int): Bitmap? {
        backgroundStore.backgroundUri()?.let { spec ->
            val bitmap = decodeSpec(spec, w, h)
            if (bitmap != null) return bitmap
        }
        val resId = backgroundStore.builtinRes()
        return if (resId != 0) decodeThumb(resId, w, h) else null
    }

    private fun decodeSpec(spec: String, w: Int, h: Int): Bitmap? = try {
        val uri = Uri.parse(spec)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            while (bounds.outWidth / (sample * 2) >= w && bounds.outHeight / (sample * 2) >= h) sample *= 2
        }
        contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    } catch (_: Exception) {
        null
    }

    private fun decodeThumb(resId: Int, w: Int, h: Int): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(resources, resId, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= w && bounds.outHeight / (sample * 2) >= h) sample *= 2
        BitmapFactory.decodeResource(resources, resId, BitmapFactory.Options().apply { inSampleSize = sample })
    } catch (_: Exception) {
        null
    }

    // ---------- 交互 ----------

    private fun pickImage() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        try {
            startActivityForResult(intent, REQ_PICK)
        } catch (_: Exception) {
            Toast.makeText(this, R.string.wallpaper_changed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun restoreDefault() {
        backgroundStore.setBackground(null)
        buildUi()
        Toast.makeText(this, R.string.wallpaper_reset, Toast.LENGTH_SHORT).show()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            startActivityForResult(
                Intent(this, WallpaperCropActivity::class.java).putExtra(
                    WallpaperCropActivity.EXTRA_URI, uri.toString()
                ),
                REQ_CROP
            )
        }
        if (requestCode == REQ_CROP && resultCode == RESULT_OK) {
            val saved = data?.getStringExtra(WallpaperCropActivity.EXTRA_RESULT_URI) ?: return
            backgroundStore.setBackground(saved)
            buildUi()
            Toast.makeText(this, R.string.wallpaper_changed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val REQ_PICK = 3001
        private const val REQ_CROP = 3002
        private val BUILTIN_WALLS = listOf(
            R.drawable.wall_soft_01,
            R.drawable.wall_soft_02,
            R.drawable.wall_soft_03,
            R.drawable.wall_soft_04,
            R.drawable.wall_soft_05,
            R.drawable.wall_soft_06,
            R.drawable.wall_soft_07,
            R.drawable.wall_soft_08
        )
    }
}
