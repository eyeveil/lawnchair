package app.lawnchair.allapps

import kotlin.math.max

/** Where the app drawer search bar sits. */
enum class DrawerSearchBarPosition(val key: String) {
    TOP("top"),
    BOTTOM("bottom"),
    ;

    companion object {
        fun fromString(value: String): DrawerSearchBarPosition = entries.firstOrNull { it.key == value } ?: TOP
    }
}

/**
 * Layout math for the bottom search bar. All values are pixels measured from the edges of the
 * all-apps container, which spans the whole window.
 */
object DrawerSearchBarLayout {

    /** Distance from the container bottom to the resting search bar's bottom edge. */
    fun searchBarBottomMargin(navBarInset: Int, gap: Int): Int = navBarInset + gap

    /** Distance from the container bottom to the resting search bar's top edge. */
    fun searchBarClearance(navBarInset: Int, gap: Int, searchBarHeight: Int): Int = searchBarBottomMargin(navBarInset, gap) + searchBarHeight

    /**
     * How far the search bar moves up so it sits on the keyboard. The IME inset includes the
     * navigation bar the bar already clears, so only the part above it counts.
     */
    fun keyboardLift(imeInset: Int, navBarInset: Int): Int = max(0, imeInset - navBarInset)

    /** Bottom padding of the app lists so their last row ends above the search bar. */
    fun listBottomPadding(
        basePadding: Int,
        navBarInset: Int,
        gap: Int,
        searchBarHeight: Int,
        keyboardLift: Int,
    ): Int = max(basePadding, searchBarClearance(navBarInset, gap, searchBarHeight) + keyboardLift)

    /**
     * Bottom margin of the work profile button. The button's translation already lifts it by the
     * larger of the navigation bar and keyboard insets, as [keyboardLift] does for the bar, so the
     * margin only adds the bar and its gap.
     */
    fun workButtonBottomMargin(baseMargin: Int, gap: Int, searchBarHeight: Int): Int = baseMargin + gap + searchBarHeight

    /**
     * Top margin of the header and app lists when no search bar sits above them. A bottom sheet
     * already pads the container below the status bar, so it only clears the drag handle.
     */
    fun contentTopMargin(statusBarInset: Int, gap: Int, onSheet: Boolean, sheetHandleHeight: Int): Int = if (onSheet) sheetHandleHeight else statusBarInset + gap
}
