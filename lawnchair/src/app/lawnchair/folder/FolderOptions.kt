package app.lawnchair.folder

import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.folder.Folder
import com.android.launcher3.logging.StatsLogManager
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.views.ActivityContext
import com.android.launcher3.views.OptionsPopupView

/** The options menu behind the button in an open home screen folder's footer. */
object FolderOptions {

    @JvmStatic
    fun show(folder: Folder, anchor: View) {
        val activity = ActivityContext.lookupContext<Launcher>(folder.context)
        val coverMode = folder.info.hasOption(FolderInfo.FLAG_COVER_MODE)
        val bounds = Rect()
        activity.dragLayer.getDescendantRectRelativeToSelf(anchor, bounds)
        OptionsPopupView.show<Launcher>(
            activity,
            RectF(bounds),
            listOf(
                OptionsPopupView.OptionItem(
                    folder.context,
                    if (coverMode) R.string.folder_cover_mode_off else R.string.folder_cover_mode_on,
                    R.drawable.ic_apps,
                    StatsLogManager.LauncherEvent.IGNORE,
                ) {
                    folder.setCoverMode(!coverMode)
                    true
                },
                OptionsPopupView.OptionItem(
                    folder.context,
                    R.string.folder_sort_alphabetically,
                    R.drawable.ic_sort_by_alpha,
                    StatsLogManager.LauncherEvent.IGNORE,
                ) {
                    folder.sortAlphabetically()
                    true
                },
            ),
            true,
        )
    }
}
