package com.example.comnhalacanh.ui.discover

import com.example.comnhalacanh.domain.model.RecipeDetail
import com.example.comnhalacanh.domain.model.RecipePage
import com.example.comnhalacanh.domain.model.RecipeSearchScope
import com.example.comnhalacanh.domain.model.RecipeSummary
import com.example.comnhalacanh.ui.home.normalizeSearch
import java.text.Normalizer

internal object LocalRecipeSearchMatcher {

    private data class SeqMatch(
        val tier: Int,
        val accentPenalty: Int,
        val spanGap: Int,
        val firstPos: Int,
        val unmatchedTokens: Int,
    ) : Comparable<SeqMatch> {
        override fun compareTo(other: SeqMatch): Int = compareValuesBy(
            this,
            other,
            SeqMatch::tier,
            SeqMatch::accentPenalty,
            SeqMatch::spanGap,
            SeqMatch::firstPos,
            SeqMatch::unmatchedTokens,
        )
    }

    private data class RankKey(
        val scope: String,
        val matchKind: Int,
        val tier: Int,
        val contextPenalty: Int,
        val accentPenalty: Int,
        val rolePriority: Int,
        val spanGap: Int,
        val firstPos: Int,
        val unmatchedTokens: Int,
        val bookmarkIndex: Int,
        val recipeId: String,
    ) : Comparable<RankKey> {
        override fun compareTo(other: RankKey): Int = compareValuesBy(
            this,
            other,
            { if (it.scope == RecipeSearchScope.Ingredient.apiValue) 1 else 0 },
            RankKey::matchKind,
            { if (it.tier == 0) 0 else 1 },
            RankKey::contextPenalty,
            RankKey::tier,
            RankKey::accentPenalty,
            RankKey::rolePriority,
            RankKey::spanGap,
            RankKey::firstPos,
            RankKey::unmatchedTokens,
            RankKey::bookmarkIndex,
            RankKey::recipeId,
        )

        fun encode(): String {
            val scopeOrd = if (scope == RecipeSearchScope.Ingredient.apiValue) 1 else 0
            val exactOrd = if (tier == 0) 0 else 1
            return buildString {
                append(scopeOrd)
                append('|').append(matchKind.coerceIn(0, 99).toString().padStart(2, '0'))
                append('|').append(exactOrd)
                append('|').append(contextPenalty.coerceIn(0, 99).toString().padStart(2, '0'))
                append('|').append(tier.coerceIn(0, 99).toString().padStart(2, '0'))
                append('|').append(accentPenalty.coerceIn(0, 99).toString().padStart(2, '0'))
                append('|').append(rolePriority.coerceIn(0, 99).toString().padStart(2, '0'))
                append('|').append(spanGap.coerceIn(0, 9999).toString().padStart(4, '0'))
                append('|').append(firstPos.coerceIn(0, 9999).toString().padStart(4, '0'))
                append('|').append(unmatchedTokens.coerceIn(0, 9999).toString().padStart(4, '0'))
                append('|').append(bookmarkIndex.coerceAtLeast(0).toString().padStart(11, '0'))
                append('|').append(recipeId)
            }
        }
    }

    private data class CulinaryHint(val partnerFolded: String, val preferredRaw: Set<String>)

    private val culinaryHints: Map<String, List<CulinaryHint>> = mapOf(
        "ca" to listOf(
            CulinaryHint("kho", setOf("cá")),
            CulinaryHint("chua", setOf("cà")),
            CulinaryHint("tim", setOf("cà")),
            CulinaryHint("loc", setOf("cá")),
            CulinaryHint("ro", setOf("cá")),
        ),
        "bo" to listOf(
            CulinaryHint("kho", setOf("bò")),
            CulinaryHint("xao", setOf("bò")),
        ),
        "dua" to listOf(
            CulinaryHint("nuoc", setOf("dừa")),
            CulinaryHint("leo", setOf("dưa")),
            CulinaryHint("chuot", setOf("dưa")),
        ),
        "nuoc" to listOf(CulinaryHint("dua", setOf("nước"))),
        "dau" to listOf(
            CulinaryHint("hu", setOf("đậu")),
            CulinaryHint("phu", setOf("đậu")),
        ),
        "hu" to listOf(CulinaryHint("dau", setOf("hũ", "hủ"))),
        "kho" to listOf(CulinaryHint("qua", setOf("khổ"))),
    )

