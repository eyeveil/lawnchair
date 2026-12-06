package app.lawnchair.icons.customimage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.graphics.drawable.toDrawable
import app.lawnchair.icons.CustomAdaptiveIconDrawable
import app.lawnchair.icons.picker.IconPickerItem
import app.lawnchair.icons.picker.IconType
import com.android.launcher3.util.ComponentKey
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/** Reads, writes, and deletes the PNG files behind custom image icon overrides. */
object CustomIconImageStore {
    private const val TAG = "CustomIconImageStore"

    private fun directory(context: Context) = File(context.filesDir, CustomIconImages.DIRECTORY)

    fun fileFor(context: Context, target: ComponentKey): File = File(directory(context), CustomIconImages.fileNameFor(target.toString()))

    /**
     * Decodes [uri], center-crops it to a square, saves it as the PNG for [target], and
     * returns the override item that points at it. Blocking; call off the main thread.
     */
    @Throws(IOException::class)
    fun save(context: Context, uri: Uri, target: ComponentKey): IconPickerItem {
        val source = decode(context, uri)
        // The P+ decoder already returns the centered square; this crop is then the whole
        // bitmap. The older decoder returns the downsampled full image.
        val crop = CustomIconImages.centerCrop(source.width, source.height)
        val size = CustomIconImages.outputSize(crop.size)
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        Canvas(output).drawBitmap(
            source,
            Rect(crop.left, crop.top, crop.left + crop.size, crop.top + crop.size),
            Rect(0, 0, size, size),
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
        )
        source.recycle()

        val bytes = ByteArrayOutputStream().use { stream ->
            if (!output.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                throw IOException("PNG encoding failed")
            }
            stream.toByteArray()
        }
        output.recycle()

        val file = fileFor(context, target)
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeBytes(bytes)
        if (!temp.renameTo(file)) {
            temp.delete()
            throw IOException("Could not move icon into place: $file")
        }
        return IconPickerItem(
            packPackageName = CustomIconImages.PACK_MARKER,
            drawableName = file.name,
            label = CustomIconImages.versionLabel(bytes),
            type = IconType.Normal,
        )
    }

    /** Loads the saved image named [fileName], or null when it is missing or unreadable. */
    fun load(context: Context, fileName: String): Drawable? {
        if (!CustomIconImages.isValidFileName(fileName)) return null
        val file = File(directory(context), fileName)
        if (!file.isFile) return null
        val bitmap = BitmapFactory.decodeFile(file.path) ?: return null
        // Fill the whole visible icon so the user's icon shape clips the image, the way
        // Lawnchair shapes every other adaptive icon.
        val image = InsetDrawable(
            BitmapDrawable(context.resources, bitmap),
            CustomIconImages.adaptiveLayerInset(CustomAdaptiveIconDrawable.getExtraInsetFraction()),
        )
        return CustomAdaptiveIconDrawable(image, Color.TRANSPARENT.toDrawable())
    }

    fun delete(context: Context, target: ComponentKey) {
        val file = fileFor(context, target)
        if (file.exists() && !file.delete()) Log.w(TAG, "Could not delete $file")
    }

    fun deleteAll(context: Context) {
        directory(context).deleteRecursively()
    }

    private fun decode(context: Context, uri: Uri): Bitmap {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder applies EXIF rotation, so camera photos come out upright.
            val source = ImageDecoder.createSource(resolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                // Decode only the centered square, downsampled, so a long panorama never
                // allocates its full width.
                val plan = CustomIconImages.croppedDecode(info.size.width, info.size.height)
                decoder.setTargetSampleSize(plan.sampleSize)
                val crop = plan.crop
                decoder.crop = Rect(crop.left, crop.top, crop.left + crop.size, crop.top + crop.size)
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Not an image: $uri")
        val options = BitmapFactory.Options().apply {
            inSampleSize = CustomIconImages.sampleSize(bounds.outWidth, bounds.outHeight)
        }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("Could not decode $uri")
    }
}
