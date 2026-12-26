package zed.rainxch.core.data.services.external

import zed.rainxch.core.domain.utils.VersionMath

enum class BoundVersion {
    UNBOUND,
    ALTERNATE,
    NOT_CHECKED,
    MISSING,
    UNKNOWN,
    CURRENT,
    NEWER_LOCAL,
    UPDATE,
    ;

    companion object {
        private val numeric = Regex("[vV]?[0-9]{1,9}(?:[.][0-9]{1,9}){1,3}")

        fun alreadyBound(
            project: String,
            draft: String? = null,
            bindings: Map<String, String> = WindowsInventory.bindings(),
            saved: List<String> = SetupList.current().rows,
        ): Boolean {
            val key = "github:" + project.lowercase()
            val aliases = mutableSetOf(key)
            for (row in saved + listOfNotNull(draft)) {
                val sources = row.split(" | ").drop(1).map { it.lowercase() }
                if (key in sources) aliases.addAll(sources)
            }
            return bindings.values.any { it.lowercase() in aliases }
        }

        fun compare(
            row: String,
            source: WindowsSource,
            bindings: Map<String, String>,
            inventory: Map<String, WindowsInventory>?,
            tag: String,
        ): BoundVersion {
            val ids = row.split(" | ").drop(1).map { it.lowercase() }.toSet()
            val matches = bindings.filterValues { it.lowercase() in ids }
            val binding = matches.entries.singleOrNull()
            val installed = binding?.let { inventory?.get(it.key)?.version }
            return when {
                matches.isEmpty() -> UNBOUND
                binding == null -> UNKNOWN
                !binding.value.equals(source.key, true) -> ALTERNATE
                inventory == null -> NOT_CHECKED
                installed == null -> MISSING
                !numeric.matches(installed) || !numeric.matches(tag) -> UNKNOWN
                !VersionMath.versionsReconcilable(installed, tag) -> UNKNOWN
                else -> relative(installed, tag)
            }
        }

        private fun relative(
            installed: String,
            tag: String,
        ): BoundVersion =
            when (VersionMath.compareVersions(installed, tag)) {
                0 -> CURRENT
                in 1..Int.MAX_VALUE -> NEWER_LOCAL
                else -> UPDATE
            }
    }
}
