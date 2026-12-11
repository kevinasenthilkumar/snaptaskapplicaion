package com.example.snaptask.data.ai.assistant

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

enum class SearchIntent {
    DOCUMENT_SEARCH,
    VISUAL_SEARCH,
    PEOPLE_PHOTO_SEARCH,
    HYBRID_SEARCH,
}

enum class DocumentTypeHint(val label: String) {
    TRAIN_TICKET("Train Ticket"),
    FLIGHT_TICKET("Flight Boarding Pass"),
    EVENT_TICKET("Event / Movie Ticket"),
    BILL("Utility / Payment Bill"),
    RECEIPT("Order Receipt"),
    TIMETABLE("Timetable / Schedule"),
    STUDY_NOTES("Study Notes"),
    PERSONAL_PHOTO("Personal Photo"),
    NONE("Photo"),
}

data class DateRangeConstraint(
    val startMs: Long? = null,
    val endMs: Long? = null,
    val year: Int? = null,
    val month: Int? = null,
    val description: String? = null,
)

data class ParsedQuery(
    val rawQuery: String,
    val normalizedQuery: String,
    val intent: SearchIntent,
    val documentType: DocumentTypeHint,
    val targetCategories: Set<String>,
    val coreKeywords: List<String>,
    val expandedOcrTerms: List<String>,
    val locations: List<String>,
    val targetAmount: Double?,
    val dateConstraint: DateRangeConstraint?,
    val visualSubjects: List<String>,
    val requestedGroupSize: Int?,
    val needsDocumentText: Boolean,
    val needsVisualContent: Boolean,
    val semanticQueryText: String,
    val interpretedSummary: String,
)

/**
 * Lightweight deterministic natural-language query parser.
 * Converts diverse user phrasings into structured retrieval constraints + enriched
 * semantic text for EmbeddingGemma 2 without requiring a separate conversational LLM.
 */
object QueryUnderstandingEngine {

    private val STOP_WORDS = setOf(
        "find", "show", "pick", "get", "give", "open", "where", "is", "are", "was", "my",
        "the", "a", "an", "of", "for", "me", "please", "from", "with", "that", "this",
        "can", "you", "have", "any", "all", "in", "on", "at", "photo", "photos", "picture",
        "pictures", "image", "images", "screenshot", "screenshots", "pic", "pics", "one",
    )

    private val NUMBER_WORDS = mapOf(
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "six" to 6, "seven" to 7, "eight" to 8, "1" to 1, "2" to 2, "3" to 3,
        "4" to 4, "5" to 5, "6" to 6, "7" to 7, "8" to 8,
    )

    private val CITY_ALIASES: Map<String, List<String>> = mapOf(
        "bangalore" to listOf("bangalore", "bengaluru", "sbc", "ypr", "blr"),
        "bengaluru" to listOf("bengaluru", "bangalore", "sbc", "ypr", "blr"),
        "chennai" to listOf("chennai", "madras", "mas", "ms", "maa"),
        "mumbai" to listOf("mumbai", "bombay", "csmt", "bom", "ltt"),
        "delhi" to listOf("delhi", "new delhi", "ndls", "del"),
        "new delhi" to listOf("new delhi", "delhi", "ndls", "del"),
        "hyderabad" to listOf("hyderabad", "secunderabad", "hyd", "sc"),
        "kolkata" to listOf("kolkata", "calcutta", "hwh", "ccu"),
        "pune" to listOf("pune", "pune jn"),
        "kochi" to listOf("kochi", "cochin", "ernakulam", "ers", "cok"),
        "coimbatore" to listOf("coimbatore", "cbe"),
    )

    private val MONTH_MAP = mapOf(
        "january" to 1, "jan" to 1, "february" to 2, "feb" to 2, "march" to 3, "mar" to 3,
        "april" to 4, "apr" to 4, "may" to 5, "june" to 6, "jun" to 6,
        "july" to 7, "jul" to 7, "august" to 8, "aug" to 8, "september" to 9, "sep" to 9, "sept" to 9,
        "october" to 10, "oct" to 10, "november" to 11, "nov" to 11, "december" to 12, "dec" to 12,
    )

    fun parse(rawQuery: String, referenceDate: LocalDate = LocalDate.now()): ParsedQuery {
        val trimmed = rawQuery.trim()
        val lower = trimmed.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9₹$\\s.\\-/]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        // 1. Detect document types & mapped SnapTask categories
        val docType: DocumentTypeHint
        val targetCategories = linkedSetOf<String>()
        val expandedTerms = linkedSetOf<String>()
        val visualSubjects = linkedSetOf<String>()

