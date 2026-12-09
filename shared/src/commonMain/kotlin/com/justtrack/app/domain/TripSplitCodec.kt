package com.justtrack.app.domain

enum class TripSplitMode(val label: String) {
    EQUAL("Equal"),
    FULL_FOR_THEM("Full for them"),
    CUSTOM("Custom"),
}

object TripSplitCodec {

    fun encodeShares(shares: Map<String, Long>): String? {
        val cleaned = shares.entries
            .mapNotNull { (name, minor) ->
                val cleanName = name.trim().replace(";", " ").replace("=", " ")
                if (cleanName.isNotEmpty() && minor > 0L) cleanName to minor else null
            }
        if (cleaned.isEmpty()) return null
        return cleaned.joinToString(";") { (name, minor) -> "$name=$minor" }
    }

    fun decodeShares(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(";")
            .mapNotNull { part ->
                val idx = part.lastIndexOf('=')
                if (idx <= 0 || idx >= part.length - 1) return@mapNotNull null
                val name = part.substring(0, idx).trim()
                val minor = part.substring(idx + 1).trim().toLongOrNull()
                if (name.isNotEmpty() && minor != null && minor > 0L) name to minor else null
            }
            .toMap()
    }

    /**
     * Computes equal split shares. When [includeSelf] is true, divides among (members.size + 1).
     * Returns (totalOwedToYouMinor, perMemberShares).
     */
    fun computeEqualShares(
        totalMinor: Long,
        members: List<String>,
        includeSelf: Boolean = true,
    ): Pair<Long, Map<String, Long>> {
        val cleanMembers = members.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        if (totalMinor <= 0L || cleanMembers.isEmpty()) return 0L to emptyMap()
        val divisor = if (includeSelf) cleanMembers.size + 1 else cleanMembers.size
        val base = totalMinor / divisor
        val remainder = totalMinor % divisor
        val map = linkedMapOf<String, Long>()
        if (includeSelf) {
            // Remainder is distributed to friends only after your base share, or if not includeSelf from idx 0
            cleanMembers.forEachIndexed { idx, name ->
                val extra = if (idx < remainder) 1L else 0L
                map[name] = base + extra
            }
        } else {
            cleanMembers.forEachIndexed { idx, name ->
                val extra = if (idx < remainder) 1L else 0L
                map[name] = base + extra
            }
        }
        val owed = map.values.sum().coerceAtMost(totalMinor)
        return owed to map
    }
}
