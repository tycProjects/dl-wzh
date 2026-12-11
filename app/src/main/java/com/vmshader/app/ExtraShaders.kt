package com.vmshader.app

import android.content.Context
import android.content.SharedPreferences
import android.os.Environment
import android.util.Log
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONObject

/**
 * v32 - pastas de shaders.
 *
 * Varre (1) os pacotes embutidos em assets/shaderpacks/<Pacote>/ e (2) a pasta do usuário
 * <Android/data/com.vmshader.app/files>/shaders/<Pacote>/ (importada pelo app ou copiada à mão) atrás de
 * arquivos .frag/.glsl. Cada arquivo vira um efeito extra que o usuário liga na aba "Pastas" do painel.
 * O renderer aplica os efeitos ligados, em ordem, sobre a imagem já processada pelos efeitos do projeto.
 *
 * Contrato do arquivo (GLSL ES 3.00): uniform sampler2D uSceneTex (imagem de entrada), uniform vec2 uResolution,
 * uniform float uTime, in vec2 vTexCoord, out vec4 fragColor. Ajustes e texturas por comentário na linha do uniform:
 *   uniform float Forca; //@param 0 2 1 f "Força"      (min max padrão tipo[f|i|b] "rótulo")
 *   uniform sampler2D Lut; //@tex lut.png
 * Arquivos sem "#version" (GLSL ES 2.0 / ShaderToy) são adaptados em prepare().
 * Os .fx do ReShade são convertidos para esse formato por tools/fx2glsl.js (no app, ao importar a pasta).
 */
object ExtraShaders {
    class Param(val uniform: String, val label: String, val min: Float, val max: Float, val def: Float, val kind: Char)

    class Entry(
        val id: String,
        val pack: String,
        val title: String,
        val source: String,
        val params: List<Param>,
        val textures: Map<String, String>,   // nome do uniform -> arquivo
        val dir: File?,                      // pasta no disco (null = assets)
        val assetDir: String?,               // pasta nos assets (null = disco)
    )

    @Volatile var entries: List<Entry> = emptyList()
    @Volatile var order: List<String> = emptyList()      // ids ligados, na ordem de aplicação
    @Volatile var version = 0                            // sobe a cada varredura; o renderer recompila
    val values = ConcurrentHashMap<String, Float>()      // "id|uniform" -> valor
    val errors = ConcurrentHashMap<String, String>()     // id -> erro de compilação/textura

    private const val TAG = "VMshader"

