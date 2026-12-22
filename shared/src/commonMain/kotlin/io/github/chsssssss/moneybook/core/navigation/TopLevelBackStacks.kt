package io.github.chsssssss.moneybook.core.navigation

/**
 * 하단 탭마다 백스택을 하나씩 두는 내비게이션 상태(ADR-0003).
 *
 * - 탭을 바꿔도 각 탭의 백스택은 유지된다.
 * - 지금 탭을 다시 누르면 그 탭의 루트로 돌아간다.
 * - 뒤로: 현재 탭 백스택에서 하나 꺼낸다. 루트라면 시작 탭으로 돌아가고, 시작 탭 루트면 처리하지 않는다(앱 종료).
 *
 * Compose와 무관한 순수 로직이라 commonTest에서 검증한다. [stacks]의 각 리스트는 비어 있으면 안 된다.
 */
class TopLevelBackStacks<Tab : Any, Key : Any>(
    private val stacks: Map<Tab, MutableList<Key>>,
    val startTab: Tab,
    private val currentTabProvider: () -> Tab,
    private val onTabChange: (Tab) -> Unit,
) {
    init {
        require(startTab in stacks) { "시작 탭의 백스택이 없습니다." }
        require(stacks.values.all { it.isNotEmpty() }) { "탭 백스택은 루트를 하나 이상 가져야 합니다." }
    }

    val currentTab: Tab get() = currentTabProvider()

    fun stackOf(tab: Tab): List<Key> = stacks.getValue(tab)

    val currentStack: List<Key> get() = stackOf(currentTab)

    /** 화면에 그릴 키 순서. 시작 탭이 아니면 시작 탭 백스택 위에 현재 탭 백스택을 쌓아 뒤로 가기가 시작 탭으로 이어진다. */
    val visibleTabs: List<Tab>
        get() = if (currentTab == startTab) listOf(startTab) else listOf(startTab, currentTab)

    fun selectTab(tab: Tab) {
        require(tab in stacks) { "알 수 없는 탭: $tab" }
        if (tab == currentTab) {
            popToRoot(tab)
        } else {
            onTabChange(tab)
        }
    }

    fun navigate(key: Key) {
        val stack = stacks.getValue(currentTab)
        if (stack.last() != key) stack.add(key)
    }

    /** [key]가 현재 탭에 이미 열려 있으면(맨 위가 아니어도) 그대로 두고, 없으면 연다. 입력하던 내용을 지키고 같은 화면이 겹치지 않게 한다. */
    fun navigateIfAbsent(key: Key) {
        if (key !in currentStack) navigate(key)
    }

    /**
     * 현재 화면을 [key]로 바꾼다(예: 상품 검색 → 카드 등록, 등록 후 뒤로 가면 검색이 아니라 카드 목록).
     * 탭 루트에서는 바꾸지 않고 위에 쌓는다.
     */
    fun replace(key: Key) {
        val stack = stacks.getValue(currentTab)
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
        navigate(key)
    }

    /** @return 뒤로 가기를 처리했으면 true, 시작 탭 루트라서 처리할 것이 없으면 false */
    fun goBack(): Boolean {
        val stack = stacks.getValue(currentTab)
        return when {
            stack.size > 1 -> {
                stack.removeAt(stack.lastIndex)
                true
            }
            currentTab != startTab -> {
                onTabChange(startTab)
                true
            }
            else -> false
        }
    }

    private fun popToRoot(tab: Tab) {
        val stack = stacks.getValue(tab)
        while (stack.size > 1) stack.removeAt(stack.lastIndex)
    }
}
