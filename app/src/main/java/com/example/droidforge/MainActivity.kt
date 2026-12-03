package com.example.droidforge

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var pages: List<View>
    private lateinit var tabs: List<LinearLayout>
    private lateinit var icons: List<ImageView>
    private lateinit var labels: List<TextView>
    private lateinit var tabsRow: LinearLayout
    private lateinit var indicator: View
    private lateinit var projectAdapter: ProjectAdapter
    private lateinit var historyAdapter: HistoryAdapter
    private var selected = -1

    private val zipPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runImport("ZIP") { ProjectImporter.importZip(this, uri) }
    }

    private val htmlPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runImport("HTML") { ProjectImporter.importHtml(this, uri) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        pages = listOf(R.id.page_home, R.id.page_projects, R.id.page_history, R.id.page_settings)
            .map { findViewById(it) }
        tabs = listOf(R.id.tab_home, R.id.tab_projects, R.id.tab_history, R.id.tab_settings)
            .map { findViewById(it) }
        icons = listOf(R.id.icon_home, R.id.icon_projects, R.id.icon_history, R.id.icon_settings)
            .map { findViewById(it) }
        labels = listOf(R.id.label_home, R.id.label_projects, R.id.label_history, R.id.label_settings)
            .map { findViewById(it) }
        tabsRow = findViewById(R.id.tabsRow)
        indicator = findViewById(R.id.navIndicator)

        indicator.background = GradientDrawable().apply {
            cornerRadius = resources.displayMetrics.density * 28
            setColor(MaterialColors.getColor(this@MainActivity,
                com.google.android.material.R.attr.colorSecondaryContainer, Color.LTGRAY))
        }

        tabs.forEachIndexed { index, tab ->
            tab.setOnClickListener {
                if (index != selected) {
                    tab.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    select(index)
                }
            }
        }

        projectAdapter = ProjectAdapter(onOpen = ::openProject, onDelete = ::confirmDelete)
        historyAdapter = HistoryAdapter()
        findViewById<RecyclerView>(R.id.recyclerProjects).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = projectAdapter
        }
        findViewById<RecyclerView>(R.id.recyclerHistory).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = historyAdapter
        }

        findViewById<View>(R.id.btnNewProject).setOnClickListener { showAddSheet() }
        findViewById<View>(R.id.quickZip).setOnClickListener { openZip() }
        findViewById<View>(R.id.quickHtml).setOnClickListener { openHtml() }
        findViewById<View>(R.id.quickUrl).setOnClickListener { showUrlDialog() }
        findViewById<View>(R.id.lastProjectCard).setOnClickListener {
            ProjectStore.list().firstOrNull()?.let { openProject(it) }
        }
        findViewById<View>(R.id.fabAdd).setOnClickListener { showAddSheet() }

        select(0, animate = false)
    }

    override fun onResume() {
        super.onResume()
        refreshLists()
    }

    private fun select(index: Int, animate: Boolean = true) {
        val hadSelection = selected >= 0
        selected = index

        val onActive = MaterialColors.getColor(this,
            com.google.android.material.R.attr.colorOnSecondaryContainer, Color.BLACK)
        val onInactive = MaterialColors.getColor(this,
            com.google.android.material.R.attr.colorOnSurfaceVariant, Color.GRAY)

        tabs.forEachIndexed { i, tab ->
            val active = i == index
            (tab.layoutParams as LinearLayout.LayoutParams).weight = if (active) 1.9f else 1f
            labels[i].visibility = if (active) View.VISIBLE else View.GONE
            icons[i].imageTintList = ColorStateList.valueOf(if (active) onActive else onInactive)
        }
        tabsRow.requestLayout()

        pages.forEachIndexed { i, page ->
            if (i == index) {
                page.alpha = 0f
                page.visibility = View.VISIBLE
                page.animate().alpha(1f).setDuration(220).start()
            } else {
                page.visibility = View.GONE
            }
        }

        tabsRow.post { moveIndicator(index, animate && hadSelection) }
    }

    private fun moveIndicator(index: Int, animate: Boolean) {
        val target = tabs[index]
        val lp = indicator.layoutParams as FrameLayout.LayoutParams
        lp.width = target.width
        indicator.layoutParams = lp
        val x = target.left.toFloat()
        if (animate) {
            indicator.animate().translationX(x).setDuration(320)
                .setInterpolator(OvershootInterpolator(0.6f)).start()
        } else {
            indicator.translationX = x
        }
    }

    /** Обновляет главный экран, список проектов и историю из хранилища. */
    private fun refreshLists() {
        val projects = ProjectStore.list()
        val history = ProjectStore.history()

        projectAdapter.submit(projects)
        historyAdapter.submit(history)

        findViewById<View>(R.id.emptyProjects).visibility = if (projects.isEmpty()) View.VISIBLE else View.GONE
        findViewById<View>(R.id.emptyHistory).visibility = if (history.isEmpty()) View.VISIBLE else View.GONE

        findViewById<TextView>(R.id.statProjects).text = projects.size.toString()
        findViewById<TextView>(R.id.statBuilds).text = history.count { it.success }.toString()

        val last = projects.firstOrNull()
        findViewById<TextView>(R.id.lastProjectTitle).text = last?.name ?: getString(R.string.no_projects)
        findViewById<TextView>(R.id.lastProjectHint).text =
            if (last == null) getString(R.string.no_projects_hint)
            else "${last.type.title} · ${Fmt.date(last.updatedAt)}"
    }

    private fun showAddSheet() {
        val dialog = BottomSheetDialog(this)
        val sheet = layoutInflater.inflate(R.layout.bottom_sheet_add, null)
        dialog.setContentView(sheet)
        sheet.findViewById<View>(R.id.optZip).setOnClickListener { dialog.dismiss(); openZip() }
        sheet.findViewById<View>(R.id.optHtml).setOnClickListener { dialog.dismiss(); openHtml() }
        sheet.findViewById<View>(R.id.optUrl).setOnClickListener { dialog.dismiss(); showUrlDialog() }
        sheet.findViewById<View>(R.id.optOpen).setOnClickListener {
            dialog.dismiss()
            select(1)
        }
        dialog.show()
    }

    private fun openZip() {
        zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
    }

    private fun openHtml() {
        htmlPicker.launch(arrayOf("text/html"))
    }

    private fun showUrlDialog() {
        val pad = (20 * resources.displayMetrics.density).toInt()
        val input = EditText(this).apply {
            hint = getString(R.string.url_hint)
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            setPadding(pad, pad / 2, pad, pad / 2)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.url_title)
            .setView(input)
            .setNegativeButton(R.string.btn_cancel, null)
            .setPositiveButton(R.string.btn_add) { _, _ ->
                val text = input.text.toString()
                runImport("Сайт") { ProjectImporter.createSite(text) }
            }
            .show()
    }

    /** Импорт выполняется в фоне, результат попадает в историю и в список проектов. */
    private fun runImport(action: String, block: () -> ImportResult) {
        Thread {
            val outcome = runCatching { block() }
            runOnUiThread {
                val now = System.currentTimeMillis()
                outcome.onSuccess { result ->
                    ProjectStore.addHistory(HistoryEntry(result.project.name, action, result.project.type.title, now, true))
                    refreshLists()
                    select(1)
                    snack(getString(R.string.import_ok))
                }.onFailure { e ->
                    val message = e.message ?: getString(R.string.status_error)
                    ProjectStore.addHistory(HistoryEntry("—", action, message, now, false))
                    refreshLists()
                    snack(message)
                }
            }
        }.start()
    }

    private fun openProject(p: Project) {
        val target: String? = if (p.type == ProjectType.SITE) {
            p.url
        } else {
            File(ProjectStore.siteDir(p.id), "index.html")
                .takeIf { it.exists() }
                ?.let { Uri.fromFile(it).toString() }
        }
        if (target == null) {
            snack(getString(R.string.no_index))
            return
        }
        startActivity(
            Intent(this, WebViewerActivity::class.java)
                .putExtra(WebViewerActivity.EXTRA_URL, target)
                .putExtra(WebViewerActivity.EXTRA_TITLE, p.name)
        )
    }

    private fun confirmDelete(p: Project) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_title)
            .setMessage(R.string.delete_text)
            .setNegativeButton(R.string.btn_cancel, null)
            .setPositiveButton(R.string.btn_delete) { _, _ ->
                ProjectStore.remove(p.id)
                refreshLists()
            }
            .show()
    }

    private fun snack(message: String) {
        Snackbar.make(findViewById(R.id.root), message, Snackbar.LENGTH_LONG).show()
    }
}
