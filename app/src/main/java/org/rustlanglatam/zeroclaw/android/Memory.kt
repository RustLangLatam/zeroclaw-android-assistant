package org.rustlanglatam.zeroclaw.android

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The assistant's knowledge about the owner: preferences, routines and facts worth keeping. Each item records whether
 * the owner stated it or it was inferred, and when; the owner can view, delete or pause it from the memory screen.
 * Only the `owner` agent reads or writes it. The source of truth is the `owner` agent's memory in ZeroClaw, next to
 * entries the agent stores itself in conversation ([Item.conversation]); [PhoneMemory] syncs it, and a sealed local
 * copy makes it available immediately and offline.
 */
object Memory {

    /**
     * One memory. [key] is its key in ZeroClaw; [conversation] is `true` for a thread of a conversation (what was
     * talked about, what is pending), stored through `remember` with `conversation`, which is treated as inferred.
     */
    data class Item(
        val id: Long, val text: String, val confirmed: Boolean, val at: Long, val area: Area = Area.of(text),
        val key: String = "profile-$id", val conversation: Boolean = false,
        /** The date it refers to, if any: `MM-DD` for a yearly date (a birthday) or `YYYY-MM-DD` for a single one. */
        val on: String? = null,
        /** Earlier versions this memory replaced, oldest first, each with the day it stopped holding (`text (until YYYY-MM-DD)`). */
        val was: List<String> = emptyList(),
        /** The owner's own words in the turn it was learned from, so a memory can be checked against its source. */
        val from: String? = null,
        /** Keys of related memories (a person and the facts about them, a goal and the routine behind it). */
        val links: List<String> = emptyList(),
    )

    /**
     * The entry's content in ZeroClaw: the memory's text, then one line per earlier version (`was:`), the owner's words
     * (`from:`) and related keys (`see:`), so ZeroClaw's recall returns them together and a sync restores them.
     */
    fun content(item: Item) = buildString {
        append(item.text)
        item.was.forEach { append("\nwas: ").append(it) }
        item.from?.let { append("\nfrom: ").append(it) }
        if (item.links.isNotEmpty()) append("\nsee: ").append(item.links.joinToString(" "))
    }

    /** Returns the ZeroClaw category of a memory: `conversation`, or `profile:<area>:<told|inferred>[:<date>]`. */
    fun category(item: Item) = if (item.conversation) "conversation" else "profile:${item.area.name.lowercase()}:${if (item.confirmed) "told" else "inferred"}" + (item.on?.let { ":$it" } ?: "")

    /** Converts a ZeroClaw memory entry to an [Item]: profile entries are decoded from their category, any other is a conversation memory. */
    fun fromStore(key: String, content: String, category: String, at: Long): Item {
        val parts = category.split(':')
        val id = key.removePrefix("profile-").toLongOrNull() ?: (key.hashCode().toLong() and 0xffffffffL)
        val lines = content.lines()
        val (meta, body) = lines.withIndex().partition { (i, l) -> i > 0 && FIELDS.any { l.startsWith("$it: ") } }
        val text = body.joinToString("\n") { it.value }
        fun field(name: String) = meta.map { it.value }.filter { it.startsWith("$name: ") }.map { it.removePrefix("$name: ") }
        val item = if (parts.size in 3..4 && parts[0] == "profile") Item(id, text, parts[2] == "told", at, Area.named(parts[1]) ?: Area.of(text), key, on = parts.getOrNull(3))
        else Item(id, text, false, at, Area.of(text), key, conversation = true)
        return item.copy(was = field("was"), from = field("from").firstOrNull(), links = field("see").flatMap { it.split(' ') }.filter { it.isNotBlank() })
    }

