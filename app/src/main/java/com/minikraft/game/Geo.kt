package com.minikraft.game

import kotlin.math.cos
import kotlin.math.sin

const val PIF = 3.1415927f
fun fl(v: Float): Int = Math.floor(v.toDouble()).toInt()

/** Buffer vertex: x, y, z, u, v, shade */
class FB {
    var a = FloatArray(1 shl 14)
    var n = 0
    fun v(x: Float, y: Float, z: Float, u: Float, w: Float, s: Float) {
        if (n + 6 > a.size) a = a.copyOf(a.size * 2)
        a[n++] = x; a[n++] = y; a[n++] = z; a[n++] = u; a[n++] = w; a[n++] = s
    }
}

object Geo {
    val SHADE = floatArrayOf(0.8f, 0.8f, 1f, 0.5f, 0.7f, 0.7f)
    private val FC = arrayOf(intArrayOf(1, 3, 7, 5), intArrayOf(0, 4, 6, 2), intArrayOf(2, 6, 7, 3),
        intArrayOf(0, 1, 5, 4), intArrayOf(4, 5, 7, 6), intArrayOf(0, 2, 3, 1))
    private val QU = floatArrayOf(0f, 0f, 1f, 1f)
    private val QV = floatArrayOf(1f, 0f, 0f, 1f)
    private val TRI = intArrayOf(0, 1, 2, 0, 2, 3)
    private val cr = FloatArray(24)
    private val rc = FloatArray(4)

    /** Kotak berputar (yaw) dengan ayunan sudut a pada sumbu X (anggota badan hewan). p = cx,cy,cz,hx,hy,hz,tile,swing */
    fun box(fb: FB, ox: Float, oy: Float, oz: Float, sinY: Float, cosY: Float, p: FloatArray, a: Float, mul: Float) {
        val cx = p[0]; val cy = p[1]; val cz = p[2]; val hx = p[3]; val hy = p[4]; val hz = p[5]
        Tex.rect(p[6].toInt(), rc)
        val pivY = cy + hy; val sa = sin(a); val ca = cos(a)
        for (i in 0 until 8) {
            val x = cx + (if ((i and 1) != 0) hx else -hx)
            val y = cy + (if ((i and 2) != 0) hy else -hy)
            val z = cz + (if ((i and 4) != 0) hz else -hz)
            val dy = y - pivY; val dz = z - cz
            val y2 = pivY + dy * ca - dz * sa
            val z2 = cz + dy * sa + dz * ca
            cr[i * 3] = ox + x * cosY - z2 * sinY
            cr[i * 3 + 1] = oy + y2
            cr[i * 3 + 2] = oz + x * sinY + z2 * cosY
        }
        for (f in 0 until 6) {
            val s = SHADE[f] * mul
            for (t in TRI) {
                val k = FC[f][t]
                fb.v(cr[k * 3], cr[k * 3 + 1], cr[k * 3 + 2],
                    rc[0] + (rc[2] - rc[0]) * QU[t], rc[1] + (rc[3] - rc[1]) * QV[t], s)
            }
        }
    }
}
