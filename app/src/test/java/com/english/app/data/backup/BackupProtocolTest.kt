package com.english.app.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class BackupProtocolTest {

    @Test
    fun `default file name carries timestamp and json suffix`() {
        val name = BackupProtocol.defaultFileName(1_764_547_200_000L)

        assertEquals("speakenglish-backup-", name.substringBefore("2025"))
        assertEquals(false, name.contains(" "))
        assertEquals(true, name.endsWith(".json"))
        assertEquals(15, name.length - "speakenglish-backup-".length - ".json".length)
    }

    @Test
    fun `digest is stable for identical records`() {
        val first = BackupDigest().apply { addRecord(listOf("a", "1", null)) }
        val second = BackupDigest().apply { addRecord(listOf("a", "1", null)) }

        assertEquals(first.hex(), second.hex())
        assertEquals(64, first.hex().length)
    }

    @Test
    fun `digest changes when any field changes`() {
        val base = BackupDigest().apply { addRecord(listOf("a", "1")) }.hex()
        val otherValue = BackupDigest().apply { addRecord(listOf("a", "2")) }.hex()
        val otherNull = BackupDigest().apply { addRecord(listOf("a", null)) }.hex()
        val emptyString = BackupDigest().apply { addRecord(listOf("a", "")) }.hex()

        assertNotEquals(base, otherValue)
        assertNotEquals(base, otherNull)
        assertNotEquals(otherNull, emptyString)
    }

    @Test
    fun `digest is delimiter safe`() {
        val joined = BackupDigest().apply { addRecord(listOf("ab", "c")) }.hex()
        val split = BackupDigest().apply { addRecord(listOf("a", "bc")) }.hex()

        assertNotEquals(joined, split)
    }

    @Test
    fun `schema version stays independent from database version`() {
        assertEquals(2, BackupProtocol.SCHEMA_VERSION)
        assertEquals("speakenglish.backup", BackupProtocol.FORMAT)
    }
}