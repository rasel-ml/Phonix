package app.mrm.phonix.lib.util

/**
 * Builds a `WHERE` clause out of several conditions joined with AND.
 *
 * Anything that comes from the user must go through [addArgument], which keeps the value out of
 * the SQL text and returns it separately in [args] (use it as the query's `selectionArgs`).
 */
open class SelectionBuilder {
    private val selections = arrayListOf<String>()
    private val arguments = arrayListOf<String>()

    /** `key = value` for a numeric value (ids) */
    fun addSelection(key: String, value: Long?) = this.also {
        value?.let { selections.add("$key = $it") }
    }

    fun addNotNull(key: String) = this.also {
        selections.add("$key IS NOT NULL")
    }

    /** a fixed condition written in code; never put user input in it */
    fun addString(string: String) = this.also {
        selections.add(string)
    }

    /** a condition with `?` placeholders and the values that go in them */
    fun addArgument(condition: String, vararg values: String) = this.also {
        selections.add(condition)
        arguments.addAll(values)
    }

    fun build() = selections.joinToString(" AND ")

    val args: Array<String>?
        get() = arguments.takeIf { it.isNotEmpty() }?.toTypedArray()
}
