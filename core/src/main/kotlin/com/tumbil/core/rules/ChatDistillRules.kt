package com.tumbil.core.rules

import com.tumbil.core.model.Money

/** What a buyer thread is mostly about. */
enum class ChatIntent {
    /** Is it still there? */
    AVAILABILITY,

    /** A price was named. */
    OFFER,

    /** Collection or delivery was discussed. */
    PICKUP,

    /** A question about the item, condition or warranty. */
    QUESTION,

    /** Signals that match known marketplace scams. */
    SCAM,

    /** Nothing recognised. */
    OTHER,
}

/** Facts pulled out of a buyer thread, with the evidence behind them. */
data class ChatFacts(
    val intent: ChatIntent,
    val item: String?,
    val offer: Money?,
    val budget: Money?,
    val suburb: String?,
    val pickup: String?,
    val scamSignals: List<String>,
    val confidence: Int,
)

/**
 * Turns raw buyer messages into deal fields with plain rules.
 *
 * Everything is best effort and deterministic: a missed suburb costs a
 * sentence, a wrong fact costs money, so each fact is only returned when its
 * pattern is explicit. [distill] never writes anything; the review queue
 * decides what becomes a deal field.
 */
object ChatDistillRules {

    private val ITEMS = mapOf(
        "fridge" to "fridge",
        "refrigerator" to "fridge",
        "washing machine" to "washing machine",
        "washer" to "washing machine",
        "dryer" to "dryer",
        "dishwasher" to "dishwasher",
        "oven" to "oven",
        "stove" to "oven",
        "freezer" to "freezer",
        "microwave" to "microwave",
    )

    private val DAYS = listOf(
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday",
        "today", "tomorrow",
    )

    private val NOT_A_SUBURB = DAYS.toSet() + setOf(
        "january", "february", "march", "april", "may", "june", "july", "august",
        "september", "october", "november", "december", "the", "this", "that", "it",
        "cash", "payid", "good", "great", "sure", "ok", "okay",
    )

    private val SCAM_PATTERNS = linkedMapOf(
        "payid" to "asks for PayID",
        "western union" to "wire transfer",
        "gift card" to "gift card",
        "holding fee" to "upfront holding fee",
        "deposit before" to "upfront deposit",
        "my agent" to "third-party agent",
        "my courier" to "courier pickup",
        "send your address" to "address before payment",
        "send me your address" to "address before payment",
        "post it" to "wants shipping",
        "ship it" to "wants shipping",
    )

    private val STRONG_SIGNALS = setOf("asks for PayID", "wire transfer", "gift card", "upfront holding fee", "upfront deposit")

    /**
     * Distills the whole [messages] thread.
     *
     * The intent comes from the latest message; facts come from all of them,
     * so an earlier "$150?" is still remembered after "pickup Saturday".
     */
    fun distill(messages: List<String>): ChatFacts {
        val clean = messages.map { it.trim() }.filter { it.isNotEmpty() }
        val text = clean.joinToString(" ")
        val latest = clean.lastOrNull().orEmpty()
        val signals = scamSignals(text)
        val offer = offers(text).lastOrNull()
        val budget = budget(text)
        val item = item(text)
        val suburb = suburb(text)
        val pickup = pickup(text)
        val intent = classify(latest, signals)

        val facts = listOfNotNull(item, offer, budget, suburb, pickup).size
        var confidence = 25 + facts * 15
        if (intent != ChatIntent.OTHER) confidence += 10
        confidence -= signals.size * 15
        if (clean.isEmpty()) confidence = 0
        return ChatFacts(
            intent = intent,
            item = item,
            offer = offer,
            budget = budget,
            suburb = suburb,
            pickup = pickup,
            scamSignals = signals,
            confidence = confidence.coerceIn(0, 100),
        )
    }

    /** Classifies one message, preferring scam and money over small talk. */
    fun classify(text: String, signals: List<String> = scamSignals(text)): ChatIntent {
        val lower = text.lowercase()
        if (signals.any { it in STRONG_SIGNALS } || signals.size >= 2) return ChatIntent.SCAM
        if (offers(text).isNotEmpty() && OFFER_WORDS.any { it in lower }) return ChatIntent.OFFER
        if (PICKUP_WORDS.any { it in lower }) return ChatIntent.PICKUP
        if (AVAILABILITY_WORDS.any { it in lower }) return ChatIntent.AVAILABILITY
        if ("?" in text || QUESTION_WORDS.any { it in lower }) return ChatIntent.QUESTION
        return ChatIntent.OTHER
    }

    /** Every money amount named in [text], in the order said, deduped. */
    fun offers(text: String): List<Money> {
        val found = mutableListOf<Money>()
        if ("$" in text) {
            for (match in DOLLAR.findAll(text)) {
                Money.parse(match.value)?.let { found += it }
            }
        } else if (OFFER_WORDS.any { it in text.lowercase() }) {
            for (match in BARE_NUMBER.findAll(text)) {
                val value = match.value.replace(",", "").toIntOrNull() ?: continue
                if (value in 1900..2100) continue
                found += Money.of(value.toLong())
            }
        }
        return found.distinct()
    }

    /** A stated budget ("budget 300", "up to $250"), or null. */
    fun budget(text: String): Money? =
        BUDGET.find(text)?.groupValues?.get(1)?.let { Money.parse(it) }

    /** The appliance named in [text], normalised, or null. */
    fun item(text: String): String? {
        val lower = text.lowercase()
        return ITEMS.entries.firstOrNull { (word, _) -> Regex("\\b${Regex.escape(word)}\\b").containsMatchIn(lower) }?.value
    }

    /** A collection day or window near pickup words, or null. */
    fun pickup(text: String): String? {
        val lower = text.lowercase()
        if (PICKUP_WORDS.none { it in lower }) return null
        return DAYS.firstOrNull { Regex("\\b$it\\b").containsMatchIn(lower) }
    }

    /** A capitalised place after in/at/from/near, or null. */
    fun suburb(text: String): String? {
        val match = SUBURB.find(text) ?: return null
        val candidate = match.groupValues[1].trim()
        return candidate.takeIf { it.lowercase() !in NOT_A_SUBURB }
    }

    /** Known scam phrases present in [text], one label each. */
    fun scamSignals(text: String): List<String> {
        val lower = text.lowercase()
        return SCAM_PATTERNS.filterKeys { it in lower }.values.distinct()
    }

    private val OFFER_WORDS = listOf("offer", "give you", "take", "pay", "how about", "would you", "can you do", "could you do")
    private val PICKUP_WORDS = listOf("pick up", "pickup", "pick it up", "collect", "drop off", "deliver")
    private val AVAILABILITY_WORDS = listOf("still available", "still there", "is this available", "sold")
    private val QUESTION_WORDS = listOf("does it", "how", "what", "condition", "warranty", "work", "model", "size")

    private val DOLLAR = Regex("""(?:\$|A\$)\s?\d[\d,]*(?:\.\d{1,2})?""")
    private val BARE_NUMBER = Regex("""\b\d[\d,]*\b""")
    private val BUDGET = Regex("""(?:budget(?:\s*(?:is|of|around))?|up to)\s*\$?\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
    private val SUBURB = Regex("""\b(?:in|at|from|near)\s+([A-Z][a-zA-Z]{2,}(?:\s+[A-Z][a-zA-Z]{2,})?)""")
}