    private fun tokenize(input: String): List<SearchToken> {
        val nfc = Normalizer.normalize(input.trim(), Normalizer.Form.NFC)
        if (nfc.isEmpty()) return emptyList()
        val cleaned = buildString(nfc.length) {
            for (ch in nfc) {
                if (ch.isLetterOrDigit() || Character.getType(ch) == Character.NON_SPACING_MARK.toInt()) {
                    append(ch.lowercaseChar())
                } else {
                    append(' ')
                }
            }
        }
        return cleaned.split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .map { raw ->
                val folded = normalizeSearch(raw)
                SearchToken(raw = raw, folded = folded, hasAccent = raw != folded)
            }
            .filter { it.folded.isNotEmpty() }
    }

    private fun deduplicate(tokens: List<SearchToken>): List<SearchToken> {
        if (tokens.size <= 1) return tokens
        val seen = HashSet<Pair<String, Boolean>>(tokens.size)
        val out = ArrayList<SearchToken>(tokens.size)
        for (i in tokens.indices) {
            val t = tokens[i]
            if (t.folded == "khong" && i + 1 < tokens.size) {
                val nextKey = tokens[i + 1].raw to true
                if (nextKey in seen) continue
                out.add(t)
                continue
            }
            val negated = i > 0 && tokens[i - 1].folded == "khong"
            val key = t.raw to negated
            if (seen.add(key)) {
                out.add(t)
            }
        }
        return out
    }

    private fun isDirectlyNegated(targetTokens: List<SearchToken>, idx: Int): Boolean =
        idx > 0 && idx < targetTokens.size && targetTokens[idx - 1].raw == "không"

    private fun isQueryTokenNegated(queryTokens: List<SearchToken>, idx: Int): Boolean =
        idx > 0 && idx < queryTokens.size && queryTokens[idx - 1].folded == "khong"

    private fun matchToken(
        query: SearchToken,
        target: SearchToken,
        allowContextualPhrase: Boolean,
        queryTokens: List<SearchToken> = emptyList(),
        targetTokens: List<SearchToken> = emptyList(),
        qi: Int = -1,
        ti: Int = -1,
    ): Pair<Boolean, Boolean> {
        // Direct negation guard: a target token immediately preceded by "không"
        // must match a query token immediately preceded by "không"/"khong", and vice versa.
        if (ti >= 0 && isDirectlyNegated(targetTokens, ti) != isQueryTokenNegated(queryTokens, qi)) {
            return false to false
        }
        if (query.hasAccent) return (target.raw == query.raw) to (target.raw == query.raw)
        // When the query contains unaccented "kho qua" adjacently, never let "qua"
        // match accented "quả"/"quà"/etc., and exclude temporal "kho qua đêm" unless
        // the query itself carries accents or "dem".
        if (query.raw == "qua" && qi > 0 && qi < queryTokens.size && queryTokens[qi - 1].raw == "kho") {
            if (target.raw == "qua") {
                val queryIsOvernight = qi + 1 < queryTokens.size && queryTokens[qi + 1].folded == "dem"
                if (queryTokens.none { it.hasAccent } && !queryIsOvernight &&
                    ti > 0 && ti + 1 < targetTokens.size &&
                    targetTokens[ti - 1].raw == "kho" && targetTokens[ti + 1].folded == "dem"
                ) {
                    return false to false
                }
                return true to true
            }
            return false to false
        }
        if (query.raw == "kho") {
            if (target.raw == "kho") return true to true
            if (allowContextualPhrase) {
                if (target.raw == "khổ") {
                    if (qi >= 0 && ti >= 0 && targetTokens.isNotEmpty()) {
                        val ok = qi + 1 < queryTokens.size && queryTokens[qi + 1].raw == "qua" &&
                            ti + 1 < targetTokens.size && targetTokens[ti + 1].raw == "qua"
                        return if (ok) true to false else false to false
                    }
                    val ok = (0 until queryTokens.size - 1).any { i ->
                        queryTokens[i].raw == "kho" && queryTokens[i + 1].raw == "qua"
                    }
                    return if (ok) true to false else false to false
                }
                if (target.raw == "khô") {
                    if (queryTokens.any { it.hasAccent } || targetTokens.isEmpty() || qi < 0 || ti < 0) {
                        return false to false
                    }
                    if (qi + 1 < queryTokens.size && ti + 1 < targetTokens.size &&
                        targetTokens[ti + 1].folded == queryTokens[qi + 1].folded
                    ) {
                        return true to false
                    }
                    if (queryTokens.size >= 3 && qi > 0 && ti > 0 &&
                        targetTokens[ti - 1].folded == queryTokens[qi - 1].folded
                    ) {
                        return true to false
                    }
                    if (queryTokens.size >= 3 && qi == 0 && ti > 0 &&
                        targetTokens[ti - 1].folded == queryTokens[1].folded
                    ) {
                        return true to false
                    }
                    return false to false
                }
            }
            return false to false
        }
        return if (target.folded == query.folded) true to (target.raw == query.raw) else false to false
    }

