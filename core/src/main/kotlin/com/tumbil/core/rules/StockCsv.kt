package com.tumbil.core.rules

import com.tumbil.core.model.ApplianceCategory
import com.tumbil.core.model.Money

/** One stock row from a CSV file. */
data class StockCsvRow(
    val id: String,
    val name: String,
    val category: ApplianceCategory,
    val purchase: Money,
    val price: Money?,
    val location: String,
    val serial: String,
)

/** The readable part of a stock CSV. */
data class StockCsvResult(val rows: List<StockCsvRow>, val skipped: Int)

/**
 * Reads the stock CSV the app exports (and spreadsheets produce).
 *
 * The first line is a header. A row that is too short or lacks an id or a name
 * is counted as skipped, never thrown.
 */
object StockCsv {

    /** Header of the stock export. */
    const val HEADER: String = "id,name,category,status,purchase,price,location,serial"

    /** Parses [text] into rows. */
    fun parse(text: String): StockCsvResult {
        val lines = text.lineSequence().filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return StockCsvResult(emptyList(), 0)
        val rows = mutableListOf<StockCsvRow>()
        var skipped = 0
        lines.drop(1).forEach { line ->
            val fields = fields(line)
            if (fields.size < 8 || fields[0].isBlank() || fields[1].isBlank()) {
                skipped += 1
                return@forEach
            }
            rows += StockCsvRow(
                id = fields[0].trim(),
                name = fields[1].trim(),
                category = ApplianceCategory.fromLabel(fields[2]),
                purchase = Money.parse(fields[4]) ?: Money.ZERO,
                price = Money.parse(fields[5]),
                location = fields[6].trim(),
                serial = fields[7].trim(),
            )
        }
        return StockCsvResult(rows, skipped)
    }

    /** Splits one CSV line, honouring quotes and doubled quotes. */
    fun fields(line: String): List<String> {
        val out = mutableListOf<String>()
        val current = StringBuilder()
        var quoted = false
        var index = 0
        while (index < line.length) {
            val char = line[index]
            when {
                char == '"' && quoted && index + 1 < line.length && line[index + 1] == '"' -> {
                    current.append('"')
                    index += 1
                }
                char == '"' -> quoted = !quoted
                char == ',' && !quoted -> {
                    out += current.toString()
                    current.clear()
                }
                else -> current.append(char)
            }
            index += 1
        }
        out += current.toString()
        return out
    }
}
