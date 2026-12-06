package app.lawnchair.icons.customimage

import java.security.MessageDigest

/**
 * Pure geometry and naming rules for icons the user picks from an image file.
 *
 * A custom image override is an [app.lawnchair.icons.picker.IconPickerItem] whose
 * `packPackageName` is [PACK_MARKER] and whose `drawableName` is the PNG file name inside
 * [DIRECTORY] under the app's files dir. The marker contains a colon, so it can never match
 * an installed icon pack's package name.
 */
object CustomIconImages {
    const val PACK_MARKER = "lawnchair:custom-image"
    const val DIRECTORY = "custom_icons"

    /** Largest edge of the saved PNG, in pixels. Launcher icons never render larger. */
    const val MAX_OUTPUT_SIZE = 512

    /** Cap on decoded bitmap pixels (about 16 MB as ARGB_8888), whatever the image shape. */
    const val MAX_DECODE_PIXELS = 4_000_000L

    private const val FILE_PREFIX = "icon_"
    private const val FILE_SUFFIX = ".png"
    private const val HASH_HEX_LENGTH = 32
    private val FILE_NAME_REGEX = Regex("^$FILE_PREFIX[0-9a-f]{$HASH_HEX_LENGTH}\\$FILE_SUFFIX$")

    /**
     * Inset, as a fraction of an adaptive icon layer, that makes a drawable in that layer
     * cover exactly the visible icon area. Adaptive icon layers extend [extraInset] of the
     * icon size past each edge (1/4 on Android), so the visible area starts
     * `extraInset / (1 + 2 * extraInset)` into the layer.
     */
    fun adaptiveLayerInset(extraInset: Float = 0.25f): Float = extraInset / (1 + 2 * extraInset)

    /** The largest centered square inside a [width] by [height] image. */
    data class SquareCrop(val left: Int, val top: Int, val size: Int)

    fun isCustomImage(packPackageName: String): Boolean = packPackageName == PACK_MARKER

    fun centerCrop(width: Int, height: Int): SquareCrop {
        require(width > 0 && height > 0) { "image size must be positive: ${width}x$height" }
        val size = minOf(width, height)
        return SquareCrop(left = (width - size) / 2, top = (height - size) / 2, size = size)
    }

    /** Edge of the saved square: the crop size, capped at [maxSize]. Never upscales. */
    fun outputSize(cropSize: Int, maxSize: Int = MAX_OUTPUT_SIZE): Int {
        require(cropSize > 0 && maxSize > 0)
        return minOf(cropSize, maxSize)
    }

    /**
     * Power-of-two decoder sample size for a [width] by [height] decode. It is the largest
     * size that keeps the short edge at or above [targetSize], so the result still fills the
     * output, raised further until the decoded bitmap has at most [maxPixels] pixels.
     */
    fun sampleSize(
        width: Int,
        height: Int,
        targetSize: Int = MAX_OUTPUT_SIZE,
        maxPixels: Long = MAX_DECODE_PIXELS,
    ): Int {
        require(width > 0 && height > 0 && targetSize > 0 && maxPixels > 0)
        val shortEdge = minOf(width, height)
        var sample = 1
        while (shortEdge / (sample * 2) >= targetSize) sample *= 2
        while (decodedPixels(width, height, sample) > maxPixels) sample *= 2
        return sample
    }

    /** Pixels in a [width] by [height] image decoded at [sample], rounding each edge up. */
    fun decodedPixels(width: Int, height: Int, sample: Int): Long = ceilDiv(width, sample).toLong() * ceilDiv(height, sample)

    /**
     * Plan for decoding only the centered square of a [width] by [height] image.
     * [crop] is in the coordinates of the image after downsampling by [sampleSize].
     */
    data class CroppedDecode(val sampleSize: Int, val crop: SquareCrop)

    fun croppedDecode(width: Int, height: Int): CroppedDecode {
        val square = minOf(width, height)
        val sample = sampleSize(square, square)
        // Decoders round sampled edges up or down; the floor fits inside either.
        val crop = centerCrop(maxOf(1, width / sample), maxOf(1, height / sample))
        return CroppedDecode(sample, crop)
    }

    private fun ceilDiv(value: Int, divisor: Int): Int = (value + divisor - 1) / divisor

    /** Stable file name for an override target, such as `ComponentKey.toString()`. */
    fun fileNameFor(targetKey: String): String = FILE_PREFIX + sha256Hex(targetKey.toByteArray()).take(HASH_HEX_LENGTH) + FILE_SUFFIX

    /** True only for names [fileNameFor] produces, so a stored name cannot escape [DIRECTORY]. */
    fun isValidFileName(name: String): Boolean = FILE_NAME_REGEX.matches(name)

    /**
     * Short fingerprint of the saved PNG bytes. It goes in the override's label so that
     * picking a new image for the same target changes the icon-cache freshness state.
     */
    fun versionLabel(pngBytes: ByteArray): String = "image:" + sha256Hex(pngBytes).take(16)

    private fun sha256Hex(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
