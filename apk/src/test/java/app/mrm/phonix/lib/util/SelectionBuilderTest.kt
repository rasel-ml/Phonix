package app.mrm.phonix.lib.util

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SelectionBuilderTest {
    @Test
    fun emptyBuilderHasNoSelection() {
        val builder = SelectionBuilder()
        assertEquals("", builder.build())
        assertNull(builder.args)
    }

    @Test
    fun conditionsAreJoinedWithAnd() {
        val builder = SelectionBuilder()
            .addNotNull("name")
            .addSelection("_id", 7L)
            .addSelection("other", null)
        assertEquals("name IS NOT NULL AND _id = 7", builder.build())
    }

    @Test
    fun userInputGoesToArgumentsNotToSql() {
        val evil = "x' OR '1'='1"
        val builder = SelectionBuilder()
            .addSelection("_id", 1L)
            .addArgument("(name LIKE ? OR number LIKE ?)", evil, evil)
        assertEquals("_id = 1 AND (name LIKE ? OR number LIKE ?)", builder.build())
        assertArrayEquals(arrayOf(evil, evil), builder.args)
    }
}
