package com.smartapk.editor.ui

import android.animation.ObjectAnimator
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.smartapk.editor.databinding.ActivityDialogBuilderBinding
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class DialogBuilderActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDialogBuilderBinding
    private var selectedImage: Bitmap? = null
    private var selectedTemplateId: Int = 1
    private var selectedEffectType: String = "Pulse"
    private lateinit var allTemplates: List<RowItem>
    private lateinit var adapter: SimpleRowAdapter

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            contentResolver.openInputStream(uri)?.use {
                selectedImage = BitmapFactory.decodeStream(it)
                binding.ivDialogPreview.setImageBitmap(selectedImage)
            }
        }
    }

    private val importZipLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            var count = 0
            contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zis ->
                    var e = zis.nextEntry
                    while (e != null) {
                        count++
                        if (e.name.endsWith(".png") || e.name.endsWith(".jpg")) {
                            val bytes = zis.readBytes()
                            selectedImage = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            binding.ivDialogPreview.setImageBitmap(selectedImage)
                        }
                        e = zis.nextEntry
                    }
                }
            }
            Toast.makeText(this, "تم استيراد حزمة الدلوجه ($count ملفات) ✓", Toast.LENGTH_SHORT).show()
        }
    }

    private val exportZipLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) {
            writeDialogPackZip(uri)
            Toast.makeText(this, "تم تنزيل حزمة الدلوجه المضغوطة بنجاح ✓", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDialogBuilderBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val effects = listOf("Pulse", "Rotate", "Bounce", "Shake", "Glow", "Zoom", "Fade", "Neon", "Slide", "Wave")
        allTemplates = (1..1200).map { i ->
            val fx = effects[i % effects.size]
            RowItem("دلوجه #$i ($fx)", "معرف القالب: prepareDialog$i", tag = Pair(i, fx))
        }

        binding.rvTemplates.layoutManager = LinearLayoutManager(this)
        adapter = SimpleRowAdapter(allTemplates.take(150)) { row ->
            val pair = row.tag as Pair<*, *>
            selectedTemplateId = pair.first as Int
            selectedEffectType = pair.second as String
            binding.tvDialogMethodPreview.text = "كود القالب #$selectedTemplateId: ModDialog.prepareDialog$selectedTemplateId(activity)"
        }
        binding.rvTemplates.adapter = adapter

        binding.etSearchTemplate.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val q = s?.toString()?.trim().orEmpty()
                adapter.update(if (q.isEmpty()) allTemplates.take(150) else allTemplates.filter { it.title.contains(q, true) }.take(150))
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnPickDialogImg.attachBounceClick { pickImage.launch("image/*") }
        binding.btnImportDialogZip.attachBounceClick { importZipLauncher.launch(arrayOf("application/zip", "*/*")) }
        binding.btnPreviewDialog.attachBounceClick { showFancyPreview() }
        binding.btnExportDialogZip.attachBounceClick {
            val choices = arrayOf(
                "حزمة كاملة (assets + كود Kotlin/Java)",
                "ملفات assets فقط (الصور + JSON)",
                "حزمة قوالب متعددة"
            )
            AlertDialog.Builder(this)
                .setTitle("اختر نوع الحزمة للتنزيل")
                .setItems(choices) { _, _ ->
                    exportZipLauncher.launch("ModDialog_Pack_${selectedTemplateId}.zip")
                }
                .show()
        }
    }

    private fun writeDialogPackZip(uri: Uri) {
        val configJson = (
            "{\n" +
            "  \"templateId\": $selectedTemplateId,\n" +
            "  \"effect\": \"$selectedEffectType\",\n" +
            "  \"title\": \"${binding.etDialogTitle.text}\",\n" +
            "  \"message\": \"${binding.etDialogMessage.text}\",\n" +
            "  \"bgColor\": \"${binding.etDialogBgColor.text}\",\n" +
            "  \"textColor\": \"${binding.etDialogTextColor.text}\",\n" +
            "  \"telegram\": \"${binding.etDialogTg.text}\",\n" +
            "  \"whatsapp\": \"${binding.etDialogWa.text}\",\n" +
            "  \"developer\": \"أبي المقداد الخوخي\"\n" +
            "}"
        )

        val kotlinSource = (
            "package com.smalihelper\n\n" +
            "import android.app.Activity\n" +
            "import android.app.AlertDialog\n\n" +
            "object ModDialog {\n" +
            "    @JvmStatic\n" +
            "    fun prepareDialog$selectedTemplateId(activity: Activity) {\n" +
            "        AlertDialog.Builder(activity)\n" +
            "            .setTitle(\"${binding.etDialogTitle.text}\")\n" +
            "            .setMessage(\"${binding.etDialogMessage.text}\")\n" +
            "            .setPositiveButton(\"حسناً\", null)\n" +
            "            .show()\n" +
            "    }\n" +
            "}\n"
        )

        contentResolver.openOutputStream(uri)?.use { os ->
            ZipOutputStream(os).use { zos ->
                zos.putNextEntry(ZipEntry("assets/custom_dialog_config.json"))
                zos.write(configJson.toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                selectedImage?.let { bmp ->
                    val baos = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
                    zos.putNextEntry(ZipEntry("assets/dialog_image.png"))
                    zos.write(baos.toByteArray())
                    zos.closeEntry()
                }

                zos.putNextEntry(ZipEntry("src/com/smalihelper/ModDialog.kt"))
                zos.write(kotlinSource.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
    }

    private fun showFancyPreview() {
        val bg = runCatching { Color.parseColor(binding.etDialogBgColor.text.toString()) }.getOrDefault(Color.parseColor("#1E1E2E"))
        val fg = runCatching { Color.parseColor(binding.etDialogTextColor.text.toString()) }.getOrDefault(Color.WHITE)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); setPadding(36, 36, 36, 36) }
        val scale = (binding.sbImageScale.progress.coerceAtLeast(30)) / 100f
        val img = ImageView(this).apply {
            if (selectedImage != null) setImageBitmap(selectedImage) else setImageResource(com.smartapk.editor.R.mipmap.ic_launcher)
            layoutParams = LinearLayout.LayoutParams((160 * scale).toInt(), (160 * scale).toInt()).apply { gravity = Gravity.CENTER_HORIZONTAL }
        }
        box.addView(img)
        ObjectAnimator.ofFloat(img, "scaleX", 0.9f, 1.1f).apply { duration = 700; repeatCount = 5; repeatMode = ObjectAnimator.REVERSE; start() }
        box.addView(TextView(this).apply { text = binding.etDialogTitle.text.toString(); textSize = 18f; setTextColor(fg); gravity = Gravity.CENTER; setPadding(0, 14, 0, 6) })
        box.addView(TextView(this).apply { text = binding.etDialogMessage.text.toString(); textSize = 14f; setTextColor(fg); gravity = Gravity.CENTER })
        val dlg = AlertDialog.Builder(this).setView(box)
            .setPositiveButton("تليجرام") { _, _ -> val u = binding.etDialogTg.text.toString(); if (u.isNotEmpty()) startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
            .setNegativeButton("واتساب") { _, _ -> val u = binding.etDialogWa.text.toString(); if (u.isNotEmpty()) startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) }
            .setNeutralButton("إغلاق", null).create()
        dlg.show()
        val widthFactor = (binding.sbDialogSize.progress.coerceAtLeast(45)) / 100f
        dlg.window?.setLayout((resources.displayMetrics.widthPixels * widthFactor).toInt(), android.view.WindowManager.LayoutParams.WRAP_CONTENT)
    }
}
