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
            if (matches.isEmpty()) return UNBOUND
            val binding = matches.entries.singleOrNull() ?: return UNKNOWN
            if (!binding.value.equals(source.key, true)) return ALTERNATE
            if (inventory == null) return NOT_CHECKED
            val installed = inventory[binding.key]?.version ?: return MISSING
            if (!numeric.matches(installed) || !numeric.matches(tag)) return UNKNOWN
            if (!VersionMath.versionsReconcilable(installed, tag)) return UNKNOWN
            val comparison = VersionMath.compareVersions(installed, tag)
            return when {
                comparison > 0 -> NEWER_LOCAL
                comparison < 0 -> UPDATE
                else -> CURRENT
            }
        }
    }
}