        when {
            containsAny(lower, "train", "railway", "irctc", "pnr", "rail", "berth", "coach", "journey ticket", "express") -> {
                docType = DocumentTypeHint.TRAIN_TICKET
                targetCategories.addAll(listOf("Tickets", "Travel"))
                expandedTerms.addAll(listOf("train", "railway", "irctc", "pnr", "ticket", "reservation", "coach", "berth", "passenger", "departure", "arrival", "booking"))
                visualSubjects.add("train ticket or railway reservation pass")
            }
            containsAny(lower, "flight", "boarding pass", "airline", "airport", "indigo", "air india", "spicejet") -> {
                docType = DocumentTypeHint.FLIGHT_TICKET
                targetCategories.addAll(listOf("Tickets", "Travel"))
                expandedTerms.addAll(listOf("flight", "boarding", "airline", "gate", "seat", "pnr", "airport"))
                visualSubjects.add("flight boarding pass or airline ticket")
            }
            containsAny(lower, "ticket", "booking", "reservation", "concert", "movie", "bus pass", "pass") -> {
                docType = DocumentTypeHint.EVENT_TICKET
                targetCategories.addAll(listOf("Tickets", "Travel"))
                expandedTerms.addAll(listOf("ticket", "booking", "reservation", "confirmation", "seat", "gate", "qr", "pass"))
                visualSubjects.add("ticket or booking confirmation")
            }
            containsAny(lower, "electricity", "power bill", "water bill", "gas bill", "broadband", "wifi bill", "utility", "bescom", "tneb", "bill", "upi", "payment", "invoice", "due") -> {
                docType = DocumentTypeHint.BILL
                targetCategories.addAll(listOf("Bills & Payments", "Receipts & Orders"))
                expandedTerms.addAll(listOf("bill", "payment", "amount", "due", "paid", "electricity", "kwh", "consumer", "account", "invoice", "upi", "total"))
                visualSubjects.add("utility bill or payment invoice")
            }
            containsAny(lower, "receipt", "order", "swiggy", "zomato", "amazon", "flipkart", "delivered", "tax invoice") -> {
                docType = DocumentTypeHint.RECEIPT
                targetCategories.addAll(listOf("Receipts & Orders", "Shopping", "Food & Recipes"))
                expandedTerms.addAll(listOf("receipt", "order", "invoice", "subtotal", "total", "delivered", "paid"))
            }
            containsAny(lower, "timetable", "time table", "schedule", "class schedule", "exam schedule", "syllabus", "college", "semester", "lecture") -> {
                docType = DocumentTypeHint.TIMETABLE
                targetCategories.add("Study & Notes")
                expandedTerms.addAll(listOf("timetable", "schedule", "monday", "tuesday", "wednesday", "thursday", "friday", "period", "subject", "lab", "college", "semester", "exam", "room"))
                visualSubjects.add("college timetable grid or weekly class schedule")
            }
            containsAny(lower, "notes", "assignment", "study", "whiteboard", "notebook", "handwritten", "formula", "diagram") -> {
                docType = DocumentTypeHint.STUDY_NOTES
                targetCategories.add("Study & Notes")
                expandedTerms.addAll(listOf("notes", "chapter", "lecture", "assignment", "diagram", "whiteboard", "definition"))
                visualSubjects.add("study notes or whiteboard")
            }
            else -> {
                docType = DocumentTypeHint.NONE
            }
        }

        // 2. Detect visual subjects & group/friends queries
        val requestedGroupSize = extractGroupSize(lower)
        val mentionsFriendsOrPeople = requestedGroupSize != null || containsAny(
            lower,
            "friend", "friends", "group", "selfie", "portrait", "family", "team",
            "people", "person", "my photo", "me ", "us", "everyone", "classmate", "buddy"
        )
        if (mentionsFriendsOrPeople) {
            visualSubjects.add("people")
            if (requestedGroupSize != null && requestedGroupSize >= 2) {
                visualSubjects.add("group of friends smiling together")
            } else {
                visualSubjects.add("person portrait or friends")
            }
        }

        val petSubject = detectPetSubject(lower)
        if (petSubject != null) {
            visualSubjects.add(petSubject)
            expandedTerms.add(petSubject)
        }

        if (containsAny(lower, "birthday", "cake", "party", "celebration", "candles", "anniversary", "wedding", "festival", "diwali")) {
            visualSubjects.add("birthday party cake celebration")
            expandedTerms.addAll(listOf("birthday", "happy birthday", "cake", "celebration", "party"))
        }

        if (containsAny(lower, "beach", "mountain", "vacation", "trip", "holiday", "sunset", "nature", "scenery")) {
            visualSubjects.add("travel landscape scenery outdoors")
            targetCategories.add("Travel")
        }

        if (containsAny(lower, "food", "dinner", "lunch", "breakfast", "biryani", "pizza", "coffee", "dish", "recipe", "restaurant")) {
            visualSubjects.add("food meal plate dish")
            targetCategories.add("Food & Recipes")
            expandedTerms.addAll(listOf("menu", "recipe", "dish", "restaurant", "cafe"))
        }

