package info.zhuoyin.marketviewer

import java.io.InputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale
import java.util.UUID

internal enum class LotBroker(val title: String, val report: String) {
    Schwab("Charles Schwab", "Lot Details"),
    Fidelity("Fidelity", "Tax Lots"),
}

internal class WrongLotBroker(val detected: LotBroker) : Exception()
internal class InvalidLotFile(val line: Int) : Exception()
private fun Lot.purchaseKey() = Triple(date, shares, totalCost)

internal data class LotBatch(val symbol: String, val asOf: LocalDate, val lots: List<Lot>) {

    fun checkAndRecord(seen: MutableSet<Triple<String, Double, Double>>): Boolean {
        // Repeated purchases within one report are valid. Compare only against earlier reports.
        val overlap = lots.any { it.purchaseKey() in seen }
        lots.mapTo(seen, Lot::purchaseKey)
        return overlap
    }
}

internal class LotImportPlan(val batches: List<LotBatch>, existing: List<Lot>) {
    val symbols = batches.mapTo(linkedSetOf(), LotBatch::symbol)
    val previous = existing.filter { it.symbol in symbols }
    val count = batches.sumOf { it.lots.size }
    val overlaps: List<Boolean>

    init {
        require(batches.isNotEmpty())
        val seen = previous.groupBy(Lot::symbol).mapValues { (_, lots) ->
            lots.mapTo(mutableSetOf(), Lot::purchaseKey)
        }.toMutableMap()
        overlaps = batches.map { it.checkAndRecord(seen.getOrPut(it.symbol) { mutableSetOf() }) }
    }
}

private val schwabTitle = Regex("""([A-Z][A-Z0-9.-]{0,14}) Lot Details for .+ as of .*,\s*(\d{1,2}/\d{1,2}/\d{4})""", RegexOption.IGNORE_CASE)
private val lotDate = DateTimeFormatter.ofPattern("M/d/uuuu", Locale.US).withResolverStyle(ResolverStyle.STRICT)
private val lotNumber = Regex("""(?:\d+|\d{1,3}(?:,\d{3})+)(?:\.\d+)?""")

// The supported exports use one record per line, including quoted fields with commas.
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

private fun parseLotDate(value: String, line: Int, format: DateTimeFormatter): LocalDate = try {
    LocalDate.parse(value, format)
} catch (_: DateTimeParseException) {
    throw InvalidLotFile(line)
}

private fun amount(value: String, line: Int, money: Boolean): BigDecimal {
    val raw = if (money) value.removePrefix("$") else value
    if (raw.length > 32 || !lotNumber.matches(raw)) throw InvalidLotFile(line)
    return raw.replace(",", "").toBigDecimal()
}

private val fidelityTitle = Regex("""([A-Z][A-Z0-9.-]{0,14}) \(.+\)""")
private val fidelityDate = DateTimeFormatter.ofPattern("MMM-d-uuuu", Locale.US).withResolverStyle(ResolverStyle.STRICT)

internal fun readLotBatch(input: InputStream, accountId: String, today: LocalDate, broker: LotBroker?): LotBatch {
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
        .filter { (_, values) -> values.any(String::isNotBlank) }
        .take(5010).toList()
    if (records.isEmpty()) throw InvalidLotFile(1)
    if (records.size >= 5010) throw InvalidLotFile(0)
    val (first, title) = records.first()
    val schwab = schwabTitle.matchEntire(title.first())
    val fidelity = fidelityTitle.matchEntire(title.first())
    val detected = when {
        schwab != null -> LotBroker.Schwab
        fidelity != null -> LotBroker.Fidelity
        else -> throw InvalidLotFile(first)
    }
    if (broker != null && detected != broker) throw WrongLotBroker(detected)
    val symbol: String
    val asOf: LocalDate
    val headerIndex: Int
    val end: Int
    if (schwab != null) {
        symbol = schwab.groupValues[1].uppercase(Locale.US)
        asOf = parseLotDate(schwab.groupValues[2], first, lotDate)
        headerIndex = 1
        end = records.size
    } else {
        symbol = requireNotNull(fidelity).groupValues[1]
        headerIndex = 2
        end = records.size - 3
        if (end <= headerIndex + 1 ||
            !records[end].second.first().startsWith("The data and information in this spreadsheet") ||
            !records[end + 1].second.first().startsWith("Brokerage services are provided by Fidelity")) throw InvalidLotFile(0)
        val (line, footer) = records.last()
        val downloaded = footer.first().removePrefix("Date downloaded ").substringBefore(' ')
        asOf = parseLotDate(downloaded, line, fidelityDate)
    }
    if (!validDate(asOf, today) || end <= headerIndex) throw InvalidLotFile(first)
    val (header, names) = records[headerIndex]
    fun column(name: String) = names.indexOf(name).takeIf { it >= 0 && names.lastIndexOf(name) == it }
        ?: throw InvalidLotFile(header)
    val date = column(if (schwab != null) "Open Date" else "Acquired")
    val qty = column("Quantity")
    val unit = column(if (schwab != null) "Cost/Share" else "Average cost basis")
    val basis = column(if (schwab != null) "Cost Basis" else "Cost basis total")
    val lots = mutableListOf<Lot>()
    var shares = BigDecimal.ZERO
    var cost = BigDecimal.ZERO
    for (index in headerIndex + 1 until end) {
        val (line, fields) = records[index]
        if (fields.size != names.size) throw InvalidLotFile(line)
        val quantity = amount(fields[qty], line, false)
        val total = amount(fields[basis], line, true)
        if (schwab != null && fields[date] == "Total") {
            if (lots.isEmpty() || index != end - 1 || shares.compareTo(quantity) != 0 || cost.compareTo(total) != 0)
                throw InvalidLotFile(line)
            return LotBatch(symbol, asOf, lots)
        }
        val acquired = parseLotDate(fields[date], line, lotDate)
        val perShare = amount(fields[unit], line, true)
        if (!validDate(acquired, asOf) || !validShares(quantity.toPlainString()) ||
            !validCost(perShare.toPlainString()) || lots.size >= 5000) throw InvalidLotFile(line)
        // The displayed cost per share can be rounded. Keep the exact basis reported for the lot.
        shares += quantity
        cost += total
        lots.add(Lot(UUID.randomUUID().toString(), symbol, quantity.toDouble(), perShare.toDouble(),
            acquired.toString(), total.toDouble(), basisDate = asOf.toString(), accountId = accountId))
    }
    if (schwab != null || lots.isEmpty()) throw InvalidLotFile(0)
    return LotBatch(symbol, asOf, lots)
}