    private fun rolePriority(role: String): Int = when (role) {
        "main" -> 0
        "required_seasoning" -> 1
        "to_taste" -> 2
        "optional" -> 3
        else -> 4
    }

    private fun contextPenalty(queryTokens: List<SearchToken>, targetTokens: List<SearchToken>, allowContextualPhrase: Boolean): Int {
        if (queryTokens.size < 2 || queryTokens.any { it.hasAccent }) return 0
        val foldedSet = queryTokens.map { it.folded }.toSet()
        var penalty = 0
        for ((qi, qt) in queryTokens.withIndex()) {
            val preferred = culinaryHints[qt.folded]?.firstOrNull { it.partnerFolded in foldedSet }?.preferredRaw ?: continue
            val hit = targetTokens.withIndex().any { (ti, tt) ->
                val (m, _) = matchToken(qt, tt, allowContextualPhrase, queryTokens, targetTokens, qi, ti)
                m && tt.raw in preferred
            }
            if (!hit) penalty++
        }
        return penalty
    }

    private fun matchSequence(queryTokens: List<SearchToken>, targetTokens: List<SearchToken>, allowContextualPhrase: Boolean): SeqMatch? {
        val qn = queryTokens.size
        val tn = targetTokens.size
        if (qn == 0 || tn < qn) return null

        val cands = Array(qn) { qi ->
            val list = ArrayList<Pair<Int, Boolean>>()
            for (ti in 0 until tn) {
                val (m, exact) = matchToken(queryTokens[qi], targetTokens[ti], allowContextualPhrase, queryTokens, targetTokens, qi, ti)
                if (m) list.add(ti to exact)
            }
            if (list.isEmpty()) return null
            list
        }
        val unmatched = tn - qn

        // Tier 0 (exact), Tier 1 (prefix phrase), Tier 2 (contiguous phrase).
        var bestPhrase: SeqMatch? = null
        for (start in 0..(tn - qn)) {
            var penalty = 0
            var ok = true
            for (qi in 0 until qn) {
                val (m, exact) = matchToken(queryTokens[qi], targetTokens[start + qi], allowContextualPhrase, queryTokens, targetTokens, qi, start + qi)
                if (!m) {
                    ok = false
                    break
                }
                if (!exact) penalty++
            }
            if (!ok) continue
            val tier = when {
                tn == qn -> 0
                start == 0 -> 1
                else -> 2
            }
            val cand = SeqMatch(tier = tier, accentPenalty = penalty, spanGap = 0, firstPos = start, unmatchedTokens = unmatched)
            if (bestPhrase == null || cand < bestPhrase) bestPhrase = cand
        }
        if (bestPhrase != null) return bestPhrase

        // Tier 3: in-order subsequence.
        var bestOrdered: SeqMatch? = null
        var visited = 0
        fun dfsOrdered(qi: Int, prevPos: Int, firstPos: Int, penalty: Int) {
            if (visited++ >= 256) return
            if (qi == qn) {
                val gap = (prevPos - firstPos) - (qn - 1)
                val cand = SeqMatch(tier = 3, accentPenalty = penalty, spanGap = gap, firstPos = firstPos, unmatchedTokens = unmatched)
                if (bestOrdered == null || cand < bestOrdered!!) bestOrdered = cand
                return
            }
            for ((pos, exact) in cands[qi]) {
                if (qi > 0 && pos <= prevPos) continue
                dfsOrdered(qi + 1, pos, if (qi == 0) pos else firstPos, penalty + if (exact) 0 else 1)
            }
        }
        dfsOrdered(0, -1, 0, 0)
        if (bestOrdered != null) return bestOrdered

        // Tier 4: unordered distinct tokens.
        val used = BooleanArray(tn)
        val order = (0 until qn).sortedBy { cands[it].size }
        var bestUnordered: SeqMatch? = null
        visited = 0
        fun dfsUnordered(idx: Int, minPos: Int, maxPos: Int, penalty: Int) {
            if (visited++ >= 256) return
            if (idx == qn) {
                val gap = ((maxPos - minPos) - (qn - 1)).coerceAtLeast(0)
                val cand = SeqMatch(tier = 4, accentPenalty = penalty, spanGap = gap, firstPos = minPos, unmatchedTokens = unmatched)
                if (bestUnordered == null || cand < bestUnordered!!) bestUnordered = cand
                return
            }
            for ((pos, exact) in cands[order[idx]]) {
                if (used[pos]) continue
                used[pos] = true
                val lo = if (idx == 0) pos else minOf(minPos, pos)
                val hi = if (idx == 0) pos else maxOf(maxPos, pos)
                dfsUnordered(idx + 1, lo, hi, penalty + if (exact) 0 else 1)
                used[pos] = false
            }
        }
        dfsUnordered(0, 0, 0, 0)
        return bestUnordered
    }

