package io.github.auborddulit.indiananotes.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VersionNotesTest {
    @Test
    fun `la plus haute version 1-x est retenue`() {
        assertEquals("1.3", plusHauteVersion1(listOf("0.2", "1.3")))
        assertEquals("1.10", plusHauteVersion1(listOf("0.2", "1.0", "1.10", "1.2", "2.0")))
        assertEquals("1.0", plusHauteVersion1(listOf("1")))
    }

    @Test
    fun `une app Notes trop ancienne n'a pas de version 1-x`() {
        assertNull(plusHauteVersion1(listOf("0.2")))
        assertNull(plusHauteVersion1(emptyList()))
        assertNull(plusHauteVersion1(listOf("", "abc")))
    }
}
