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

        messages.add(ChatMsg("أهلاً بك في المساعد الذكي (تطوير أبي المقداد الخوخي). اسألني أي سؤال عن تحرير التطبيقات، الأخطاء، التوقيع، البرمجة، أو أي شيء تحتاجه!", false))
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
    }

    private fun answerQuestion(query: String): String {
        val q = query.lowercase()
        val footer = "\n\n— جميع الحقوق محفوظة للمطور: أبي المقداد الخوخي"
        return when {
            q.contains("السلام") || q.contains("مرحبا") || q.contains("اهلا") ->
                "وعليكم السلام ورحمة الله! أهلاً بك في محرر APK الذكي. كيف يمكنني مساعدتك اليوم؟$footer"
            q.contains("من المطور") || q.contains("مطور") || q.contains("صاحب") ->
                "تم تطوير هذا التطبيق بالكامل بواسطة المطور: أبي المقداد الخوخي. يمكنك التواصل عبر قسم المطور أو القائمة الجانبية.$footer"
            q.contains("keystore") || q.contains("توقيع") || q.contains("certificate") ->
                "لحل مشاكل التوقيع: استخدم قسم Sign APK واختر التوقيع الشامل V1+V2+V3 مع مفتاح أبي المقداد الخوخي المدمج، حيث يتم توليد شهادة RSA-2048 صالحة تلقائياً.$footer"
            q.contains("apks") || q.contains("xapk") || q.contains("تجميع") ->
                "لتحويل حزم APKS/XAPK: افتح قسم (فك وتجميع APKS إلى APK)، اختر الملف المضغوط، ثم اضغط تجميع وتوقيع لتحصل على ملف APK واحد جاهز للتثبيت.$footer"
            q.contains("incompatible") || q.contains("تعارض") || q.contains("تثبيت") ->
                "إذا ظهر تعارض أثناء التثبيت: احذف النسخة المثبتة مسبقاً على هاتفك أو غيّر اسم الحزمة (Package Name) من محرر APK ثم أعد التوقيع.$footer"
            q.contains("java") || q.contains("js") || q.contains("php") || q.contains("py") || q.contains("html") ->
                "لتحويل ملفات البرمجة المضغوطة (.zip) أو HTML إلى APK: افتح قسم التحويل، ارفع الملف المضغوط، حدد الأيقونة واللون والاسم والحزمة، وسيتم بناء وتوقيع APK لك فوراً.$footer"
            q.contains("لون") || q.contains("الوان") || q.contains("color") ->
                "لتغيير ألوان أي تطبيق: افتح قسم (تغيير جميع ألوان التطبيق) أو استخدم (محول الألوان) لاختيار كود HEX المناسب وحفظه في التطبيق.$footer"
            else ->
                "فهمت سؤالك بخصوص: \"$query\".\nأنصحك بالتأكد من منح صلاحية الوصول للملفات من قسم (أذونات الوصول والملفات)، واستخدام التوقيع الشامل V1+V2+V3 قبل التثبيت. إذا واجهت رسالة خطأ نصية، الصقها هنا وسأحللها لك.$footer"
        }
    }
}
