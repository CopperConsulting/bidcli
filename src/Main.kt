// bidcli — a bid-tracking CLI for Copper Consulting Agency (Baton Rouge, LA).
// Business tool first, portfolio piece second.
//
// Two modes:
//  - Sample mode (default): reads the bundled sample CSV (bids.csv).
//    Output is labelled SAMPLE DATA. Offline fallback / demo only.
//  - Live mode (--data PATH): reads a bids file in the ops JSON shape
//    (a JSON array of {agency, due (RFC3339), file, id, kind, notes,
//    status, title, optional priority}). Output is labelled LIVE DATA
//    with the entry count. The tool never logs in to, or fetches from,
//    any portal, and never submits a bid — live data arrives via an
//    imported bids file in that shape.
// Built and tested locally; not deployed.
import java.io.File
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

data class Bid(
    val id: String,
    val title: String,
    val agency: String,
    val status: String,
    val due: LocalDate,
    val amount: Double?, // null for JSON (ops) entries, which carry no amount
)

// Output is ASCII-only on purpose: the JVM's default stdout charset
// depends on the machine locale, and a non-UTF-8 locale would turn
// characters like an em dash into '?'. Map common dashes to '-'
// and any other non-ASCII character to '?', so output is identical
// on every machine.
fun ascii(s: String): String = s.map {
    when (it) {
        '—', '–' -> '-'
        else -> if (it.code < 128) it else '?'
    }
}.joinToString("")

// ---- Minimal JSON reader (stdlib only, no dependencies) ----
// Parses the JSON value types this tool needs: objects, arrays, strings
// (with escapes incl. \uXXXX), numbers, true/false/null. Anything else
// is a parse error with a position.

sealed interface JsonValue
data class JsonObject(val map: Map<String, JsonValue>) : JsonValue
data class JsonArray(val items: List<JsonValue>) : JsonValue
data class JsonString(val value: String) : JsonValue
data class JsonNumber(val value: Double) : JsonValue
data class JsonBoolean(val value: Boolean) : JsonValue
object JsonNull : JsonValue

class JsonParser(private val text: String) {
    private var pos = 0

    fun parse(): JsonValue {
        val v = parseValue()
        skipWs()
        if (pos != text.length) error("trailing data at offset $pos")
        return v
    }

    private fun skipWs() {
        while (pos < text.length && text[pos] in " \t\r\n") pos++
    }

    private fun peek(): Char = if (pos < text.length) text[pos] else '\u0000'

    private fun expect(c: Char) {
        if (peek() != c) error("expected '$c' at offset $pos, found '${peek()}'")
        pos++
    }

    private fun parseValue(): JsonValue {
        skipWs()
        return when (peek()) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> JsonString(parseString())
            't' -> { consume("true"); JsonBoolean(true) }
            'f' -> { consume("false"); JsonBoolean(false) }
            'n' -> { consume("null"); JsonNull }
            '-', in '0'..'9' -> parseNumber()
            else -> error("unexpected character '${peek()}' at offset $pos")
        }
    }

    private fun consume(word: String) {
        if (!text.startsWith(word, pos)) error("expected '$word' at offset $pos")
        pos += word.length
    }

    private fun parseObject(): JsonObject {
        expect('{')
        val map = linkedMapOf<String, JsonValue>()
        skipWs()
        if (peek() == '}') { pos++; return JsonObject(map) }
        while (true) {
            skipWs()
            if (peek() != '"') error("expected object key at offset $pos")
            val key = parseString()
            skipWs()
            expect(':')
            map[key] = parseValue()
            skipWs()
            when (peek()) {
                ',' -> pos++
                '}' -> { pos++; return JsonObject(map) }
                else -> error("expected ',' or '}' at offset $pos")
            }
        }
    }

    private fun parseArray(): JsonArray {
        expect('[')
        val items = mutableListOf<JsonValue>()
        skipWs()
        if (peek() == ']') { pos++; return JsonArray(items) }
        while (true) {
            items += parseValue()
            skipWs()
            when (peek()) {
                ',' -> pos++
                ']' -> { pos++; return JsonArray(items) }
                else -> error("expected ',' or ']' at offset $pos")
            }
        }
    }

    private fun parseString(): String {
        expect('"')
        val sb = StringBuilder()
        while (true) {
            if (pos >= text.length) error("unterminated string")
            val c = text[pos++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= text.length) error("unterminated escape")
                    when (val e = text[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > text.length) error("bad \\u escape")
                            val hex = text.substring(pos, pos + 4)
                            val code = hex.toIntOrNull(16) ?: error("bad \\u escape '$hex'")
                            pos += 4
                            sb.append(code.toChar())
                        }
                        else -> error("bad escape '\\$e'")
                    }
                }
                else -> sb.append(c)
            }
        }
    }

    private fun parseNumber(): JsonNumber {
        val start = pos
        if (peek() == '-') pos++
        while (peek() in '0'..'9') pos++
        if (peek() == '.') { pos++; while (peek() in '0'..'9') pos++ }
        if (peek() == 'e' || peek() == 'E') {
            pos++
            if (peek() == '+' || peek() == '-') pos++
            while (peek() in '0'..'9') pos++
        }
        val raw = text.substring(start, pos)
        return JsonNumber(raw.toDoubleOrNull() ?: error("bad number '$raw'"))
    }
}

