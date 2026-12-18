package info.zhuoyin.marketviewer

import java.io.InputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale
import java.util.UUID

internal class InvalidLotFile(val line: Int) : Exception()
internal data class SchwabLots(val symbol: String, val asOf: LocalDate, val lots: List<Lot>)

private val schwabTitle = Regex("""([A-Z][A-Z0-9.-]{0,14}) Lot Details for .+ as of .*,\s*(\d{1,2}/\d{1,2}/\d{4})""", RegexOption.IGNORE_CASE)
private val schwabDate = DateTimeFormatter.ofPattern("M/d/uuuu", Locale.US).withResolverStyle(ResolverStyle.STRICT)
private val schwabNumber = Regex("""(?:\d+|\d{1,3}(?:,\d{3})+)(?:\.\d+)?""")

// Schwab emits one record per line, including quoted fields with commas.
private fun csvFields(line: String, number: Int): List<String> {
    val fields = mutableListOf<String>()
    var i = 0
    while (true) {
        if (fields.size >= 64) throw InvalidLotFile(number)
        val field = StringBuilder()
        if (line.getOrNull(i) == '"') {
            i++
            while (true) {
                val char = line.getOrNull(i++) ?: throw InvalidLotFile(number)
                if (char == '"') {
                    if (line.getOrNull(i) != '"') break
                    i++
                }
                field.append(char)
            }
        } else while (i < line.length && line[i] != ',') {
            if (line[i] == '"') throw InvalidLotFile(number)
            field.append(line[i++])
        }
        fields.add(field.toString().trim())
        if (i == line.length) return fields
        if (line[i++] != ',') throw InvalidLotFile(number)
    }
}

private fun parseSchwabDate(value: String, line: Int): LocalDate = try {
    LocalDate.parse(value, schwabDate)
} catch (_: DateTimeParseException) {
    throw InvalidLotFile(line)
}

private fun amount(value: String, line: Int, money: Boolean): BigDecimal {
    val raw = if (money) value.removePrefix("$") else value
    if (raw.length > 32 || !schwabNumber.matches(raw)) throw InvalidLotFile(line)
    return raw.replace(",", "").toBigDecimal()
}

internal fun readSchwabLots(input: InputStream, accountId: String, today: LocalDate): SchwabLots {
    val buffer = ByteArray(1024 * 1024 + 1)
    var size = 0
    while (size < buffer.size) {
        val count = input.read(buffer, size, buffer.size - size)
        if (count < 0) break
        size += count
    }
    if (size == buffer.size) throw InvalidLotFile(0)
    val records = String(buffer, 0, size, Charsets.UTF_8).removePrefix("\uFEFF").lineSequence()
        .mapIndexed { index, line -> index + 1 to csvFields(line, index + 1) }
        .filter { (_, values) -> values.any(String::isNotBlank) }.iterator()
    if (!records.hasNext()) throw InvalidLotFile(1)
    val (first, title) = records.next()
    val match = schwabTitle.matchEntire(title.first()) ?: throw InvalidLotFile(first)
    val symbol = match.groupValues[1].uppercase(Locale.US)
    val asOf = parseSchwabDate(match.groupValues[2], first)
    if (!validDate(asOf, today) || !records.hasNext()) throw InvalidLotFile(first)
    val (header, names) = records.next()
    fun column(name: String) = names.indexOf(name).takeIf { it >= 0 && names.lastIndexOf(name) == it }
        ?: throw InvalidLotFile(header)
    val date = column("Open Date")
    val qty = column("Quantity")
    val unit = column("Cost/Share")
    val basis = column("Cost Basis")
    val lots = mutableListOf<Lot>()
    var shares = BigDecimal.ZERO
    var cost = BigDecimal.ZERO
    for ((line, fields) in records) {
        if (fields.size != names.size) throw InvalidLotFile(line)
        val quantity = amount(fields[qty], line, false)
        val total = amount(fields[basis], line, true)
        if (fields[date] == "Total") {
            if (lots.isEmpty() || records.hasNext() || shares.compareTo(quantity) != 0 || cost.compareTo(total) != 0)
                throw InvalidLotFile(line)
            return SchwabLots(symbol, asOf, lots)
        }
        val acquired = parseSchwabDate(fields[date], line)
        val perShare = amount(fields[unit], line, true)
        if (!validDate(acquired, asOf) || !validShares(quantity.toPlainString()) ||
            !validCost(perShare.toPlainString()) || lots.size >= 5000) throw InvalidLotFile(line)
        // The displayed cost per share can be rounded. Preserve Schwab's exact basis.
        shares += quantity
        cost += total
        lots.add(Lot(UUID.randomUUID().toString(), symbol, quantity.toDouble(), perShare.toDouble(),
            acquired.toString(), total.toDouble(), basisDate = asOf.toString(), accountId = accountId))
    }
    throw InvalidLotFile(0)
}
