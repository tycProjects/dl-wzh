package com.faris.island.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSkillNotePolicyTest {
    @Test
    fun keepsUiFacts() {
        assertEquals("tombol kirim di kanan bawah", AppSkillNotePolicy.sanitize("  tombol   kirim di kanan bawah "))
    }

    @Test
    fun refusesPersonalData() {
        assertNull(AppSkillNotePolicy.sanitize("nomor 081234567890 untuk Budi"))
        assertNull(AppSkillNotePolicy.sanitize("kirim ke budi@mail.com"))
        assertNull(AppSkillNotePolicy.sanitize("buka https://contoh.id/akun"))
        assertNull(AppSkillNotePolicy.sanitize("ya"))
    }

    @Test
    fun mergeDedupesAndCaps() {
        val merged = AppSkillNotePolicy.merge(listOf("a satu", "b dua"), "A SATU")
        assertEquals(listOf("b dua", "A SATU"), merged)
        val many = (1..12).fold(emptyList<String>()) { acc, i -> AppSkillNotePolicy.merge(acc, "catatan $i") }
        assertEquals(AppSkillNotePolicy.MAX_NOTES_PER_APP, many.size)
        assertEquals("catatan 12", many.last())
    }

    @Test
    fun validatesPackageNames() {
        assertTrue(AppSkills.isValidPackage("com.whatsapp"))
        assertFalse(AppSkills.isValidPackage("../secrets"))
        assertFalse(AppSkills.isValidPackage("com/whatsapp"))
        assertFalse(AppSkills.isValidPackage("Com.WhatsApp"))
    }
}