    /**
     * v34: pasta PÚBLICA (/sdcard/VMshader/shaders), não mais privada do app. Precisa ser pública para o
     * injetor (rodando dentro do processo do Roblox, outro APK) conseguir, no futuro, ler os arquivos daqui
     * também — hoje o painel já manda o texto de cada shader ligado pronto em active_shaders.json, então
     * isto serve principalmente para o app listar/editar as pastas. Exige a permissão "Acesso a todos os
     * arquivos" (MainActivity.requestAllFilesAccess); sem ela, cai de volta para a pasta privada do app.
     */
    fun userRoot(ctx: Context): File {
        val pub = File(Environment.getExternalStorageDirectory(), "VMshader/shaders")
        return try {
            pub.mkdirs()
            if (pub.canWrite()) pub else throw java.io.IOException("sem acesso")
        } catch (_: Exception) {
            File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "shaders").also { it.mkdirs() }
        }
    }

    fun valueOf(id: String, p: Param): Float {
        val v = values["$id|${p.uniform}"] ?: p.def
        return if (p.kind == 'f') v else Math.round(v).toFloat()
    }

    fun setValue(id: String, p: Param, v: Float) {
        values["$id|${p.uniform}"] = v
    }

    fun isOn(id: String) = order.contains(id)

    fun setOn(id: String, on: Boolean) {
        val cur = order
        order = if (on) { if (cur.contains(id)) cur else cur + id } else cur.filter { it != id }
        if (on) errors.remove(id)
    }

    // ---------------- persistência ----------------
    fun load(prefs: SharedPreferences) {
        try {
            val csv = prefs.getString("extra_on", "") ?: ""
            order = csv.split('\n').filter { it.isNotBlank() }
            val js = prefs.getString("extra_values", "") ?: ""
            if (js.isNotBlank()) {
                val o = JSONObject(js)
                for (k in o.keys()) values[k] = o.optDouble(k, 0.0).toFloat()
            }
        } catch (e: Exception) {
            Log.w(TAG, "extra shaders: não consegui ler as preferências", e)
        }
    }

    fun save(prefs: SharedPreferences) {
        try {
            val o = JSONObject()
            for ((k, v) in values) o.put(k, v.toDouble())
            prefs.edit().putString("extra_on", order.joinToString("\n")).putString("extra_values", o.toString()).apply()
        } catch (_: Exception) {
        }
    }

    /**
     * v40: liga sozinho, só na primeira vez que o app roda (nunca mais depois, pra respeitar se o usuário
     * desligar algum manualmente), todos os shaders do pacote embutido "Efeitos" (qUINT_ssr, vibrance,
     * FXAA...). Assim o Launch já aplica os shaders sem precisar abrir o painel e ligar um por um. Chame
     * depois de scan() (precisa de entries preenchido) e antes de save()/writeSharedState().
     */
    fun enableDefaultsIfFirstRun(prefs: SharedPreferences) {
        if (prefs.getBoolean("did_default_enable", false)) return
        val defaults = entries.filter { it.pack == "Efeitos" }.map { it.id }
        order = (order + defaults).distinct()
        prefs.edit().putBoolean("did_default_enable", true).apply()
    }

    // ---------------- varredura ----------------
    fun scan(ctx: Context) {
        val list = ArrayList<Entry>()
        try { scanAssets(ctx, "shaderpacks", "", list) } catch (e: Exception) { Log.w(TAG, "assets/shaderpacks", e) }
        try { val r = userRoot(ctx); scanDisk(r, r, list) } catch (e: Exception) { Log.w(TAG, "pasta do usuário", e) }
        val sorted = list.sortedWith(compareBy({ it.pack.lowercase() }, { it.title.lowercase() }))
        entries = sorted
        order = order.filter { id -> sorted.any { it.id == id } }
        errors.clear()
        version++
    }

    private fun scanAssets(ctx: Context, path: String, pack: String, out: MutableList<Entry>) {
        val names = ctx.assets.list(path) ?: return
        for (n in names) {
            val full = "$path/$n"
            if (n.endsWith(".frag") || n.endsWith(".glsl")) {
                val text = ctx.assets.open(full).bufferedReader().use { it.readText() }
                parse("a:$full", if (pack.isEmpty()) "Embutidos" else pack, n, text, null, path)?.let { out.add(it) }
            } else if (!n.contains('.')) {
                scanAssets(ctx, full, if (pack.isEmpty()) n else pack, out)
            }
        }
    }

    private fun scanDisk(root: File, dir: File, out: MutableList<Entry>) {
        val files = dir.listFiles() ?: return
        for (f in files.sortedBy { it.name }) {
            if (f.isDirectory) { scanDisk(root, f, out); continue }
            val ext = f.extension.lowercase()
            if (ext != "frag" && ext != "glsl") continue
            if (f.length() > 600_000L) continue
            val rel = f.relativeTo(root).path
            val pack = if (rel.contains('/')) rel.substringBefore('/') else "Minhas pastas"
            parse("f:$rel", pack, f.name, f.readText(), f.parentFile, null)?.let { out.add(it) }
        }
    }

    private val paramRe = Regex("""^param\s+(\w+)\s+(\S+)\s+(\S+)\s+(\S+)\s+([fib])(?:\s+"(.*)")?\s*$""")
    private val samplerRe = Regex("""sampler2D\s+(\w+)""")

    private fun parse(id: String, pack: String, fileName: String, text: String, dir: File?, assetDir: String?): Entry? {
        if (!text.contains("void main") && !text.contains("mainImage")) return null   // pedaço de include, não um efeito
        val params = ArrayList<Param>()
        val tex = LinkedHashMap<String, String>()
        for (line in text.lineSequence()) {
            val i = line.indexOf("//@")
            if (i < 0) continue
            val tag = line.substring(i + 3).trim()
            if (tag.startsWith("param ")) {
                val m = paramRe.find(tag) ?: continue
                val mn = m.groupValues[2].toFloatOrNull() ?: continue
                val mx = m.groupValues[3].toFloatOrNull() ?: continue
                val df = m.groupValues[4].toFloatOrNull() ?: continue
                val lab = m.groupValues[6].ifEmpty { m.groupValues[1] }
                params.add(Param(m.groupValues[1], lab, mn, if (mx > mn) mx else mn + 1f, df, m.groupValues[5][0]))
            } else if (tag.startsWith("tex ")) {
                val sm = samplerRe.find(line.substring(0, i)) ?: continue
                tex[sm.groupValues[1]] = tag.substring(4).trim()
            }
        }
        val title = fileName.substringBeforeLast('.').replace('_', ' ')
        return Entry(id, pack, title, text, params, tex, dir, assetDir)
    }

    // ---------------- adaptação de GLSL "solto" ----------------
    /** Arquivos com "#version" seguem o contrato e passam direto; os demais (GLSL ES 2.0 / ShaderToy) são adaptados. */
    fun prepare(src: String): String {
        var s = src.replace("\r\n", "\n")
        if (s.contains("#version")) return s
        val head = StringBuilder(
            "#version 300 es\nprecision highp float;\nprecision highp int;\nprecision highp sampler2D;\n" +
                "uniform vec2 uResolution;\nuniform float uTime;\nuniform sampler2D uSceneTex;\n" +
                "in vec2 vTexCoord;\nout vec4 fragColor;\n"
        )
        val q = """(?:lowp\s+|mediump\s+|highp\s+)?"""
        Regex("""uniform\s+${q}sampler2D\s+(\w+)\s*;""").find(s)?.let { m ->
            s = s.replace(m.value, "").replace(Regex("""\b${m.groupValues[1]}\b"""), "uSceneTex")
        }
        Regex("""uniform\s+${q}vec2\s+(\w*[rR]es\w*)\s*;""").find(s)?.let { m ->
            s = s.replace(m.value, "").replace(Regex("""\b${m.groupValues[1]}\b"""), "uResolution")
        }
        Regex("""uniform\s+${q}float\s+(\w*[tT]ime\w*)\s*;""").find(s)?.let { m ->
            s = s.replace(m.value, "").replace(Regex("""\b${m.groupValues[1]}\b"""), "uTime")
        }
        Regex("""(?:varying|in)\s+${q}vec2\s+(\w+)\s*;""").find(s)?.let { m ->
            s = s.replace(m.value, "").replace(Regex("""\b${m.groupValues[1]}\b"""), "vTexCoord")
        }
        s = s.replace(Regex("""^\s*precision\s+\w+\s+\w+\s*;""", RegexOption.MULTILINE), "")
        s = s.replace(Regex("""\btexture2D\b"""), "texture").replace("gl_FragColor", "fragColor")
        if (s.contains("mainImage") && !Regex("""void\s+main\s*\(""").containsMatchIn(s)) {
            head.append("#define iResolution vec3(uResolution, 1.0)\n#define iTime uTime\n#define iChannel0 uSceneTex\n")
            s += "\nvoid main() { vec4 c = vec4(0.0); mainImage(c, vTexCoord * uResolution); fragColor = vec4(c.rgb, 1.0); }\n"
        }
        return head.toString() + s
    }

}
