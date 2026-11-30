package com.example.core

import com.example.data.model.AgentRole
import com.example.data.model.KnowledgeDoc
import com.example.data.model.UserProfile

data class RagAugmentedPrompt(
    val systemPrompt: String,
    val matchedSources: List<KnowledgeDoc>
)

object RagContextBuilder {
    private val tokenSplitRegex = Regex("[^\\p{L}\\p{N}]+")

    fun build(
        query: String,
        agentRole: AgentRole,
        profile: UserProfile?,
        knowledgeDocs: List<KnowledgeDoc>,
        ragEnabled: Boolean,
        maxSources: Int = 3
    ): RagAugmentedPrompt {
        val matched = if (ragEnabled) {
            retrieveTopDocs(query, knowledgeDocs, maxSources)
        } else {
            emptyList()
        }

        val sb = StringBuilder()
        sb.appendLine(agentRole.systemDirective)

        if (profile != null) {
            val profileLines = buildList {
                if (profile.displayName.isNotBlank()) add("User Name: ${profile.displayName}")
                if (profile.roleTitle.isNotBlank()) add("Role: ${profile.roleTitle}")
                if (profile.preferredLanguage.isNotBlank() && profile.preferredLanguage != "Auto") {
                    add("Preferred Language: ${profile.preferredLanguage}")
                }
                if (profile.customInstructions.isNotBlank()) {
                    add("Custom Instructions: ${profile.customInstructions}")
                }
            }
            if (profileLines.isNotEmpty()) {
                sb.appendLine()
                sb.appendLine("### Long-Term User Profile")
                profileLines.forEach { sb.appendLine("- $it") }
            }
        }

        if (matched.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("### Grounded Knowledge Base Context (RAG)")
            sb.appendLine("Use the following user knowledge base excerpts when relevant and cite their titles:")
            matched.forEachIndexed { index, doc ->
                val excerpt = doc.content.take(1800)
                sb.appendLine("[${index + 1}] ${doc.title} (${doc.category})")
                sb.appendLine(excerpt)
                sb.appendLine()
            }
        }

        return RagAugmentedPrompt(
            systemPrompt = sb.toString().trim(),
            matchedSources = matched
        )
    }

    private fun retrieveTopDocs(
        query: String,
        docs: List<KnowledgeDoc>,
        limit: Int
    ): List<KnowledgeDoc> {
        val activeDocs = docs.filter { it.active && it.content.isNotBlank() }
        if (activeDocs.isEmpty()) return emptyList()

        val queryTokens = tokenize(query)
        if (queryTokens.isEmpty()) {
            return activeDocs.take(limit)
        }

        val scored = activeDocs.map { doc ->
            val titleTokens = tokenize(doc.title)
            val tagTokens = doc.tags.flatMap { tokenize(it) }.toSet()
            val bodyLower = doc.content.lowercase()

            var score = 0.0
            for (token in queryTokens) {
                if (token in titleTokens) score += 4.0
                if (token in tagTokens) score += 3.0
                if (bodyLower.contains(token)) score += 1.5
            }
            doc to score
        }.filter { it.second > 0.0 }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }

        return scored
    }

    private fun tokenize(text: String): Set<String> =
        text.lowercase()
            .split(tokenSplitRegex)
            .filter { it.length >= 2 }
            .toSet()
}
