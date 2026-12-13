package com.smartapk.editor.ui

import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.smartapk.editor.R
import com.smartapk.editor.databinding.ActivityAiChatBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

data class ChatMsg(val text: String, val isUser: Boolean)

class ChatAdapter(private val msgs: List<ChatMsg>) : RecyclerView.Adapter<ChatAdapter.VH>() {
    class VH(val root: LinearLayout) : RecyclerView.ViewHolder(root) {
        val bubble: TextView = root.findViewById(R.id.tvChatBubble)
    }
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_chat_msg, parent, false) as LinearLayout
        return VH(v)
    }
    override fun onBindViewHolder(holder: VH, position: Int) {
        val m = msgs[position]
        holder.root.gravity = if (m.isUser) Gravity.END else Gravity.START
        holder.bubble.text = m.text
        holder.bubble.setBackgroundColor(if (m.isUser) Color.parseColor("#DCF8C6") else Color.parseColor("#FFFFFF"))
    }
    override fun getItemCount(): Int = msgs.size
}

class AiChatActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAiChatBinding
    private val messages = mutableListOf<ChatMsg>()
    private lateinit var adapter: ChatAdapter

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) addAttachmentMsg("صورة", queryDisplayName(uri))
    }

    private val pickVideoLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) addAttachmentMsg("فيديو", queryDisplayName(uri))
    }

    private val pickContactLauncher = registerForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        if (uri == null) return@registerForActivityResult
        var contactName = "جهة اتصال"
        contentResolver.query(uri, arrayOf(ContactsContract.Contacts.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) contactName = c.getString(0) ?: contactName
        }
        addAttachmentMsg("جهة اتصال", contactName)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAiChatBinding.inflate(layoutInflater)
        setContentView(binding.root)

        lifecycleScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching { URL("https://i.ibb.co/q3z26DWm/image.png").openStream().use { BitmapFactory.decodeStream(it) } }.getOrNull()
            }
            if (bmp != null) binding.ivAiBioAvatar.setImageBitmap(bmp)
        }

        messages.add(ChatMsg("أهلاً بك! أنا مساعد محرر APK الذكي (تطوير أبي المقداد الخوخي). اسألني أي سؤال أو استخدم الزر العائم (+) لرفع صور أو فيديو أو جهات اتصال.", false))
        adapter = ChatAdapter(messages)
        binding.rvChat.layoutManager = LinearLayoutManager(this)
        binding.rvChat.adapter = adapter

        binding.btnSendChat.attachBounceClick {
            val q = binding.etChatInput.text?.toString()?.trim().orEmpty()
            if (q.isEmpty()) return@attachBounceClick
            messages.add(ChatMsg(q, true))
            binding.etChatInput.setText("")
            messages.add(ChatMsg(answerQuestion(q), false))
            adapter.notifyDataSetChanged()
            binding.rvChat.scrollToPosition(messages.size - 1)
        }

        binding.fabAiAttach.attachBounceClick {
            AlertDialog.Builder(this)
                .setTitle("إرفاق إلى المحادثة")
                .setItems(arrayOf("رفع صورة من الهاتف", "رفع فيديو من الهاتف", "اختيار جهة اتصال")) { _, idx ->
                    when (idx) {
                        0 -> pickImageLauncher.launch(arrayOf("image/*"))
                        1 -> pickVideoLauncher.launch(arrayOf("video/*"))
                        2 -> pickContactLauncher.launch(null)
                    }
                }
                .show()
        }
    }

    private fun queryDisplayName(uri: android.net.Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) return c.getString(idx)
        }
        return uri.lastPathSegment ?: "ملف"
    }

    private fun addAttachmentMsg(kind: String, label: String) {
        messages.add(ChatMsg("تم إرفاق $kind: $label", true))
        messages.add(ChatMsg("استلمت المرفق ($kind: $label) بنجاح! يمكنك إضافته داخل مشاريعك عبر قسم تحويل الملفات أو منشئ الديالوج.", false))
        adapter.notifyDataSetChanged()
        binding.rvChat.scrollToPosition(messages.size - 1)
    }

    private fun answerQuestion(query: String): String {
        val q = query.lowercase()
        val footer = "\n\n— تطوير: أبي المقداد الخوخي"
        return when {
            q.contains("السلام") || q.contains("مرحبا") || q.contains("اهلا") ->
                "وعليكم السلام ورحمة الله! أهلاً بك يا غالي. كيف أساعدك اليوم في تحرير التطبيقات أو تحويل المشاريع؟$footer"
            q.contains("من المطور") || q.contains("مطور") || q.contains("صاحب") ->
                "تم تطوير هذا التطبيق بالكامل بواسطة المطور: أبي المقداد الخوخي. يمكنك التواصل عبر قسم المطور أو القائمة الجانبية.$footer"
            q.contains("كيف حالك") || q.contains("اخبارك") ->
                "الحمد لله بخير! جاهز لمساعدتك في بناء وتوقيع وفحص ملفات APK بأعلى دقة.$footer"
            q.contains("keystore") || q.contains("توقيع") || q.contains("certificate") ->
                "لحل مشاكل التوقيع: استخدم قسم Sign APK واختر التوقيع الشامل V1+V2+V3 مع شهادة RSA-2048 المدمجة.$footer"
            q.contains("apks") || q.contains("xapk") || q.contains("تجميع") ->
                "لتحويل حزم APKS/XAPK: افتح قسم (فك وتجميع APKS إلى APK)، اختر الملف، ثم اضغط تجميع وتوقيع لتحصل على APK واحد جاهز للتثبيت.$footer"
            q.contains("incompatible") || q.contains("تعارض") || q.contains("تثبيت") ->
                "إذا ظهر تعارض أثناء التثبيت: احذف النسخة المثبتة مسبقاً أو غيّر Package Name من محرر APK ثم أعد التوقيع.$footer"
            q.contains("java") || q.contains("js") || q.contains("php") || q.contains("py") || q.contains("html") ->
                "لتحويل ملفات البرمجة المضغوطة (.zip) أو HTML إلى APK: عاين الملف أولاً في قسم المعاينة ثم حوّله من قسم التحويل مع اختيار الاسم والحزمة والأيقونة واللون.$footer"
            q.contains("لون") || q.contains("الوان") || q.contains("color") ->
                "لتغيير ألوان التطبيق: افتح قسم (تغيير جميع ألوان التطبيق) واختر ألوان HEX ثم أعد التجميع والتوقيع.$footer"
            else ->
                "فهمت سؤالك: \"$query\".\nتأكد من تفعيل صلاحية التخزين، واستخدم التوقيع الشامل V1+V2+V3 قبل التثبيت. لو ظهر لك خطأ معين انسخه هنا لأشرحه لك فوراً.$footer"
        }
    }
}
