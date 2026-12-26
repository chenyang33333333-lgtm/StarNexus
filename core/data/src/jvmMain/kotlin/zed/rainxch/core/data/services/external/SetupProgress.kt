package zed.rainxch.core.data.services.external

private const val MAX_BATCH = 20

class SetupProgress(list: SetupList) {
    private val choices = list.sourceChoices()
    private val owners = choices.associate { (row, source) -> source.identity to row }
    private val checked = mutableSetOf<String>()
    private val failures = mutableSetOf<String>()

    val total = list.rows.size
    val checkedCount get() = checked.size

    fun record(source: WindowsSource, state: SetupCheck.State) {
        val row = requireNotNull(owners[source.identity])
        checked.add(row)
        if (state == SetupCheck.State.FAILED) failures.add(source.identity) else failures.remove(source.identity)
    }

    fun remaining(): List<Pair<String, WindowsSource>> = choices.filterNot { it.first in checked }

    fun retry(): List<Pair<String, WindowsSource>> = choices.filter { it.second.identity in failures }

    fun primaryIndices(rows: List<Pair<String, WindowsSource>>): List<Int> =
        rows.indices.filter { index ->
            val (row, source) = rows[index]
            owners[source.identity] == row && row.split(" | ")[1] == source.key
        }.take(MAX_BATCH)
}