    private fun runPass(
        details: List<RecipeDetail>,
        queryTokens: List<SearchToken>,
        scope: RecipeSearchScope,
        allowContextualPhrase: Boolean,
        stagePrefix: String,
    ): Triple<List<RecipeSummary>, String?, String?> {
        if (scope == RecipeSearchScope.Title || scope == RecipeSearchScope.Auto) {
            val titleMatches = ArrayList<Pair<RecipeSummary, RankKey>>()
            details.forEachIndexed { idx, detail ->
                val titleTokens = tokenize(detail.title)
                val m = matchSequence(queryTokens, titleTokens, allowContextualPhrase) ?: return@forEachIndexed
                val rank = RankKey(
                    scope = RecipeSearchScope.Title.apiValue,
                    matchKind = 0,
                    tier = m.tier,
                    contextPenalty = contextPenalty(queryTokens, titleTokens, allowContextualPhrase),
                    accentPenalty = m.accentPenalty,
                    rolePriority = 0,
                    spanGap = m.spanGap,
                    firstPos = m.firstPos,
                    unmatchedTokens = m.unmatchedTokens,
                    bookmarkIndex = idx,
                    recipeId = detail.id,
                )
                titleMatches.add(detail.toSummary().copy(rankKey = rank.encode()) to rank)
            }
            if (titleMatches.isNotEmpty() || scope == RecipeSearchScope.Title) {
                val sorted = titleMatches.sortedBy { it.second }.map { it.first }
                return Triple(
                    sorted,
                    if (sorted.isNotEmpty()) RecipeSearchScope.Title.apiValue else null,
                    if (sorted.isNotEmpty()) "${stagePrefix}_title" else null,
                )
            }
        }

        val allowMulti = scope == RecipeSearchScope.Ingredient
        val ingMatches = ArrayList<Pair<RecipeSummary, RankKey>>()
        details.forEachIndexed { idx, detail ->
            val terms = detail.ingredients.map { tokenize(it.displayName) to rolePriority(it.role) }.filter { it.first.isNotEmpty() }
            var best: RankKey? = null
            for ((tokens, rp) in terms) {
                val m = matchSequence(queryTokens, tokens, allowContextualPhrase) ?: continue
                val cand = RankKey(
                    scope = RecipeSearchScope.Ingredient.apiValue,
                    matchKind = 0,
                    tier = m.tier,
                    contextPenalty = contextPenalty(queryTokens, tokens, allowContextualPhrase),
                    accentPenalty = m.accentPenalty,
                    rolePriority = rp,
                    spanGap = m.spanGap,
                    firstPos = m.firstPos,
                    unmatchedTokens = m.unmatchedTokens,
                    bookmarkIndex = idx,
                    recipeId = detail.id,
                )
                if (best == null || cand < best) best = cand
            }
            if (best == null && allowMulti) {
                var totalPenalty = 0
                var worstRole = 0
                var allMatched = true
                for ((qi, qt) in queryTokens.withIndex()) {
                    var found = false
                    var bestP = 1
                    var bestR = 4
                    for ((tokens, rp) in terms) {
                        for ((ti, tt) in tokens.withIndex()) {
                            val (m, exact) = matchToken(qt, tt, allowContextualPhrase, queryTokens, tokens, qi, ti)
                            if (!m) continue
                            val p = if (exact) 0 else 1
                            if (!found || p < bestP || (p == bestP && rp < bestR)) {
                                found = true
                                bestP = p
                                bestR = rp
                            }
                        }
                    }
                    if (!found) {
                        allMatched = false
                        break
                    }
                    totalPenalty += bestP
                    if (bestR > worstRole) worstRole = bestR
                }
                if (allMatched) {
                    best = RankKey(
                        scope = RecipeSearchScope.Ingredient.apiValue,
                        matchKind = 1,
                        tier = 5,
                        contextPenalty = 0,
                        accentPenalty = totalPenalty,
                        rolePriority = worstRole,
                        spanGap = 0,
                        firstPos = 0,
                        unmatchedTokens = (terms.size - queryTokens.size).coerceAtLeast(0),
                        bookmarkIndex = idx,
                        recipeId = detail.id,
                    )
                }
            }
            if (best != null) {
                ingMatches.add(detail.toSummary().copy(rankKey = best.encode()) to best)
            }
        }
        val sorted = ingMatches.sortedBy { it.second }.map { it.first }
        return Triple(
            sorted,
            if (sorted.isNotEmpty()) RecipeSearchScope.Ingredient.apiValue else null,
            if (sorted.isNotEmpty()) "${stagePrefix}_ingredient" else null,
        )
    }

