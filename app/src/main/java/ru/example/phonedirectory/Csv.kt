package ru.example.phonedirectory

object Csv {
    val header = listOf(
        "Фамилия", "Имя", "Отчество",
        "Телефон 1", "Телефон 2", "Телефон 3", "Телефон 4", "Телефон 5",
        "Населённый пункт", "Улица", "Дом / корпус / квартира"
    )

    fun toCsv(contacts: List<Contact>): String {
        val sb = StringBuilder()
        sb.append(rowToString(header))
        sb.append("\n")
        contacts.forEach { c ->
            sb.append(rowToString(c.toList()))
            sb.append("\n")
        }
        return sb.toString()
    }

    private fun rowToString(row: List<String>): String =
        row.joinToString(";") { cell ->
            if (cell.contains(';') || cell.contains('"') || cell.contains('\n') || cell.contains('\r')) {
                "\"" + cell.replace("\"", "\"\"") + "\""
            } else cell
        }

    fun parse(text: String): List<List<String>> {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: return emptyList()
        val sep = if (firstLine.count { it == ';' } > firstLine.count { it == ',' }) ';' else ','
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes -> when {
                    c == '"' && i + 1 < text.length && text[i + 1] == '"' -> { cur.append('"'); i++ }
                    c == '"' -> inQuotes = false
                    else -> cur.append(c)
                }
                c == '"' -> inQuotes = true
                c == sep -> { row.add(cur.toString()); cur.clear() }
                c == '\r' -> {
                    if (i + 1 < text.length && text[i + 1] == '\n') i++
                    row.add(cur.toString()); cur.clear()
                    rows.add(row.toList()); row.clear()
                }
                c == '\n' -> {
                    row.add(cur.toString()); cur.clear()
                    rows.add(row.toList()); row.clear()
                }
                else -> cur.append(c)
            }
            i++
        }
        if (cur.isNotEmpty() || row.isNotEmpty()) {
            row.add(cur.toString())
            rows.add(row.toList())
        }
        return rows
    }

    fun parseContacts(text: String): List<Contact> {
        val rows = parse(text)
        if (rows.isEmpty()) return emptyList()

        val first = rows.first().map { it.trim().lowercase() }
        val hasHeader = first.any { it.contains("фамили") }

        val map: List<Int> = if (hasHeader) {
            header.map { h ->
                val key = h.lowercase()
                val exact = first.indexOfFirst { it == key }
                if (exact >= 0) exact else first.indexOfFirst { it.contains(key) }
            }
        } else {
            header.indices.toList()
        }

        val dataRows = if (hasHeader) rows.drop(1) else rows
        var id = 0L
        return dataRows.mapNotNull { row ->
            if (row.all { it.isBlank() }) return@mapNotNull null
            val values = map.map { col -> row.getOrNull(col)?.trim() ?: "" }
            contactFrom(++id, values)
        }
    }
}
