package org.rustlanglatam.zeroclaw.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class MemoryTest {

    private lateinit var file: File

    @Before
    fun clean() {
        file = File.createTempFile("memory", ".json").apply { delete() }
        Memory.load(file)
        Memory.learning = true
        Memory.onDrop = {}
    }

    @Test
    fun factsAndInferencesStayApart() {
        Memory.remember("Le gusta el jazz por la mañana", confirmed = true)
        Memory.remember("Suele poner la alarma a las 7", confirmed = false)
        val told = Memory.describe()
        assertTrue(told, told.startsWith("What the owner told you:\nTus gustos:\n- Le gusta el jazz por la mañana"))
        assertTrue(told, "What you inferred (not confirmed; ask before relying on it):\nTu día:\n- Suele poner la alarma a las 7" in told)
    }

    @Test
    fun oldMemoriesFadeUntilHeardAgainButDatedDaysDoNot() {
        val day = 86_400_000L
        Memory.remember("Trabaja en un banco", confirmed = true, now = 0)
        Memory.remember("Cumpleaños de Ana", confirmed = true, now = 0, on = "05-12")
        val later = (Memory.FADE_DAYS + 1) * day
        val old = Memory.describe(later)
        assertTrue(old, old.substringAfter("Unsure now").contains("Trabaja en un banco"))
        assertTrue(old, old.substringBefore("Unsure now").contains("Cumpleaños de Ana"))
        Memory.remember("Trabaja en un banco", confirmed = true, now = later)
        assertTrue(!Memory.describe(later).contains("Unsure now"))
    }

    @Test
    fun theSameThingTwiceIsOneMemoryAndAConfirmationSticks() {
        Memory.remember("Suele poner la alarma a las 7", confirmed = false)
        Memory.remember("suele poner la alarma a las 7.", confirmed = true)
        assertEquals(1, Memory.items.size)
        assertTrue(Memory.items.single().confirmed)
    }

    @Test
    fun itSurvivesARestartAndCanBeForgotten() {
        Memory.remember("Trabaja desde casa los viernes", confirmed = true)
        Memory.load(file)
        assertEquals("Trabaja desde casa los viernes", Memory.items.single().text)
        assertEquals(1, Memory.forget("viernes"))
        Memory.load(file)
        assertTrue(Memory.items.isEmpty())
    }

    @Test
    fun forgettingNeedsEnoughWordsAndNamesFew() {
        listOf("Le gusta el café", "Le gusta el té", "Le gusta la playa", "Le gusta el cine", "Vive en Madrid").forEach { Memory.remember(it, confirmed = true) }
        var dropped = 0
        Memory.onDrop = { dropped++ }
        assertEquals(0, Memory.forget("el")) // too short: matches nearly everything
        assertEquals(0, Memory.forget("le gusta")) // matches four memories: too ambiguous
        assertEquals(1, Memory.forget("le gusta el te")) // exact match
        assertEquals(1, Memory.forget("madrid"))
        assertEquals(2, dropped)
        assertEquals(3, Memory.items.size)
        Memory.onDrop = {}
    }

    @Test
    fun pausedLearningSavesNothing() {
        Memory.pause(true)
        assertEquals("The owner paused learning: nothing was saved.", Memory.remember("Le gusta el té", confirmed = true))
        assertTrue(Memory.items.isEmpty())
    }

    @Test
    fun eachMemoryHasAnArea() {
        assertEquals(Memory.Area.TASTES, Memory.Area.of("Le gusta el jazz por la mañana"))
        assertEquals(Memory.Area.WORK, Memory.Area.of("Trabaja con Laura en el proyecto del banco"))
        assertEquals(Memory.Area.INTERESTS, Memory.Area.of("Sigue la política de Chile"))
        assertEquals(Memory.Area.PERSONAL, Memory.Area.of("Es zurdo"))
        Memory.remember("Es zurdo", confirmed = true, area = Memory.Area.PERSONAL)
        Memory.load(file)
        assertEquals(Memory.Area.PERSONAL, Memory.items.single().area)
    }

    @Test
    fun howWellSheKnowsTheOwner() {
        assertEquals(Memory.Depth.NONE, Memory.depth(Memory.Area.TASTES))
        Memory.remember("Le gusta el jazz", confirmed = true)
        Memory.remember("Le encanta el café sin azúcar", confirmed = true)
        assertEquals(Memory.Depth.LITTLE, Memory.depth(Memory.Area.TASTES))
        Memory.remember("Su película favorita es Amélie", confirmed = true)
        assertEquals(Memory.Depth.SOME, Memory.depth(Memory.Area.TASTES))
        val profile = Memory.profile()
        assertTrue(profile, "- Tus gustos: algo (3 told, 0 inferred)" in profile)
        assertTrue(profile, "You know little about: Sobre ti" in profile)
        assertTrue(profile, "Tu salud" !in profile.substringAfter("You know little about"))
    }

    @Test
    fun keptInZeroClawByCategory() {
        val told = Memory.Item(5, "Le encanta el jazz", true, 5, Memory.Area.TASTES)
        assertEquals("profile:tastes:told", Memory.category(told))
        assertEquals(told, Memory.fromStore("profile-5", "Le encanta el jazz", "profile:tastes:told", 5))
        val guess = Memory.fromStore("profile-7", "Suele trabajar tarde", "profile:routines:inferred", 7)
        assertEquals(false, guess.confirmed)
        assertEquals(Memory.Area.ROUTINES, guess.area)
        // A memory stored by the agent itself is a conversation memory, counted like an inference.
        val talk = Memory.fromStore("pending_call", "Quedó en llamar a Laura el lunes", "conversation", 9)
        assertEquals(true, talk.conversation)
        assertEquals("pending_call", talk.key)
        assertEquals(Memory.Area.WORK, talk.area)
    }

    @Test
    fun aNewFactReplacesTheOldOneAlsoInZeroClaw() {
        Memory.remember("Vive en Lima", confirmed = true)
        val dropped = mutableListOf<String>()
        Memory.onDrop = { dropped += it.text }
        val answer = Memory.remember("Vive en Bogotá", confirmed = true, replaces = "vive en lima")
        assertEquals(listOf("Vive en Bogotá"), Memory.items.map { it.text })
        assertEquals(listOf("Vive en Lima"), dropped)
        assertTrue(answer, "It replaces: Vive en Lima" in answer)
    }

    @Test
    fun whatTheOwnerToldIsNotReplacedByAnInference() {
        Memory.remember("Trabaja en un banco", confirmed = true)
        val answer = Memory.remember("Trabaja en una escuela", confirmed = false, replaces = "trabaja en un banco")
        assertEquals(listOf("Trabaja en un banco" to true, "Trabaja en una escuela" to false), Memory.items.map { it.text to it.confirmed })
        assertTrue(answer, "Ask the owner which is right" in answer)
        // An inference is replaced by another inference.
        Memory.remember("Suele correr los lunes", confirmed = false)
        Memory.remember("Suele correr los martes", confirmed = false, replaces = "correr los lunes")
        assertTrue(Memory.items.none { it.text == "Suele correr los lunes" })
    }

    @Test
    fun aConversationThreadIsKeptApartAndAlwaysInferred() {
        Memory.remember("Quedó en contarme cómo le fue con Laura", confirmed = true, conversation = true)
        val item = Memory.items.single()
        assertTrue(item.conversation)
        assertEquals(false, item.confirmed)
        assertEquals("conversation", Memory.category(item))
        assertTrue(item.key.startsWith("conversation-"))
        assertEquals("You do not know anything about the owner yet.", Memory.describe())
    }

    @Test
    fun theCapHoldsAfterASyncAndDropsOldInferencesFirst() {
        val dropped = mutableListOf<Memory.Item>()
        Memory.onDrop = { dropped += it }
        val now = 1_000_000L
        val told = (1..150).map { Memory.Item(it.toLong(), "Hecho $it", true, now + it) }
        val guesses = (1..60).map { Memory.Item(1000L + it, "Idea $it", false, now + 1000 + it) }
        Memory.replace(told + guesses, now = now + 5000)
        assertEquals(200, Memory.items.size)
        assertEquals((1..10).map { "Idea $it" }, dropped.map { it.text })
        assertTrue(Memory.items.count { it.confirmed } == 150)
    }

    @Test
    fun oldInferencesAreForgottenAtSyncButToldFactsStay() {
        val day = 86_400_000L
        val now = (Memory.STALE_DAYS + 10) * day
        val dropped = mutableListOf<String>()
        Memory.onDrop = { dropped += it.text }
        Memory.replace(listOf(
            Memory.Item(1, "Trabaja en un banco", true, 0),
            Memory.Item(2, "Suele trabajar tarde", false, 0),
            Memory.Item(3, "Hablamos del viaje a Cusco", false, 0, conversation = true, key = "pending_trip"),
            Memory.Item(4, "Cumpleaños de Ana", false, 0, on = "05-12"),
            Memory.Item(5, "Le gusta el jazz", false, now - day),
        ), now = now)
        assertEquals(listOf("Suele trabajar tarde", "Hablamos del viaje a Cusco"), dropped)
        assertEquals(listOf("Trabaja en un banco", "Cumpleaños de Ana", "Le gusta el jazz"), Memory.items.map { it.text })
        assertTrue(Memory.describe(now).substringAfter("Unsure now").contains("Trabaja en un banco"))
    }

    @Test
    fun aReplacedMemoryStaysAsAnEarlierVersion() {
        Memory.remember("Vive en Lima", confirmed = true, now = 0)
        Memory.remember("Vive en Bogotá", confirmed = true, now = 1, replaces = "Vive en Lima", from = "Me mudé a Bogotá")
        val only = Memory.items.single()
        assertEquals("Vive en Bogotá", only.text)
        assertTrue(only.was.toString(), only.was.single().startsWith("Vive en Lima (until "))
        assertEquals("Me mudé a Bogotá", only.from)
        val recalled = Memory.recall("Lima")
        assertTrue(recalled, "before: Vive en Lima" in recalled && "from the owner's words: \"Me mudé a Bogotá\"" in recalled)
    }

    @Test
    fun recallBringsLinkedMemories() {
        Memory.remember("Su hermana se llama Ana", confirmed = true, now = 0)
        Memory.remember("Le regala libros por su cumpleaños", confirmed = false, now = 1, related = "hermana se llama Ana")
        Memory.remember("Trabaja en un banco", confirmed = true, now = 2)
        val recalled = Memory.recall("libros")
        assertTrue(recalled, recalled.startsWith("About \"libros\":\n- Le regala libros"))
        assertTrue(recalled, recalled.substringAfter("Related:").contains("Su hermana se llama Ana"))
        assertTrue(recalled, "banco" !in recalled)
        // Links count in both directions.
        assertTrue(Memory.recall("hermana").substringAfter("Related:").contains("Le regala libros"))
    }

    @Test
    fun recallWithoutATopicIsTheWholeProfile() {
        Memory.remember("Trabaja en un banco", confirmed = true)
        assertEquals(Memory.describe(), Memory.recall(null))
        assertEquals("Nothing remembered about \"jazz\".", Memory.recall("jazz"))
    }

    @Test
    fun historySourceAndLinksSurviveASync() {
        val item = Memory.Item(5, "Vive en Bogotá", true, 0, Memory.Area.PLACES, was = listOf("Vive en Lima (until 2026-12-13)"),
            from = "Me mudé a Bogotá", links = listOf("profile-1", "profile-2"))
        val back = Memory.fromStore(item.key, Memory.content(item), Memory.category(item), 0)
        assertEquals(item, back)
        // Text over several lines, as conversation threads may be, is kept whole.
        assertEquals("Hablamos del viaje\nQueda pendiente el hotel", Memory.fromStore("k", "Hablamos del viaje\nQueda pendiente el hotel", "conversation", 0).text)
    }

    @Test
    fun aSourceOverSeveralLinesStaysOneLine() {
        Memory.remember("Vive en Bogotá", confirmed = true, from = "Me mudé\na Bogotá")
        val item = Memory.items.single()
        assertEquals("Me mudé a Bogotá", item.from)
        assertEquals(item, Memory.fromStore(item.key, Memory.content(item), Memory.category(item), item.at))
    }

    @Test
    fun conversationThreadsDoNotCountTowardDepth() {
        repeat(6) { Memory.remember("Hablamos del proyecto de trabajo número $it", confirmed = false, conversation = true, area = Memory.Area.WORK) }
        assertEquals(Memory.Depth.NONE, Memory.depth(Memory.Area.WORK))
        Memory.remember("Trabaja en un banco", confirmed = true, area = Memory.Area.WORK)
        assertEquals(Memory.Depth.LITTLE, Memory.depth(Memory.Area.WORK))
        assertTrue(Memory.profile(), "(1 told, 0 inferred)" in Memory.profile())
    }
}
