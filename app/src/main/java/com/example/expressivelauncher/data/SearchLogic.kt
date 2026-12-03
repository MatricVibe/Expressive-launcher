package com.example.expressivelauncher.data

internal class AppSearchTerms(name: String, packageName: String) {
    val words = name.split(' ', '-', '_', '.').filter { it.isNotEmpty() }
    val initials = buildString(words.size) { for (word in words) append(word[0]) }
    val packageKey = packageName.lowercase()
}

/** Нечёткий поиск по приложениям: префикс > начало слова > подстрока > инициалы. */
object SearchLogic {
    private val byScoreAndName = compareByDescending<Pair<AppInfo, Int>> { it.second }.thenBy { it.first.sortKey }

    fun searchApps(apps: List<AppInfo>, query: String): List<AppInfo> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val matches = ArrayList<Pair<AppInfo, Int>>()
        for (app in apps) {
            val score = score(app, q)
            if (score > 0) matches.add(app to score)
        }
        matches.sortWith(byScoreAndName)
        return matches.map { it.first }
    }

    private fun score(app: AppInfo, q: String): Int {
        val name = app.sortKey
        if (name == q) return 100
        if (name.startsWith(q)) return 90
        val terms = app.searchTerms
        if (terms.words.any { it.startsWith(q) }) return 70
        if (name.contains(q)) return 50
        if (q.length >= 2 && terms.initials.startsWith(q)) return 40
        if (q.length >= 3 && terms.packageKey.contains(q)) return 20
        return 0
    }
}