    /** Life areas a memory can belong to, classified by keyword; knowledge depth is computed per area. [ask] hints, in English for the agent, what to ask about. */
    enum class Area(@androidx.annotation.StringRes private val labelId: Int, val ask: String, words: String, val known: Boolean = true) {
        PERSONAL(R.string.area_personal, "where they are from, their age, what they are like", Lexicon["memory.area.personal"]),
        PEOPLE(R.string.area_people, "their family, partner, friends", Lexicon["memory.area.people"]),
        WORK(R.string.area_work, "what they do, their projects, their colleagues", Lexicon["memory.area.work"]),
        HEALTH(R.string.area_health, "only if they bring it up", Lexicon["memory.area.health"]),
        TASTES(R.string.area_tastes, "music, food, films, what they enjoy", Lexicon["memory.area.tastes"]),
        ROUTINES(R.string.area_routines, "when they get up, when they work, their habits", Lexicon["memory.area.routines"]),
        INTERESTS(R.string.area_interests, "the topics they follow: politics, sports, science", Lexicon["memory.area.interests"]),
        GOALS(R.string.area_goals, "what they want to achieve, their plans", Lexicon["memory.area.goals"]),
        PLACES(R.string.area_places, "their home, neighbourhood, the places they go", Lexicon["memory.area.places"]),
        /**
         * The owner's recent mood (tired, worried, happy). Transient: it expires after [MOOD_DAYS] and is excluded
         * from knowledge depth.
         */
        MOOD(R.string.area_mood, "", Lexicon["memory.area.mood"], known = false),
        ;

        private val pattern = Regex("\\b($words)\\b")

        /** The area's display name in the current language. */
        val label: String get() = t(labelId)

        companion object {
            /** Classifies [text] by keyword matches (earlier areas win ties); [PERSONAL] when nothing matches. */
            fun of(text: String): Area {
                val t = Commands.normalize(text)
                return entries.maxBy { a -> a.pattern.findAll(t).count() * 10 - a.ordinal }.takeIf { it.pattern.containsMatchIn(t) } ?: PERSONAL
            }

            fun named(name: String?): Area? = entries.firstOrNull { it.name.equals(name?.trim(), ignoreCase = true) }
                ?: if (Commands.normalize(name.orEmpty()) in Lexicon.words("memory.area_name.mood")) MOOD else null

            /** The areas that count toward knowledge depth (all but [MOOD]). */
            val KNOWN get() = entries.filter { it.known }
        }
    }

    /** Knowledge depth of an area, from a score where a stated fact counts 2 and an inference 1 (see [depth]). */
    enum class Depth(@androidx.annotation.StringRes private val labelId: Int) {
        NONE(R.string.depth_none), LITTLE(R.string.depth_little), SOME(R.string.depth_some), WELL(R.string.depth_well);

        val label get() = t(labelId)
    }

    fun depth(area: Area, list: List<Item> = items): Depth {
        // Conversation threads (what was talked about, what is pending) say nothing about the owner: not counted.
        val score = list.filter { it.area == area && !it.conversation }.sumOf { if (it.confirmed) 2 else 1 }
        return when {
            score == 0 -> Depth.NONE
            score < 5 -> Depth.LITTLE
            score < 12 -> Depth.SOME
            else -> Depth.WELL
        }
    }

    val items = CopyOnWriteArrayList<Item>()

    /** Whether new memories may be stored; `false` pauses learning, existing memories stay until deleted. */
    @Volatile var learning = true

    private var file: File? = null

    /** Called after each change, so the owner agent's persona is regenerated from the memories. */
    @Volatile var onChange: () -> Unit = {}

    /** Hooks to store or remove a memory in ZeroClaw ([PhoneMemory]); no-ops in JVM unit tests. */
    @Volatile var onPut: (Item) -> Unit = {}
    @Volatile var onDrop: (Item) -> Unit = {}

    /** Whether memories previously kept only on the phone have been migrated to ZeroClaw. */
    @Volatile var migrated = false

    /**
     * Replaces the local copy with the list currently held by ZeroClaw. Inferences without a date not heard for
     * [STALE_DAYS] are forgotten, and the list is capped at [MAX]; both are forgotten in ZeroClaw too ([onDrop]).
     */
    @Synchronized
    fun replace(list: List<Item>, now: Long = System.currentTimeMillis()) {
        val (stale, kept) = list.partition { !it.confirmed && it.on == null && now - it.at > STALE_DAYS * 86_400_000L }
        items.clear()
        items += kept.sortedBy { it.at }
        val gone = stale + cap()
        save()
        gone.forEach(onDrop)
    }

