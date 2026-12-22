package com.justtrack.app.data.transfer

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTidyTest {
    private val today = LocalDate.of(2026, 12, 22)
    private fun name(day: LocalDate, more: String = "") = "JustTrack.AutoBackup.$day$more.json"

    @Test
    fun `weekly backups over eight weeks old go, the newest eight stay`() {
        val weekly = (0L..20L).map { name(today.minusWeeks(it)) }
        assertEquals(weekly.drop(9), AutoBackupManager.tooOld(weekly, today))
    }

    @Test
    fun `old ones stay when there's nothing newer`() {
        val old = (0L..5L).map { name(today.minusYears(1).minusWeeks(it)) }
        assertTrue(AutoBackupManager.tooOld(old, today).isEmpty())
    }

    @Test
    fun `backing up every day doesn't push the older weeks out`() {
        val files = (0L..20L).map { name(today.minusDays(it)) } + name(today.minusWeeks(6)) + name(today.minusDays(1), " (1)")
        assertTrue(AutoBackupManager.tooOld(files, today).isEmpty())
    }

    @Test
    fun `your own files are never touched`() {
        val files = (0L..9L).map { name(today.minusWeeks(it)) } + listOf("JustTrack.Backup.01-01-20.json", "JustTrack.AutoBackup.2020-01-01.json.bak", "notes.json", "JustTrack.AutoBackup.2020-13-40.json")
        assertEquals(listOf(name(today.minusWeeks(9))), AutoBackupManager.tooOld(files, today))
    }
}
