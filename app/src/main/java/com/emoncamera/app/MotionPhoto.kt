package com.emoncamera.app

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream

/**
 * Format Motion Photo (standar Google): satu file JPEG yang berisi metadata XMP
 * + klip MP4 ditempel di ujung file. Dikenali Google Foto dan galeri yang
 * mendukung format ini; aplikasi lain tetap menampilkannya sebagai foto biasa.
 */
object MotionPhoto {
    private const val XMP_HEADER = "http://ns.adobe.com/xap/1.0/\u0000"

    private fun u(b: Byte) = b.toInt() and 0xFF

    private class Head(val kept: ByteArray, val restFrom: Int)

    /** Ambil segmen APPn di awal JPEG (EXIF dll), buang XMP lama bila ada. */
    private fun parseHead(j: ByteArray): Head {
        require(j.size > 4 && u(j[0]) == 0xFF && u(j[1]) == 0xD8) { "Bukan JPEG" }
        val keep = ByteArrayOutputStream()
        var pos = 2
        val hdr = XMP_HEADER.toByteArray(Charsets.ISO_8859_1)
        while (pos + 4 <= j.size && u(j[pos]) == 0xFF) {
            val marker = u(j[pos + 1])
            if (marker < 0xE0 || marker > 0xEF) break
            val len = (u(j[pos + 2]) shl 8) or u(j[pos + 3])
            val end = pos + 2 + len
            if (end > j.size) break
            var isXmp = marker == 0xE1 && pos + 4 + hdr.size <= j.size
            if (isXmp) {
                for (i in hdr.indices) if (j[pos + 4 + i] != hdr[i]) { isXmp = false; break }
            }
            if (!isXmp) keep.write(j, pos, end - pos)
            pos = end
        }
        return Head(keep.toByteArray(), pos)
    }

    private fun xmp(videoLen: Long, presentationUs: Long): ByteArray {
        val x = """<?xpacket begin="" id="W5M0MpCehiHzreSzNTczkc9d"?>
<x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="EmonCamera">
 <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
  <rdf:Description rdf:about=""
    xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
    xmlns:Container="http://ns.google.com/photos/1.0/container/"
    xmlns:Item="http://ns.google.com/photos/1.0/container/item/"
    GCamera:MotionPhoto="1"
    GCamera:MotionPhotoVersion="1"
    GCamera:MotionPhotoPresentationTimestampUs="$presentationUs"
    GCamera:MicroVideo="1"
    GCamera:MicroVideoVersion="1"
    GCamera:MicroVideoOffset="$videoLen"
    GCamera:MicroVideoPresentationTimestampUs="$presentationUs">
   <Container:Directory>
    <rdf:Seq>
     <rdf:li rdf:parseType="Resource">
      <Container:Item Item:Mime="image/jpeg" Item:Semantic="Primary" Item:Length="0" Item:Padding="0"/>
     </rdf:li>
     <rdf:li rdf:parseType="Resource">
      <Container:Item Item:Mime="video/mp4" Item:Semantic="MotionPhoto" Item:Length="$videoLen" Item:Padding="0"/>
     </rdf:li>
    </rdf:Seq>
   </Container:Directory>
  </rdf:Description>
 </rdf:RDF>
</x:xmpmeta>
<?xpacket end="w"?>"""
        val payload = (XMP_HEADER).toByteArray(Charsets.ISO_8859_1) + x.toByteArray(Charsets.UTF_8)
        val len = payload.size + 2
        val out = ByteArrayOutputStream()
        out.write(0xFF); out.write(0xE1)
        out.write((len shr 8) and 0xFF); out.write(len and 0xFF)
        out.write(payload)
        return out.toByteArray()
    }

    /** Tulis Motion Photo = JPEG (+XMP) + MP4 ke [out]. */
    fun write(still: File, clip: File, out: OutputStream, presentationUs: Long) {
        val j = still.readBytes()
        val head = parseHead(j)
        out.write(0xFF); out.write(0xD8)
        out.write(head.kept)
        out.write(xmp(clip.length(), presentationUs))
        out.write(j, head.restFrom, j.size - head.restFrom)
        FileInputStream(clip).use { it.copyTo(out) }
        out.flush()
    }

    // ------------------------------------------------------------------ membaca kembali

    /** Panjang klip MP4 yang menempel di ujung file (null = bukan Motion Photo). */
    fun clipLength(context: Context, uri: Uri): Long? = try {
        context.contentResolver.openInputStream(uri)?.use { ins ->
            val buf = ByteArray(192 * 1024)
            var n = 0
            while (n < buf.size) {
                val r = ins.read(buf, n, buf.size - n)
                if (r < 0) break
                n += r
            }
            val s = String(buf, 0, n, Charsets.ISO_8859_1)
            Regex("MicroVideoOffset=\"(\\d+)\"").find(s)?.groupValues?.get(1)?.toLongOrNull()
                ?: Regex("Item:Semantic=\"MotionPhoto\"[^>]*?Item:Length=\"(\\d+)\"").find(s)
                    ?.groupValues?.get(1)?.toLongOrNull()
        }
    } catch (e: Exception) { null }

    fun clipFile(context: Context, stem: String) = File(context.cacheDir, "live_$stem.mp4")
    fun stillFile(context: Context, stem: String) = File(context.cacheDir, "still_$stem.jpg")

    /** Ekstrak klip MP4 dari file Motion Photo ke cache. */
    fun extractClip(context: Context, uri: Uri, stem: String): File? {
        val dest = clipFile(context, stem)
        if (dest.exists() && dest.length() > 0) return dest
        val tmp = File(dest.parentFile, dest.name + ".part")
        return try {
            val len = clipLength(context, uri) ?: return null
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val total = pfd.statSize
                if (len <= 0 || len >= total) return null
                FileInputStream(pfd.fileDescriptor).use { fis ->
                    fis.channel.position(total - len)
                    tmp.outputStream().use { fis.copyTo(it) }
                }
            } ?: return null
            // tulis dulu ke .part lalu ganti nama, supaya klip setengah jadi tidak dipakai
            if (tmp.length() > 0 && tmp.renameTo(dest)) dest else null
        } catch (e: Exception) {
            tmp.delete()
            dest.delete()
            null
        }
    }

    /** Foto statis saja (tanpa klip & XMP) untuk dibagikan sebagai foto biasa. */
    fun extractStill(context: Context, uri: Uri, stem: String): File? {
        val dest = stillFile(context, stem)
        if (dest.exists() && dest.length() > 0) return dest
        return try {
            val len = clipLength(context, uri) ?: 0L
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val jpeg = if (len > 0 && len < bytes.size) bytes.copyOfRange(0, (bytes.size - len).toInt()) else bytes
            val head = parseHead(jpeg)
            dest.outputStream().use { o ->
                o.write(0xFF); o.write(0xD8)
                o.write(head.kept)
                o.write(jpeg, head.restFrom, jpeg.size - head.restFrom)
            }
            dest
        } catch (e: Exception) {
            dest.delete()
            null
        }
    }
}
