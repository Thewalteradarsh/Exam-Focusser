package com.regainclone.focus.engine.algorithms

/**
 * Multi-pattern finite automaton (Aho-Corasick) for O(n + z) scanning
 * of keywords, adult-filter patterns, distracting URLs, and channel names.
 */
class AhoCorasickMatcher(patterns: Collection<String>) {

    data class Match(
        val pattern: String,
        val startIndex: Int,
        val endIndex: Int
    )

    private class TrieNode {
        val children = HashMap<Char, TrieNode>(4)
        var fail: TrieNode? = null
        val outputs = ArrayList<String>(1)
    }

    private val root = TrieNode()

    init {
        buildAutomaton(patterns)
    }

    private fun buildAutomaton(patterns: Collection<String>) {
        for (raw in patterns) {
            val pattern = raw.trim().lowercase()
            if (pattern.isEmpty()) continue
            var node = root
            for (ch in pattern) {
                node = node.children.getOrPut(ch) { TrieNode() }
            }
            if (!node.outputs.contains(pattern)) {
                node.outputs.add(pattern)
            }
        }

        val queue = ArrayDeque<TrieNode>()
        root.fail = root
        for (child in root.children.values) {
            child.fail = root
            queue.addLast(child)
        }

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            for ((ch, child) in current.children) {
                var fallback = current.fail
                while (fallback != null && fallback !== root && !fallback.children.containsKey(ch)) {
                    fallback = fallback.fail
                }
                val failTarget = fallback?.children?.get(ch) ?: root
                child.fail = if (failTarget === child) root else failTarget
                if (child.fail!!.outputs.isNotEmpty()) {
                    for (out in child.fail!!.outputs) {
                        if (!child.outputs.contains(out)) {
                            child.outputs.add(out)
                        }
                    }
                }
                queue.addLast(child)
            }
        }
    }

    fun findMatches(text: CharSequence): List<Match> {
        if (text.isEmpty() || root.children.isEmpty()) return emptyList()
        val matches = ArrayList<Match>()
        var node = root

        for (i in text.indices) {
            val ch = text[i].lowercaseChar()
            while (node !== root && !node.children.containsKey(ch)) {
                node = node.fail ?: root
            }
            node = node.children[ch] ?: root
            if (node.outputs.isNotEmpty()) {
                for (pattern in node.outputs) {
                    val start = i - pattern.length + 1
                    matches.add(Match(pattern = pattern, startIndex = start, endIndex = i + 1))
                }
            }
        }
        return matches
    }

    fun containsAny(text: CharSequence): Boolean {
        if (text.isEmpty() || root.children.isEmpty()) return false
        var node = root
        for (i in text.indices) {
            val ch = text[i].lowercaseChar()
            while (node !== root && !node.children.containsKey(ch)) {
                node = node.fail ?: root
            }
            node = node.children[ch] ?: root
            if (node.outputs.isNotEmpty()) return true
        }
        return false
    }
}

/**
 * Reversed Domain Trie (e.g., m.instagram.com -> com -> instagram -> m)
 * providing O(L) subdomain-aware exact/suffix domain matching without false positives.
 */
class ReversedDomainTrie(domains: Collection<String> = emptyList()) {

    private class DomainNode {
        val children = HashMap<String, DomainNode>(4)
        var isTerminal: Boolean = false
        var matchedRule: String? = null
    }

    private val root = DomainNode()

    init {
        domains.forEach(::insert)
    }

    fun insert(rawDomain: String) {
        val host = extractHost(rawDomain)
        if (host.isEmpty()) return
        val reversedLabels = host.split('.').filter { it.isNotEmpty() }.asReversed()
        if (reversedLabels.isEmpty()) return

        var node = root
        for (label in reversedLabels) {
            node = node.children.getOrPut(label) { DomainNode() }
        }
        node.isTerminal = true
        node.matchedRule = host
    }

    fun isEmpty(): Boolean = root.children.isEmpty()

    /**
     * Returns the matched rule domain (e.g., "instagram.com") if [rawUrlOrDomain]
     * matches the exact domain or any subdomain in O(L) label steps.
     */
    fun findMatchingRule(rawUrlOrDomain: String): String? {
        val host = extractHost(rawUrlOrDomain)
        if (host.isEmpty()) return null
        val reversedLabels = host.split('.').filter { it.isNotEmpty() }.asReversed()
        if (reversedLabels.isEmpty()) return null

        var node = root
        var deepestMatch: String? = null
        for (label in reversedLabels) {
            node = node.children[label] ?: break
            if (node.isTerminal) {
                deepestMatch = node.matchedRule
            }
        }
        return deepestMatch
    }

    fun matches(rawUrlOrDomain: String): Boolean = findMatchingRule(rawUrlOrDomain) != null

    companion object {
        fun extractHost(rawUrlOrDomain: String): String {
            val cleaned = rawUrlOrDomain.trim().lowercase()
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore('#')
                .substringBefore(':')
                .trim('.')
            return if (cleaned.startsWith("www.")) cleaned.removePrefix("www.") else cleaned
        }
    }
}