fun parseDue(raw: String, where: String): LocalDate {
    // RFC3339 datetime ("2026-12-08T14:00:00-06:00") or plain date.
    return try {
        OffsetDateTime.parse(raw).toLocalDate()
    } catch (e: DateTimeParseException) {
        try {
            LocalDate.parse(raw)
        } catch (e2: DateTimeParseException) {
            try {
                LocalDate.parse(raw.take(10))
            } catch (e3: DateTimeParseException) {
                error("$where: bad due '$raw' (expected RFC3339 or YYYY-MM-DD)")
            }
        }
    }
}

fun parseJsonBids(file: File): List<Bid> {
    val root = try {
        JsonParser(file.readText()).parse()
    } catch (e: Exception) {
        error("invalid JSON in ${file.path}: ${e.message}")
    }
    if (root !is JsonArray) error("expected a JSON array of bid objects in ${file.path}")
    return root.items.mapIndexed { index, item ->
        val where = "entry ${index + 1} in ${file.path}"
        if (item !is JsonObject) error("$where: expected a JSON object")
        fun reqString(field: String): String {
            val v = item.map[field] ?: error("$where: missing field '$field'")
            if (v !is JsonString) error("$where: field '$field' must be a string")
            return v.value
        }
        // Optional fields are read (and type-checked) but not displayed:
        // notes (string) and priority (boolean) may be present.
        item.map["notes"]?.let { if (it !is JsonString) error("$where: field 'notes' must be a string") }
        item.map["priority"]?.let { if (it !is JsonBoolean) error("$where: field 'priority' must be a boolean") }
        // kind and file are required by the ops shape; read to validate them.
        reqString("kind")
        reqString("file")
        Bid(
            id = reqString("id"),
            title = reqString("title"),
            agency = reqString("agency"),
            status = reqString("status"),
            due = parseDue(reqString("due"), where),
            amount = null,
        )
    }
}

fun parseCsv(file: File): List<Bid> {
    val lines = file.readLines().filter { it.isNotBlank() }
    if (lines.isEmpty()) error("empty CSV file: ${file.path}")
    val header = lines.first().split(",").map { it.trim() }
    val expected = listOf("id", "title", "agency", "status", "due_date", "amount")
    if (header != expected) error("unexpected CSV header: ${header.joinToString(",")} (expected ${expected.joinToString(",")})")
    return lines.drop(1).mapIndexed { index, line ->
        val parts = line.split(",").map { it.trim() }
        if (parts.size != 6) error("line ${index + 2}: expected 6 fields, got ${parts.size}: $line")
        val due = try {
            LocalDate.parse(parts[4])
        } catch (e: DateTimeParseException) {
            error("line ${index + 2}: bad due_date '${parts[4]}' (expected YYYY-MM-DD)")
        }
        val amount = parts[5].toDoubleOrNull()
            ?: error("line ${index + 2}: bad amount '${parts[5]}'")
        Bid(parts[0], parts[1], parts[2], parts[3], due, amount)
    }
}

