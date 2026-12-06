package app.lawnchair.search

import app.lawnchair.allapps.DrawerSearchBarPosition
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import com.android.launcher3.Utilities
import com.android.launcher3.allapps.ActivityAllAppsContainerView
import com.android.launcher3.allapps.search.AllAppsSearchUiDelegate
import com.android.launcher3.allapps.search.SearchAdapterProvider
import com.android.launcher3.views.ActivityContext

class LawnchairSearchUiDelegate(private val appsView: ActivityAllAppsContainerView<*>) : AllAppsSearchUiDelegate(appsView) {

    // The pref recreates the launcher on change, so reading it once is enough.
    private val searchBarAtBottom = PreferenceManager2.getInstance(appsView.context).let { prefs ->
        // The bar follows the keyboard through WindowInsetsAnimation, which needs Android 11.
        Utilities.ATLEAST_R &&
            !prefs.hideAppDrawerSearchBar.firstCached() &&
            prefs.drawerSearchBarPosition.firstCached() == DrawerSearchBarPosition.BOTTOM
    }

    override fun createMainAdapterProvider(): SearchAdapterProvider<*> {
        return LawnchairSearchAdapterProvider(ActivityContext.lookupContext(appsView.context), appsView)
    }

    override fun isSearchBarAtBottom() = searchBarAtBottom
}
