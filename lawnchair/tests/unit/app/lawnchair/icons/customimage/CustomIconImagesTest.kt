package app.lawnchair.icons.customimage

import app.lawnchair.icons.customimage.CustomIconImages.SquareCrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomIconImagesTest {

    @Test
    fun centerCropOfLandscapeTakesMiddleSquare() {
        assertEquals(SquareCrop(left = 100, top = 0, size = 300), CustomIconImages.centerCrop(500, 300))
    }

    @Test
    fun centerCropOfPortraitTakesMiddleSquare() {
        assertEquals(SquareCrop(left = 0, top = 350, size = 1080), CustomIconImages.centerCrop(1080, 1780))
    }

    @Test
    fun centerCropOfSquareIsWholeImage() {
        assertEquals(SquareCrop(0, 0, 64), CustomIconImages.centerCrop(64, 64))
    }

    @Test
    fun centerCropWithOddMarginRoundsDown() {
        assertEquals(SquareCrop(left = 0, top = 1, size = 10), CustomIconImages.centerCrop(10, 13))
    }

    @Test(expected = IllegalArgumentException::class)
    fun centerCropRejectsEmptyImage() {
        CustomIconImages.centerCrop(0, 10)
    }

    @Test
    fun outputSizeCapsLargeImagesAndNeverUpscales() {
        assertEquals(CustomIconImages.MAX_OUTPUT_SIZE, CustomIconImages.outputSize(4000))
        assertEquals(96, CustomIconImages.outputSize(96))
    }

    @Test
    fun sampleSizeKeepsShortEdgeAtOrAboveTarget() {
        assertEquals(1, CustomIconImages.sampleSize(800, 600, targetSize = 512))
        assertEquals(2, CustomIconImages.sampleSize(4000, 1024, targetSize = 512))
        assertEquals(4, CustomIconImages.sampleSize(4032, 3024, targetSize = 512))
        assertEquals(1, CustomIconImages.sampleSize(100, 100, targetSize = 512))
        for ((w, h) in listOf(4032 to 3024, 12000 to 9000, 513 to 513)) {
            val sample = CustomIconImages.sampleSize(w, h)
            assertTrue(minOf(w, h) / sample >= CustomIconImages.MAX_OUTPUT_SIZE)
        }
    }

    @Test
    fun fileNameIsStablePerTargetAndDistinctAcrossTargets() {
        val a = "com.example/.Main#0"
        val b = "com.example/.Main#10"
        assertEquals(CustomIconImages.fileNameFor(a), CustomIconImages.fileNameFor(a))
        assertNotEquals(CustomIconImages.fileNameFor(a), CustomIconImages.fileNameFor(b))
    }

    @Test
    fun fileNameIsSafeAndAcceptedByValidator() {
        val name = CustomIconImages.fileNameFor("../../evil/.Main#0")
        assertTrue(name.matches(Regex("icon_[0-9a-f]{32}\\.png")))
        assertTrue(CustomIconImages.isValidFileName(name))
    }

    @Test
    fun validatorRejectsPathsAndForeignNames() {
        assertFalse(CustomIconImages.isValidFileName("../icon_${"0".repeat(32)}.png"))
        assertFalse(CustomIconImages.isValidFileName("icon_${"0".repeat(32)}.png.tmp"))
        assertFalse(CustomIconImages.isValidFileName("ic_launcher"))
        assertFalse(CustomIconImages.isValidFileName(""))
    }

    @Test
    fun versionLabelChangesWithContent() {
        val first = CustomIconImages.versionLabel(byteArrayOf(1, 2, 3))
        assertEquals(first, CustomIconImages.versionLabel(byteArrayOf(1, 2, 3)))
        assertNotEquals(first, CustomIconImages.versionLabel(byteArrayOf(1, 2, 4)))
    }

    @Test
    fun markerIsNotAPackageName() {
        assertTrue(CustomIconImages.isCustomImage(CustomIconImages.PACK_MARKER))
        assertFalse(CustomIconImages.isCustomImage(""))
        assertFalse(CustomIconImages.isCustomImage("app.lawnchair.lawnicons"))
        assertTrue(':' in CustomIconImages.PACK_MARKER)
    }

    @Test
    fun adaptiveLayerInsetMatchesVisibleArea() {
        // Layers are 1.5x the icon; the visible icon starts 1/6 of the layer in.
        assertEquals(1f / 6f, CustomIconImages.adaptiveLayerInset(0.25f), 1e-6f)
    }
}
