// Android / Kotlin / AndroidX; target: 8cordVR launcher and app shelf.
package com.eightcord.vr

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog

class MainActivity : AppCompatActivity() {
    private lateinit var appList: LinearLayout
    private val installed = mutableListOf<Pair<String, String>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 26, 22, 22)
            setBackgroundColor(0xFF07111E.toInt())
        }
        root.addView(TextView(this).apply {
            text = "8CORD VR"
            textSize = 28f; setTextColor(0xFF66E8FF.toInt())
        })
        root.addView(TextView(this).apply {
            text = "Central de realidade virtual · VR Box"
            textSize = 14f; setTextColor(0xFFB8C8D8.toInt())
        })
        val start = button("INICIAR MODO VR · tela dividida") { startActivity(Intent(this, VrActivity::class.java)) }
        root.addView(start, matchWrap())
        val hands = button("Rastreamento de mãos + Jarvis (gesto L)") {
            startActivity(Intent(this, HandTrackingActivity::class.java))
        }
        root.addView(hands, matchWrap())
        root.addView(button("Abrir assistente Jarvis") { startActivity(Intent(this, AssistantActivity::class.java)) }, matchWrap())
        root.addView(button("Calibrar visual das lentes") { lensCalibration(root) }, matchWrap())
        root.addView(button("Controle por segundo celular · instruções") { controllerInfo() }, matchWrap())
        root.addView(TextView(this).apply {
            text = "APLICATIVOS DO CELULAR"
            textSize = 16f; setTextColor(0xFF66E8FF.toInt()); setPadding(0, 22, 0, 8)
        })
        val search = EditText(this).apply {
            hint = "Buscar aplicativo instalado…"; setSingleLine(); setTextColor(-1); setHintTextColor(0xFF8195A9.toInt())
        }
        root.addView(search, matchWrap())
        appList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(appList) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        loadApps("")
        search.addTextChangedListener(SimpleTextWatcher { loadApps(it) })
    }

    private fun loadApps(filter: String) {
        appList.removeAllViews()
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val rows = packageManager.queryIntentActivities(launcher, 0)
            .map { it.loadLabel(packageManager).toString() to it.activityInfo.packageName }
            .distinctBy { it.second }
            .filter { it.first.contains(filter, true) }
            .sortedBy { it.first.lowercase() }
        installed.clear(); installed.addAll(rows)
        rows.take(80).forEach { (label, pkg) ->
            appList.addView(button("▶  $label") {
                val launch = packageManager.getLaunchIntentForPackage(pkg)
                if (launch != null) startActivity(launch) else toast("Não foi possível abrir $label")
            }, matchWrap())
        }
    }

    private fun lensCalibration(root: LinearLayout) {
        val message = "Calibração VR Box\n\n1. Coloque o celular no headset.\n2. Ajuste manualmente distância interpupilar e foco até as duas imagens ficarem nítidas.\n3. Use o controle de brilho do Android e o controle de escala abaixo.\n\nA câmera do celular não consegue medir com precisão a receita óptica, distorção ou foco das lentes olhando para fora do headset. Esta versão oferece ajuste visual manual; análise por IA das lentes ainda não está implementada."
        val input = EditText(this).apply { hint = "Escala das lentes (ex.: 1.00)"; setText("1.00") }
        AlertDialog.Builder(this).setTitle("Calibração das lentes").setMessage(message)
            .setView(input).setPositiveButton("Salvar escala") { _, _ ->
                getSharedPreferences("vr", MODE_PRIVATE).edit().putString("lens_scale", input.text.toString()).apply()
                toast("Escala salva")
            }.setNegativeButton("Fechar", null).show()
    }

    private fun controllerInfo() {
        AlertDialog.Builder(this).setTitle("Segundo celular como controle")
            .setMessage("Conecte os dois celulares à mesma rede Wi‑Fi. Inicie o modo VR neste aparelho. O app mostra o endereço IP e a página de controle em /controller. Abra esse endereço no navegador do segundo celular. O ponto acompanha o dedo; toque/segure para apontar e use o botão PINÇA para clicar.\n\nO controle remoto funciona na mesma rede local; não é necessário Shizuku nem depuração ADB.")
            .setPositiveButton("Entendi", null).show()
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; textSize = 14f
        setTextColor(0xFFF2FAFF.toInt()); setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF15314A.toInt()))
        setOnClickListener { action() }
    }
    private fun matchWrap() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 7 }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