    /** Removes and returns the items above [MAX]: the oldest inferences without a date first, then the oldest of the rest. */
    private fun cap(except: Item? = null): List<Item> {
        val over = items.size - MAX
        if (over <= 0) return emptyList()
        return items.filter { it !== except }.sortedWith(compareBy({ it.confirmed || it.on != null }, { it.at })).take(over)
            .also { items.removeAll(it.toSet()) }
    }

    @Synchronized
    fun load(file: File) {
        this.file = file
        items.clear()
        if (!file.exists()) return
        runCatching {
            val json = JSONObject(file.readSealed())
            learning = json.optBoolean("learning", true)
            migrated = json.optBoolean("migrated", false)
            val list = json.getJSONArray("items")
            for (i in 0 until list.length()) list.getJSONObject(i).let {
                val text = it.getString("text")
                val id = it.getLong("id")
                items += Item(
                    id, text, it.getBoolean("confirmed"), it.getLong("at"), Area.named(it.optString("area")) ?: Area.of(text),
                    it.optString("key").ifEmpty { "profile-$id" }, it.optBoolean("conversation", false), it.optString("on").ifEmpty { null },
                    it.optJSONArray("was").strings(), it.optString("from").ifEmpty { null }, it.optJSONArray("links").strings(),
                )
            }
        }
    }

    @Synchronized
    private fun save() {
        file?.writeSealed(
            JSONObject().put("learning", learning).put("migrated", migrated).put("items", JSONArray(items.map {
                JSONObject().put("id", it.id).put("text", it.text).put("confirmed", it.confirmed).put("at", it.at).put("area", it.area.name)
                    .put("key", it.key).put("conversation", it.conversation).put("on", it.on ?: "")
                    .put("was", JSONArray(it.was)).put("from", it.from ?: "").put("links", JSONArray(it.links))
            })).toString(),
        )
        onChange()
    }

    /**
     * Stores [text]; a duplicate (after normalization) updates the existing item, and confirming it turns an inference
     * into a fact. [replaces] names an earlier memory this one updates (matched like [forget]): it is forgotten, unless
     * the owner told it and this one is only inferred, in which case both stay. [conversation] stores a thread of the
     * conversation rather than a profile fact, always as inferred. A replaced memory is kept in [Item.was] rather than
     * lost; [from] is the owner's words in the turn; [related] names other memories to link to (`;`-separated, matched
     * like [forget]).
     */
    @Synchronized
    fun remember(
        text: String, confirmed: Boolean, now: Long = System.currentTimeMillis(), area: Area? = null, on: String? = null,
        replaces: String? = null, conversation: Boolean = false, from: String? = null, related: String? = null,
    ): String {
        val clean = text.trim().removeSuffix(".")
        if (clean.isEmpty()) return "Nothing to remember."
        if (!learning) return "The owner paused learning: nothing was saved."
        val told = confirmed && !conversation
        val old = replaces?.takeIf { it.isNotBlank() }?.let(::matching).orEmpty()
        // A fact the owner told is never replaced by an inference.
        val replaced = old.takeUnless { !told && it.any { o -> o.confirmed } }.orEmpty()
        items.removeAll(replaced.toSet())
        val until = java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        val history = replaced.flatMap { it.was + "${it.text.oneLine()} (until $until)" }
        val inherited = replaced.flatMap { it.links }
        val linked = related.orEmpty().split(';').filter { it.isNotBlank() }.flatMap(::matching).map { it.key }
        val source = from?.oneLine()?.takeIf { it.isNotEmpty() }?.take(MAX_FROM)
        val same = items.firstOrNull { Commands.normalize(it.text) == Commands.normalize(clean) }
        val base = same ?: Item(now, clean, told, now, area ?: Area.of(clean), if (conversation) "conversation-$now" else "profile-$now", conversation, on)
        val kept = base.copy(
            // A conversation memory stored again as a fact is promoted to the profile, keeping its key.
            confirmed = base.confirmed || told, at = now, area = area ?: base.area, conversation = base.conversation && conversation, on = on ?: base.on,
            was = (base.was + history).takeLast(MAX_WAS), from = source ?: base.from,
            links = (base.links + inherited + linked).distinct().filter { it != base.key && it !in replaced.map { r -> r.key } },
        )
        if (same != null) items[items.indexOf(same)] = kept else items += kept
        val gone = replaced + cap(except = kept)
        save()
        gone.forEach(onDrop)
        onPut(kept)
        return (if (told) "Remembered: $clean." else "Remembered, as something you inferred: $clean.") + when {
            replaces.isNullOrBlank() -> ""
            old.isEmpty() -> " Nothing matched \"$replaces\" to replace: say the earlier memory more exactly."
            replaced.isEmpty() -> " The owner told you \"${old.joinToString("; ") { it.text }}\": kept too. Ask the owner which is right."
            else -> " It replaces: ${replaced.joinToString("; ") { it.text }}."
        }
    }