fun printUsage() {
    System.err.println(
        """
        Usage: java -jar bidcli.jar [--file PATH | --data PATH] [--status STATUS] [--due-within DAYS] [--as-of YYYY-MM-DD]
          --file PATH        sample CSV file to read (default: bids.csv in the current directory)
          --data PATH        LIVE mode: ops JSON bids file (JSON array of
                             {agency, due (RFC3339), file, id, kind, notes, status, title[, priority]})
          --status STATUS    only show bids with this status (e.g. open, target, watching, closed)
          --due-within DAYS  only show bids due within DAYS days of --as-of (inclusive)
          --as-of YYYY-MM-DD reference date for --due-within (default: today)
        """.trimIndent()
    )
}

fun main(args: Array<String>) {
    var filePath = "bids.csv"
    var fileGiven = false
    var dataPath: String? = null
    var status: String? = null
    var dueWithin: Int? = null
    var asOf = LocalDate.now()

    var i = 0
    while (i < args.size) {
        when (args[i]) {
            "--file" -> {
                filePath = args.getOrNull(++i) ?: run { printUsage(); System.exit(1); return }
                fileGiven = true
            }
            "--data" -> { dataPath = args.getOrNull(++i) ?: run { printUsage(); System.exit(1); return } }
            "--status" -> { status = args.getOrNull(++i) ?: run { printUsage(); System.exit(1); return }; }
            "--due-within" -> {
                val raw = args.getOrNull(++i) ?: run { printUsage(); System.exit(1); return }
                dueWithin = raw.toIntOrNull()?.takeIf { it >= 0 }
                    ?: run { System.err.println("error: --due-within must be a non-negative integer, got '$raw'"); System.exit(1); return }
            }
            "--as-of" -> {
                val raw = args.getOrNull(++i) ?: run { printUsage(); System.exit(1); return }
                asOf = try { LocalDate.parse(raw) } catch (e: DateTimeParseException) {
                    System.err.println("error: --as-of must be YYYY-MM-DD, got '$raw'"); System.exit(1); return
                }
            }
            "--help", "-h" -> { printUsage(); return }
            else -> { System.err.println("error: unknown argument '${args[i]}'"); printUsage(); System.exit(1); return }
        }
        i++
    }

    if (dataPath != null && fileGiven) {
        System.err.println("error: --data and --file are mutually exclusive")
        System.exit(1); return
    }

    val live = dataPath != null
    val sourcePath = dataPath ?: filePath
    val file = File(sourcePath)
    if (!file.exists()) {
        System.err.println("error: file not found: $sourcePath")
        System.exit(1); return
    }
    val bids = try {
        if (live) parseJsonBids(file) else parseCsv(file)
    } catch (e: Exception) {
        System.err.println("error: ${e.message}")
        System.exit(1); return
    }

    // Source banner: never ambiguous which data the table came from.
    if (live) {
        println("LIVE DATA - ${bids.size} entries from $sourcePath")
    } else {
        println("SAMPLE DATA - ${bids.size} entries (sample/demo only; use --data for live bids)")
    }

    val filtered = bids
        .filter { status == null || it.status.equals(status, ignoreCase = true) }
        .filter { dueWithin == null || (!it.due.isBefore(asOf) && !it.due.isAfter(asOf.plusDays(dueWithin.toLong()))) }
        .sortedBy { it.due }

    if (filtered.isEmpty()) {
        println("No bids match the given filters.")
        return
    }

    val header = "%-12s %-34s %-18s %-10s %-12s %12s".format("ID", "TITLE", "AGENCY", "STATUS", "DUE", "AMOUNT")
    println(header)
    println("-".repeat(header.length))
    for (b in filtered) {
        println(
            "%-12s %-34s %-18s %-10s %-12s %12s".format(
                ascii(b.id), ascii(b.title.take(34)), ascii(b.agency.take(18)), ascii(b.status), b.due.toString(),
                b.amount?.let { "$%,.2f".format(it) } ?: "-",
            )
        )
    }
    println("-".repeat(header.length))
    val amounts = filtered.mapNotNull { it.amount }
    if (amounts.isNotEmpty()) {
        println("Total: ${filtered.size} bid(s), \$${"%,.2f".format(amounts.sum())}")
    } else {
        println("Total: ${filtered.size} bid(s)")
    }
}