        // 3. Extract locations & expand city aliases (e.g., Bangalore <-> Bengaluru)
        val locations = extractLocations(lower)
        for (loc in locations) {
            val aliases = CITY_ALIASES[loc]
            if (aliases != null) {
                expandedTerms.addAll(aliases)
            } else {
                expandedTerms.add(loc)
            }
        }

        // 4. Extract target amounts (e.g., "850 rupees", "rs 850", "₹850")
        val targetAmount = PhotoIndexManager.extractPrimaryAmount(lower)
            ?: Regex("""\bfor\s+([0-9]{2,6}(?:\.[0-9]{1,2})?)\b""").find(lower)?.groupValues?.getOrNull(1)?.toDoubleOrNull()

        // 5. Extract date constraint
        val dateConstraint = extractDateConstraint(lower, referenceDate)

        // 6. Core keywords after removing stop words
        val rawTokens = lower.split(Regex("\\s+")).filter { it.length >= 2 }
        val coreKeywords = rawTokens
            .filter { it !in STOP_WORDS }
            .distinct()

        // 7. Determine Intent & Modalities
        val finalDocType = if (docType == DocumentTypeHint.NONE && (mentionsFriendsOrPeople || petSubject != null || visualSubjects.isNotEmpty())) {
            DocumentTypeHint.PERSONAL_PHOTO
        } else {
            docType
        }

        val needsDocText = docType != DocumentTypeHint.NONE && !mentionsFriendsOrPeople
        val needsVisual = mentionsFriendsOrPeople || petSubject != null || visualSubjects.isNotEmpty() || docType == DocumentTypeHint.NONE

        val intent = when {
            mentionsFriendsOrPeople -> SearchIntent.PEOPLE_PHOTO_SEARCH
            docType != DocumentTypeHint.NONE -> SearchIntent.DOCUMENT_SEARCH
            petSubject != null || visualSubjects.isNotEmpty() || containsAny(lower, "photo", "picture", "pic") -> SearchIntent.VISUAL_SEARCH
            else -> SearchIntent.HYBRID_SEARCH
        }

        // 8. Enriched semantic query string tailored for EmbeddingGemma 2 shared text/vision space
        val semanticQuery = buildString {
            append(trimmed)
            if (docType == DocumentTypeHint.TRAIN_TICKET) {
                append(" railway reservation e-ticket IRCTC PNR passenger boarding")
            } else if (docType == DocumentTypeHint.BILL) {
                append(" utility payment bill invoice amount statement")
            } else if (docType == DocumentTypeHint.TIMETABLE) {
                append(" weekly class schedule timetable grid subjects hours")
            }
            if (locations.isNotEmpty()) {
                append(" location destination ").append(locations.joinToString(" "))
            }
            if (visualSubjects.isNotEmpty()) {
                append(" visual scene ").append(visualSubjects.joinToString(", "))
            }
        }.trim()

        val summaryParts = mutableListOf<String>()
        summaryParts.add("Intent: ${intent.name.lowercase(Locale.ROOT).replace('_', ' ')}")
        if (targetCategories.isNotEmpty()) {
            summaryParts.add("Category: ${targetCategories.joinToString(", ")}")
        }
        if (finalDocType != DocumentTypeHint.NONE) {
            summaryParts.add("Type: ${finalDocType.label}")
        }
        if (locations.isNotEmpty()) {
            summaryParts.add("Location: ${locations.joinToString(", ") { it.replaceFirstChar { c -> c.titlecase(Locale.ROOT) } }}")
        }
        if (targetAmount != null) {
            summaryParts.add("Amount: $targetAmount")
        }
        if (dateConstraint?.description != null) {
            summaryParts.add("Date: ${dateConstraint.description}")
        }
        if (requestedGroupSize != null) {
            summaryParts.add("Group size: ~$requestedGroupSize people (approximate visual match)")
        } else if (visualSubjects.isNotEmpty() && docType == DocumentTypeHint.NONE) {
            summaryParts.add("Visual subject: ${visualSubjects.first()}")
        }

