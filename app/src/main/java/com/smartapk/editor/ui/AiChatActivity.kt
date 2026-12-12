package com.smartapk.editor.ui

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.smartapk.editor.R
import com.smartapk.editor.databinding.ActivityAiChatBinding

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAiChatBinding.inflate(layoutInflater)
        setContentView(binding.root)

        messages.add(ChatMsg("مرحباً بك! أنا المساعد الذكي لمحرر APK الذكي (تطوير أبي المقداد الخوخي). أرسل لي أي رسالة خطأ أو مشكلة في التوقيع أو التثبيت وسأشرحها وأحلها لك فوراً.", false))
        adapter = ChatAdapter(messages)
        binding.rvChat.layoutManager = LinearLayoutManager(this)
        binding.rvChat.adapter = adapter

        binding.btnSendChat.setOnClickListener {
            val q = binding.etChatInput.text?.toString()?.trim().orEmpty()
            if (q.isEmpty()) return@setOnClickListener
            messages.add(ChatMsg(q, true))
            binding.etChatInput.setText("")
            messages.add(ChatMsg(diagnose(q), false))
            adapter.notifyDataSetChanged()
            binding.rvChat.scrollToPosition(messages.size - 1)
        }
    }

    private fun diagnose(query: String): String {
        val q = query.lowercase()
        return when {
            q.contains("keystore") || q.contains("توقيع") || q.contains("certificate") ->
                "حل مشكلة التوقيع:\n1. افتح قسم (Sign APK) واختر التوقيع الشامل V1+V2+V3.\n2. استخدم مفتاح أبي المقداد الخوخي المدمج، فهو يولد شهادة RSA-2048 صالحة تلقائياً دون الحاجة لملف خارجي."
            q.contains("incompatible") || q.contains("تعارض") || q.contains("تثبيت") ->
                "حل مشكلة تعارض التثبيت (INSTALL_FAILED_UPDATE_INCOMPATIBLE):\nاحذف النسخة الأصلية من الهاتف أولاً أو غيّر اسم الحزمة (Package Name) من محرر APK ثم أعد التجميع والتوقيع."
            q.contains("native") || q.contains("so") || q.contains("align") || q.contains("11") ->
                "تم حل مشكلة محاذاة المكتبات (.so و resources.arsc) تلقائياً عبر نظام 4-byte / 4096-byte Zipalign في محرر APK الذكي."
            q.contains("html") ->
                "لتحويل HTML إلى APK: افتح قسم (تحويل HTML إلى APK)، اختر ملف index.html، ثم اختر قالب APK أساسي أو احفظ الحزمة وقم بتوقيعها وتثبيتها."
            else ->
                "تم تحليل رسالتك: تأكد من تفعيل خيار (التثبيت من مصادر غير معروفة)، واستخدام التوقيع الشامل V1+V2+V3، وإذا ظهر لك رمز خطأ محدد مثل INSTALL_FAILED فأرسله لي هنا."
        }
    }
}
