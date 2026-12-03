package com.nocta.floating

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.lsposed.hiddenapibypass.HiddenApiBypass

/**
 * Membuka aplikasi dalam jendela mengambang memakai "Windowing Mode ID" yang diisi pengguna (Setelan).
 * ID tiap OEM berbeda (AOSP 5, Xiaomi 12, Vivo/Oppo/Realme/OnePlus 100, Nothing 102).
 */
object AppLauncher {
    data class AppItem(val label: String, val pkg: String)
    data class Status(val feature: Boolean, val devFlag: Boolean, val forceResizable: Boolean) {
        val ready: Boolean get() = feature || devFlag
    }

    private var cache: List<AppItem>? = null
    private val icons = HashMap<String, Drawable?>()

    fun windowMode(): Int = Fx.getI("winMode", 5)

    fun apps(ctx: Context): List<AppItem> {
        cache?.let { return it }
        val pm = ctx.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = pm.queryIntentActivities(i, 0)
            .map { AppItem(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .filter { it.pkg != ctx.packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
        cache = list
        return list
    }

    fun status(ctx: Context): Status {
        val feature = ctx.packageManager.hasSystemFeature("android.software.freeform_window_management")
        fun flag(k: String) = try { Settings.Global.getInt(ctx.contentResolver, k, 0) == 1 } catch (_: Exception) { false }
        return Status(feature, flag("enable_freeform_support"), flag("force_resizable_activities"))
    }

    private fun rootLaunch(comp: ComponentName?, mode: Int): Boolean {
        if (comp == null) return false
        return try {
            Runtime.getRuntime().exec(arrayOf("su", "-c", "am start --windowingMode $mode -n ${comp.flattenToShortString()}"))
            true
        } catch (_: Exception) { false }
    }

    fun launch(ctx: Context, pkg: String): Boolean {
        val mode = windowMode()
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        if (Fx.getB("useRoot", false)) return rootLaunch(intent.component, mode)

        val dm = ctx.resources.displayMetrics
        val w = (dm.widthPixels * 0.92f).toInt()
        val h = (dm.heightPixels * 0.5f).toInt()
        val l = (dm.widthPixels - w) / 2
        val t = (dm.heightPixels * 0.06f).toInt()
        val opts = ActivityOptions.makeBasic().setLaunchBounds(Rect(l, t, l + w, t + h))

        var applied = false
        try {
            HiddenApiBypass.invoke(ActivityOptions::class.java, opts, "setLaunchWindowingMode", mode)
            applied = true
        } catch (_: Throwable) {}
        if (!applied) {
            try {
                ActivityOptions::class.java.getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
                    .invoke(opts, mode)
            } catch (_: Throwable) {}
        }
        return try { ctx.startActivity(intent, opts.toBundle()); true } catch (_: Exception) { false }
    }

    private fun icon(ctx: Context, pkg: String): Drawable? =
        icons.getOrPut(pkg) { try { ctx.packageManager.getApplicationIcon(pkg) } catch (_: Exception) { null } }

    /** Grid ikon aplikasi (ikon asli + nama). */
    fun buildGrid(ctx: Context, cols: Int, onLaunched: () -> Unit): GridView {
        val items = apps(ctx)
        val gv = GridView(ctx).apply {
            numColumns = cols
            verticalSpacing = Fx.dp(4)
            isVerticalScrollBarEnabled = false
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            selector = ColorDrawable(0)
        }
        gv.adapter = object : BaseAdapter() {
            override fun getCount() = items.size
            override fun getItem(position: Int): Any = items[position]
            override fun getItemId(position: Int): Long = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val cell = (convertView as? LinearLayout) ?: LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(Fx.dp(2), Fx.dp(8), Fx.dp(2), Fx.dp(6))
                    addView(ImageView(ctx).apply { layoutParams = LinearLayout.LayoutParams(Fx.dp(44), Fx.dp(44)) })
                    addView(TextView(ctx).apply {
                        textSize = 11f; setTextColor(Fx.TEXT); gravity = Gravity.CENTER
                        maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                        setPadding(Fx.dp(2), Fx.dp(4), Fx.dp(2), 0)
                    })
                }
                val a = items[position]
                (cell.getChildAt(0) as ImageView).setImageDrawable(icon(ctx, a.pkg))
                (cell.getChildAt(1) as TextView).text = a.label
                return cell
            }
        }
        gv.setOnItemClickListener { _, _, i, _ ->
            if (launch(ctx, items[i].pkg)) onLaunched()
            else Toast.makeText(ctx, "Gagal membuka aplikasi", Toast.LENGTH_SHORT).show()
        }
        return gv
    }
}
