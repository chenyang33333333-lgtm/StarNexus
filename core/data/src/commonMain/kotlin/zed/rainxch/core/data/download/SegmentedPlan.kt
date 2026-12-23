package zed.rainxch.core.data.download

object SegmentedPlan {
    const val MIN_TOTAL_BYTES = 8L * 1024 * 1024
    const val MAX_SEGMENTS = 4
    private const val MIN_SEGMENT_BYTES = 2L * 1024 * 1024

    data class Span(
        val start: Long,
        val endInclusive: Long,
    ) {
        val length: Long get() = endInclusive - start + 1

        fun header(): String = "bytes=$start-$endInclusive"
    }

    fun plan(total: Long): List<Span>? {
        if (total < MIN_TOTAL_BYTES) return null
        val count = minOf(MAX_SEGMENTS, (total / MIN_SEGMENT_BYTES).toInt())
        if (count < 2) return null
        val base = total / count
        return (0 until count).map { index ->
            val start = index * base
            val end = if (index == count - 1) total - 1 else start + base - 1
            Span(start, end)
        }
    }
}