    fun search(
        details: List<RecipeDetail>,
        query: String,
        scope: RecipeSearchScope = RecipeSearchScope.Auto,
    ): RecipePage {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return RecipePage(items = details.map { it.toSummary() }, total = details.size)
        }
        val queryTokens = deduplicate(tokenize(query))
        if (queryTokens.isEmpty()) {
            return RecipePage(items = emptyList(), total = 0)
        }

        // Single unified pass: contextual phrase, accent, and negation rules are already
        // enforced in runPass, so repeating the identical scan when empty was redundant.
        val (primaryItems, primaryScope, primaryStage) = runPass(details, queryTokens, scope, allowContextualPhrase = true, stagePrefix = "strict")
        if (primaryItems.isNotEmpty()) {
            return RecipePage(items = primaryItems, total = primaryItems.size, matchedScope = primaryScope, matchStage = primaryStage)
        }
        return RecipePage(items = emptyList(), total = 0)
    }

    /**
     * Searches a mixed offline set where some saved recipes have full [RecipeDetail]
     * (title + ingredients) and others only have [RecipeSummary] (title only; never
     * description/summary). Follows identical token, accent, context, and stage rules.
     */
    fun searchMixed(
        summaries: List<RecipeSummary>,
        detailsById: Map<String, RecipeDetail>,
        query: String,
        scope: RecipeSearchScope = RecipeSearchScope.Auto,
    ): RecipePage {
        val pseudoDetails = summaries.map { summary ->
            detailsById[summary.id] ?: RecipeDetail(
                id = summary.id,
                title = summary.title,
                summary = "",
                category = summary.category,
                difficulty = summary.difficulty,
                spiceLevel = summary.spiceLevel,
                totalMinutes = summary.totalMinutes,
                defaultServings = summary.defaultServings,
                selectedServings = summary.defaultServings,
                imageUrl = summary.imageUrl,
                source = summary.source,
                tags = summary.tags,
                sourceCategory = summary.sourceCategory,
            )
        }
        return search(pseudoDetails, query, scope)
    }
}
