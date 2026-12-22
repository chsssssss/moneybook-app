package io.github.chsssssss.moneybook.core.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TopLevelBackStacksTest {
    private enum class Tab { HOME, STATS, CARD }

    private var current = Tab.HOME
    private val stacks = mapOf(
        Tab.HOME to mutableListOf("home"),
        Tab.STATS to mutableListOf("stats"),
        Tab.CARD to mutableListOf("card"),
    )
    private val navigator = TopLevelBackStacks(
        stacks = stacks,
        startTab = Tab.HOME,
        currentTabProvider = { current },
        onTabChange = { current = it },
    )

    @Test
    fun switchingTabsKeepsEachBackStack() {
        navigator.navigate("settings")
        navigator.selectTab(Tab.STATS)
        navigator.navigate("search")

        navigator.selectTab(Tab.HOME)
        assertEquals(listOf("home", "settings"), navigator.currentStack)
        assertEquals(listOf("stats", "search"), navigator.stackOf(Tab.STATS))
    }

    @Test
    fun reselectingCurrentTabPopsToRoot() {
        navigator.navigate("settings")
        navigator.navigate("search")
        navigator.selectTab(Tab.HOME)
        assertEquals(listOf("home"), navigator.currentStack)
    }

    @Test
    fun backPopsWithinTabThenReturnsToStartTab() {
        navigator.selectTab(Tab.CARD)
        navigator.navigate("settings")

        assertTrue(navigator.goBack())
        assertEquals(Tab.CARD, navigator.currentTab)
        assertEquals(listOf("card"), navigator.currentStack)

        assertTrue(navigator.goBack())
        assertEquals(Tab.HOME, navigator.currentTab)
    }

    @Test
    fun backOnStartTabRootIsNotHandled() {
        assertFalse(navigator.goBack())
        assertEquals(Tab.HOME, navigator.currentTab)
    }

    @Test
    fun navigatingToSameKeyTwiceDoesNotDuplicate() {
        navigator.navigate("settings")
        navigator.navigate("settings")
        assertEquals(listOf("home", "settings"), navigator.currentStack)
    }

    @Test
    fun visibleTabsStackCurrentTabOverStartTab() {
        assertEquals(listOf(Tab.HOME), navigator.visibleTabs)
        navigator.selectTab(Tab.STATS)
        assertEquals(listOf(Tab.HOME, Tab.STATS), navigator.visibleTabs)
    }

    @Test
    fun replaceSwapsTopScreenButKeepsTabRoot() {
        navigator.selectTab(Tab.CARD)
        navigator.navigate("catalogSearch")
        navigator.replace("cardEdit")
        assertEquals(listOf("card", "cardEdit"), navigator.currentStack)

        navigator.goBack()
        navigator.replace("cardEdit")
        assertEquals(listOf("card", "cardEdit"), navigator.currentStack)
    }

    @Test
    fun navigateIfAbsentKeepsScreenThatIsAlreadyOpen() {
        navigator.navigateIfAbsent("entry")
        navigator.navigate("accountEdit")
        navigator.navigateIfAbsent("entry")
        assertEquals(listOf("home", "entry", "accountEdit"), navigator.currentStack)
    }
}
