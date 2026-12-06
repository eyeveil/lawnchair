package app.lawnchair.allapps

import org.junit.Assert.assertEquals
import org.junit.Test

class DrawerSearchBarLayoutTest {

    @Test
    fun positionParsesStoredKeyAndFallsBackToTop() {
        assertEquals(DrawerSearchBarPosition.TOP, DrawerSearchBarPosition.fromString("top"))
        assertEquals(DrawerSearchBarPosition.BOTTOM, DrawerSearchBarPosition.fromString("bottom"))
        assertEquals(DrawerSearchBarPosition.TOP, DrawerSearchBarPosition.fromString("garbage"))
        assertEquals(DrawerSearchBarPosition.TOP, DrawerSearchBarPosition.fromString(""))
    }

    @Test
    fun searchBarRestsAboveNavigationBar() {
        assertEquals(66, DrawerSearchBarLayout.searchBarBottomMargin(navBarInset = 48, gap = 18))
        assertEquals(18, DrawerSearchBarLayout.searchBarBottomMargin(navBarInset = 0, gap = 18))
        assertEquals(66 + 140, DrawerSearchBarLayout.searchBarClearance(navBarInset = 48, gap = 18, searchBarHeight = 140))
    }

    @Test
    fun keyboardLiftIsImeHeightAboveNavigationBar() {
        assertEquals(0, DrawerSearchBarLayout.keyboardLift(imeInset = 0, navBarInset = 48))
        assertEquals(0, DrawerSearchBarLayout.keyboardLift(imeInset = 30, navBarInset = 48))
        assertEquals(752, DrawerSearchBarLayout.keyboardLift(imeInset = 800, navBarInset = 48))
    }

    @Test
    fun listBottomPaddingKeepsLastRowAboveBar() {
        // Resting: navigation bar + gap + bar.
        assertEquals(48 + 18 + 140, DrawerSearchBarLayout.listBottomPadding(48, 48, 18, 140, 0))
        // Keyboard open: the bar's lift adds to the padding.
        assertEquals(48 + 18 + 140 + 752, DrawerSearchBarLayout.listBottomPadding(48, 48, 18, 140, 752))
        // A larger base padding (navigation bar scrim) wins.
        assertEquals(500, DrawerSearchBarLayout.listBottomPadding(500, 48, 18, 140, 0))
    }

    @Test
    fun contentTopClearsStatusBarOrSheetHandle() {
        assertEquals(84, DrawerSearchBarLayout.contentTopMargin(statusBarInset = 66, gap = 18, onSheet = false, sheetHandleHeight = 70))
        assertEquals(70, DrawerSearchBarLayout.contentTopMargin(statusBarInset = 66, gap = 18, onSheet = true, sheetHandleHeight = 70))
    }
}
