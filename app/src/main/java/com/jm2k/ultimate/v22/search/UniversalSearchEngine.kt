package com.jm2k.ultimate.v22.search

import com.jm2k.ultimate.v22.model.*

data class SearchHit(
    val category: String,
    val title: String,
    val detail: String
)

class UniversalSearchEngine {

    fun search(
        query: String,
        reports: Map<LibSlot, ElfLibraryReport>,
        features: List<DiscoveredGameFeature>,
        comparison: ThreeLibraryComparisonResult?
    ): List<SearchHit> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()

        val results = ArrayList<SearchHit>()

        features.filter { f ->
            f.name.contains(q, ignoreCase = true) ||
                f.domain.label.contains(q, ignoreCase = true) ||
                f.description.contains(q, ignoreCase = true) ||
                f.howItWorks.contains(q, ignoreCase = true) ||
                f.relatedFunctions.any { it.contains(q, ignoreCase = true) } ||
                f.dependencies.any { it.contains(q, ignoreCase = true) } ||
                f.evidence.any { it.contains(q, ignoreCase = true) }
        }.forEach { f ->
            results.add(
                SearchHit(
                    category = "Feature (${f.domain.label})",
                    title = f.name,
                    detail = "${f.availability.label} — ${f.description}"
                )
            )
        }

        reports.values.forEach { rep ->
            rep.symbols.filter { it.name.contains(q, ignoreCase = true) }.take(30).forEach { sym ->
                results.add(
                    SearchHit(
                        category = "Symbol (${rep.slot.label})",
                        title = sym.name,
                        detail = "Table: ${sym.table}, Value: 0x${sym.value.toString(16)}"
                    )
                )
            }
            rep.neededLibraries.filter { it.contains(q, ignoreCase = true) }.forEach { dep ->
                results.add(
                    SearchHit(
                        category = "Dependency (${rep.slot.label})",
                        title = dep,
                        detail = "DT_NEEDED in ${rep.fileName}"
                    )
                )
            }
            rep.sectionHeaders.filter { it.name.contains(q, ignoreCase = true) }.forEach { sec ->
                results.add(
                    SearchHit(
                        category = "Section (${rep.slot.label})",
                        title = sec.name,
                        detail = "Offset: 0x${sec.offset.toString(16)}, Size: ${sec.size} bytes"
                    )
                )
            }
        }

        comparison?.conflicts?.filter { c ->
            c.id.contains(q, ignoreCase = true) ||
                c.fileOffsetHex.contains(q, ignoreCase = true) ||
                c.affectedSection.contains(q, ignoreCase = true) ||
                c.relatedSymbol.contains(q, ignoreCase = true) ||
                c.explanation.contains(q, ignoreCase = true)
        }?.take(50)?.forEach { c ->
            results.add(
                SearchHit(
                    category = "Conflict (${c.pairMode.label})",
                    title = "${c.id} @ ${c.fileOffsetHex}",
                    detail = "${c.affectedSection} — ${c.explanation}"
                )
            )
        }

        return results
    }
}