        return ParsedQuery(
            rawQuery = trimmed,
            normalizedQuery = lower,
            intent = intent,
            documentType = finalDocType,
            targetCategories = targetCategories,
            coreKeywords = coreKeywords,
            expandedOcrTerms = expandedTerms.toList(),
            locations = locations,
            targetAmount = targetAmount,
            dateConstraint = dateConstraint,
            visualSubjects = visualSubjects.toList(),
            requestedGroupSize = requestedGroupSize,
            needsDocumentText = needsDocText,
            needsVisualContent = needsVisual,
            semanticQueryText = semanticQuery,
            interpretedSummary = summaryParts.joinToString(" · "),
        )
    }

    private fun extractGroupSize(lower: String): Int? {
        // "with two of my friends" / "with 2 friends" -> caller + 2 friends = 3
        val friendsPattern = Regex("""\bwith\s+(one|two|three|four|five|six|[1-6])\s+(?:of\s+)?(?:my\s+)?(?:friends?|buddies|pals|colleagues|classmates)\b""")
        friendsPattern.find(lower)?.let { match ->
            val n = NUMBER_WORDS[match.groupValues[1]] ?: return@let
            return n + 1
        }
        val peoplePattern = Regex("""\b(one|two|three|four|five|six|[1-6])\s+(?:people|persons|friends|guys|girls)\b""")
        peoplePattern.find(lower)?.let { match ->
            val n = NUMBER_WORDS[match.groupValues[1]] ?: return@let
            return n
        }
        if (containsAny(lower, "both of us", "couple photo", "me and my friend")) return 2
        if (containsAny(lower, "group photo", "gang", "squad")) return 3
        return null
    }

    private fun detectPetSubject(lower: String): String? = when {
        containsAny(lower, "dog", "puppy", "puppies", "pup", "hound", "golden retriever", "labrador") -> "dog puppy pet canine"
        containsAny(lower, "cat", "kitten", "kitty", "feline") -> "cat kitten pet"
        containsAny(lower, "pet", "animal") -> "pet animal dog cat"
        else -> null
    }

    private fun extractLocations(lower: String): List<String> {
        val found = linkedSetOf<String>()
        for (city in CITY_ALIASES.keys) {
            if (Regex("""\b${Regex.escape(city)}\b""").containsMatchIn(lower)) {
                found.add(city)
            }
        }
        val prepRegex = Regex("""\b(?:to|from|in|at)\s+([a-z]{3,18})\b""")
        for (m in prepRegex.findAll(lower)) {
            val candidate = m.groupValues[1]
            if (candidate !in STOP_WORDS && candidate !in MONTH_MAP && candidate !in NUMBER_WORDS &&
                !containsAny(candidate, "my", "the", "friend", "friends", "two", "birthday", "bill", "ticket")
            ) {
                if (candidate.length >= 4 && (CITY_ALIASES.containsKey(candidate) || candidate.first() in 'a'..'z')) {
                    // Only treat explicit "to/from <place>" as location when not clearly an ordinary noun
                    if (CITY_ALIASES.containsKey(candidate) || m.value.startsWith("to ") || m.value.startsWith("from ")) {
                        if (candidate !in setOf("show", "find", "pick", "open", "scan", "help", "work", "home", "school", "college")) {
                            found.add(candidate)
                        }
                    }
                }
            }
        }
        return found.toList()
    }

    private fun extractDateConstraint(lower: String, refDate: LocalDate): DateRangeConstraint? {
        val zone = ZoneId.systemDefault()
        if (containsAny(lower, "today")) {
            val start = refDate.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = refDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
            return DateRangeConstraint(start, end, refDate.year, refDate.monthValue, "Today")
        }
        if (containsAny(lower, "yesterday")) {
            val d = refDate.minusDays(1)
            val start = d.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = refDate.atStartOfDay(zone).toInstant().toEpochMilli() - 1
            return DateRangeConstraint(start, end, d.year, d.monthValue, "Yesterday")
        }
        if (containsAny(lower, "last week", "past week")) {
            val start = refDate.minusDays(7).atStartOfDay(zone).toInstant().toEpochMilli()
            val end = refDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
            return DateRangeConstraint(start, end, description = "Last 7 days")
        }
        if (containsAny(lower, "this month")) {
            val ym = YearMonth.of(refDate.year, refDate.month)
            val start = ym.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val end = ym.atEndOfMonth().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
            return DateRangeConstraint(start, end, refDate.year, refDate.monthValue, "This month")
        }
        for ((name, mNum) in MONTH_MAP) {
            if (Regex("""\b$name\b""").containsMatchIn(lower)) {
                val yearMatch = Regex("""\b(202[0-9])\b""").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
                val targetYear = yearMatch ?: refDate.year
                val ym = YearMonth.of(targetYear, mNum)
                val start = ym.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
                val end = ym.atEndOfMonth().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
                return DateRangeConstraint(start, end, targetYear, mNum, "${name.replaceFirstChar { it.titlecase(Locale.ROOT) }} $targetYear")
            }
        }
        val isoYear = Regex("""\b(202[0-9])\b""").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (isoYear != null) {
            return DateRangeConstraint(year = isoYear, description = "Year $isoYear")
        }
        return null
    }

    private fun containsAny(text: String, vararg needles: String): Boolean {
        return needles.any { text.contains(it) }
    }
}
