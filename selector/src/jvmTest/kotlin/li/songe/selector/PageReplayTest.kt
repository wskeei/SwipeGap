package li.songe.selector

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails

class PageReplayTest {
    private val samples = """
        {"package":"example.shop","pages":[
          {"structureComplete":true,"activity":"example.shop.Main","tree":{"name":"ScrollView","visibleToUser":true,"children":[
            {"name":"View","clickable":true,"children":[{"name":"ImageView","children":[]}]},
            {"name":"Button","desc":"Back","children":[]}
          ]}},
          {"structureComplete":true,"activity":"example.shop.MainOther","tree":{"name":"ScrollView","children":[]}},
          {"structureComplete":true,"activity":"example.shop.Other","tree":{"name":"ScrollView","children":[]}}
        ]}
    """.trimIndent()

    @Test
    fun checksRootRelationshipsAndActivityPrefixes() {
        val group = """
            {"activityIds":[".Main"],"rules":[
              {"matches":["ScrollView"]},
              {"matches":["ImageView <1 View[clickable=true][childCount=1] <1 ScrollView[visibleToUser=true]",
                          "View + Button[desc='Back'] <n ScrollView"]},
              {"matches":["ScrollView"],"excludeActivityIds":[".MainOther"]},
              {"matches":["ScrollView"],"activityIds":["example.shop.Other"]}
            ]}
        """.trimIndent()
        assertEquals(listOf(listOf(1, 2, 3), listOf(1), listOf(4)), replayPages(group, samples))
    }

    @Test
    fun appliesAlternativesAndExclusions() {
        val group = """
            {"rules":[
              {"matches":["ScrollView"],"anyMatches":["Missing","Button"]},
              {"matches":["ScrollView"],"excludeMatches":["ImageView"]},
              {"matches":["ScrollView"],"excludeAllMatches":["Missing","Button"]},
              {"matches":["Missing"],"anyMatches":["Button"]}
            ]}
        """.trimIndent()
        assertEquals(listOf(listOf(1), listOf(2, 3), listOf(2, 3)), replayPages(group, samples))
    }

    @Test
    fun refusesUnknownAndPrunedTopologyEvenWhenTheRemainingTreeMatches() {
        val group = """{"rules":[{"matches":["View <1 ScrollView"]}]}"""
        val marker = """"structureComplete":true,"""
        assertFails { replayPages(group, samples.replaceFirst(marker, "")) }
        assertFails { replayPages(group, samples.replaceFirst(marker, """"structureComplete":false,""")) }
    }

    @Test
    fun failsOnInvalidSelectorsOrEmptyGroups() {
        assertFails { replayPages("""{"rules":[{"matches":["View["]}]}""", samples) }
        assertFails { replayPages("""{"rules":[]}""", samples) }
    }
}