    /**
     * The memories [text] names: an exact match, or else those containing it when [text] has at least [MIN_FORGET]
     * characters and matches at most [MAX_FORGET] items; none when too vague.
     */
    private fun matching(text: String): List<Item> {
        val n = Commands.normalize(text)
        return items.filter { Commands.normalize(it.text) == n }.ifEmpty {
            items.filter { n.length >= MIN_FORGET && n in Commands.normalize(it.text) }.takeIf { it.size <= MAX_FORGET }.orEmpty()
        }
    }

    /** Deletes the memories [text] names ([matching]). Returns the number deleted (0 when too vague). */
    @Synchronized
    fun forget(text: String): Int {
        val gone = matching(text)
        items.removeAll(gone.toSet())
        if (gone.isNotEmpty()) save()
        gone.forEach(onDrop)
        return gone.size
    }

    @Synchronized
    fun forget(id: Long) {
        val gone = items.firstOrNull { it.id == id } ?: return
        items.remove(gone)
        save()
        onDrop(gone)
    }

    @Synchronized
    fun pause(paused: Boolean) {
        learning = !paused
        save()
    }

    /**
     * What is remembered about [about]: the memories whose text (or earlier version) shares a word of at least three
     * letters with it, then the memories linked to them in either direction (one step), each with its earlier versions
     * and the owner's words it came from. Without [about], the whole profile ([describe]).
     */
    fun recall(about: String?, now: Long = System.currentTimeMillis()): String {
        val words = Commands.normalize(about.orEmpty()).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 3 }.toSet()
        if (words.isEmpty()) return describe(now)
        fun hits(item: Item) = (listOf(item.text) + item.was).any { t -> Commands.normalize(t).split(Regex("[^\\p{L}\\p{N}]+")).any { it in words } }
        val found = items.filter(::hits).sortedByDescending { it.at }.take(MAX_RECALL)
        if (found.isEmpty()) return "Nothing remembered about \"$about\"."
        val keys = found.map { it.key }.toSet()
        val near = items.filter { it.key !in keys && (it.key in found.flatMap { f -> f.links } || it.links.any { l -> l in keys }) }
        fun show(item: Item) = "- ${item.text} (${if (item.confirmed) "told" else "inferred"}, ${item.area.label})" +
            item.was.joinToString("") { "\n  before: $it" } + (item.from?.let { "\n  from the owner's words: \"$it\"" } ?: "")
        return "About \"$about\":\n" + found.joinToString("\n", transform = ::show) +
            (if (near.isEmpty()) "" else "\nRelated:\n" + near.joinToString("\n", transform = ::show))
    }

    /** Builds the memory section of the owner agent's prompt: facts, inferences, stale items and recent moods, grouped by area. */
    fun describe(now: Long = System.currentTimeMillis()): String {
        // Conversation memories are excluded: ZeroClaw's own recall returns them.
        // Moods within [MOOD_DAYS] are listed separately with their dates; older ones are omitted.
        val moods = items.filter { it.area == Area.MOOD && now - it.at < MOOD_DAYS * 86_400_000L }.sortedByDescending { it.at }
        val profile = items.filterNot { it.conversation || it.area == Area.MOOD }
        if (profile.isEmpty() && moods.isEmpty()) return "You do not know anything about the owner yet."
        // Items not refreshed within [FADE_DAYS] may be outdated and are marked as such; dated items (a birthday) never fade.
        val (faded, fresh) = profile.partition { it.on == null && now - it.at > FADE_DAYS * 86_400_000L }
        val (facts, guesses) = fresh.partition { it.confirmed }
        fun list(of: List<Item>) = of.groupBy { it.area }.toSortedMap().entries.joinToString("\n") { (area, them) ->
            "${area.label}:\n" + them.joinToString("\n") { "- ${it.text}" }
        }
        return buildString {
            if (facts.isNotEmpty()) appendLine("What the owner told you:\n" + list(facts))
            if (guesses.isNotEmpty()) appendLine("What you inferred (not confirmed; ask before relying on it):\n" + list(guesses))
            if (faded.isNotEmpty()) appendLine("Unsure now (learned long ago and not heard since; it may have changed: " +
                "confirm it with the owner, once and lightly, before relying on it, and remember it again when they do):\n" + list(faded))
            if (moods.isNotEmpty()) appendLine(
                "How they have been lately (most recent first; let it shape your tone: gentler when tired or worried, " +
                    "lighter when happy; ask about it once, never insist):\n" +
                    moods.joinToString("\n") { "- " + java.time.Instant.ofEpochMilli(it.at).atZone(java.time.ZoneId.systemDefault()).toLocalDate() + ": " + it.text },
            )
        }.trim()
    }

    /**
     * Builds the agent's answer material for "how well do you know me": depth per area and the areas with little
     * knowledge where a question would help (health excluded, never asked about unprompted).
     */
    fun profile(list: List<Item> = items): String {
        val lines = Area.KNOWN.joinToString("\n") { a ->
            val mine = list.filter { it.area == a && !it.conversation }
            val facts = mine.count { it.confirmed }
            "- ${a.label}: ${depth(a, list).label} ($facts told, ${mine.size - facts} inferred)"
        }
        val gaps = Area.KNOWN.filter { it != Area.HEALTH && depth(it, list) <= Depth.LITTLE }
        return "How well you know the owner, by area:\n$lines" +
            (if (gaps.isEmpty()) "" else "\nYou know little about: " + gaps.joinToString("; ") { "${it.label} (${it.ask})" } + ".") +
            "\nTell it warmly and honestly, in a few sentences, not as a list; offer to learn more where you know little."
    }

    private const val MAX = 200

    /** Metadata lines of an entry's [content] after its text. */
    private val FIELDS = listOf("was", "from", "see")

    /** Earlier versions kept per memory. */
    private const val MAX_WAS = 3

    /** Characters of the owner's words kept as a memory's source. */
    private const val MAX_FROM = 200

    /** Memories a [recall] by topic returns before related ones. */
    private const val MAX_RECALL = 12

    /** Days a mood stays in the agent's prompt. */
    const val MOOD_DAYS = 14

    /** Days without a refresh after which a memory is presented as uncertain. */
    const val FADE_DAYS = 180

    /** Days without a refresh after which an inference without a date is forgotten at the next sync; told facts stay. */
    const val STALE_DAYS = 180

    /** Minimum query length for a partial-match forget; shorter queries only delete exact matches. */
    const val MIN_FORGET = 4

    /** Maximum number of memories a partial-match forget may delete; broader matches delete nothing. */
    const val MAX_FORGET = 3
}

/** The strings of a JSON array, or none when it is absent. */
private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else (0 until length()).map { getString(it) }

/** The text on one line, so it fits one metadata line of [Memory.content]. */
private fun String.oneLine() = replace(Regex("\\s+"), " ").trim()
