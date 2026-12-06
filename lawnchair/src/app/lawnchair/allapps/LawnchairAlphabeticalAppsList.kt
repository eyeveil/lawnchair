package app.lawnchair.allapps

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import app.lawnchair.data.folder.FolderEntry
import app.lawnchair.data.folder.model.FolderViewModel
import app.lawnchair.predictions.UsageStatsRanker
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.util.categorizeAppsWithSystemAndGoogle
import app.lawnchair.util.observeOnce
import com.android.launcher3.InvariantDeviceProfile.OnIDPChangeListener
import com.android.launcher3.allapps.AllAppsStore
import com.android.launcher3.allapps.AppInfoComparator
import com.android.launcher3.allapps.AlphabeticalAppsList
import com.android.launcher3.allapps.AlphabeticalAppsList.FastScrollSectionInfo
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem
import com.android.launcher3.allapps.PrivateProfileManager
import com.android.launcher3.allapps.WorkProfileManager
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.views.ActivityContext
import com.patrykmichalik.opto.core.onEach
import java.util.function.Predicate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Suppress("SYNTHETIC_PROPERTY_WITHOUT_JAVA_ORIGIN")
class LawnchairAlphabeticalAppsList<T> @JvmOverloads constructor(
    private val context: T,
    private val appsStore: AllAppsStore<T>,
    workProfileManager: WorkProfileManager?,
    privateProfileManager: PrivateProfileManager?,
    /** Whether this list follows the drawer sort order. Only the main apps list does. */
    private val followsSortOrder: Boolean = false,
) : AlphabeticalAppsList<T>(context, appsStore, workProfileManager, privateProfileManager),
    OnIDPChangeListener,
    DefaultLifecycleObserver
    where T : Context, T : ActivityContext {

    private var hiddenApps: Set<String> = setOf()
    private val prefs2 = PreferenceManager2.getInstance(context)
    private val prefs = PreferenceManager.getInstance(context)

    private val viewModel = FolderViewModel(context.applicationContext as Application)
    private val folderList = mutableListOf<FolderEntry>()
    private val filteredList = mutableListOf<AppInfo>()

    private val usageStatsRanker = UsageStatsRanker(context)
    private val appNameComparator = AppInfoComparator(context)
    private var sortOrder = DrawerSortOrder.Alphabetical
    private var usageScores: Map<String, Double> = emptyMap()
    private var usageRefreshJob: Job? = null

    /** Most-used order applies only with usage access and some recorded usage. */
    private val usageOrderActive get() = sortOrder == DrawerSortOrder.MostUsed && usageScores.isNotEmpty()

    init {
        context.deviceProfile.inv.addOnChangeListener(this)
        context.lifecycle.addObserver(this)
        try {
            prefs2.hiddenApps.onEach(launchIn = context.lifecycleScope) {
                hiddenApps = it
                onAppsUpdated()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to initialize hidden apps", t)
        }
        if (followsSortOrder) {
            prefs2.drawerSortOrder.onEach(launchIn = context.lifecycleScope) {
                sortOrder = it
                refreshUsageScores()
            }
        }
        observeFolders()
    }

    override fun onResume(owner: LifecycleOwner) {
        if (followsSortOrder) refreshUsageScores()
    }

    /** Reloads usage scores off the main thread and re-sorts the drawer when they change. */
    private fun refreshUsageScores() {
        usageRefreshJob?.cancel()
        if (sortOrder != DrawerSortOrder.MostUsed) {
            if (usageScores.isNotEmpty()) {
                usageScores = emptyMap()
                onAppsUpdated()
            }
            return
        }
        usageRefreshJob = context.lifecycleScope.launch {
            val scores = withContext(Dispatchers.IO) {
                if (UsageStatsRanker.hasUsageAccess(context)) usageStatsRanker.getPackageScores() else emptyMap()
            }
            if (scores != usageScores) {
                usageScores = scores
                onAppsUpdated()
            }
        }
    }

    private fun sortForDrawer(apps: List<AppInfo>): List<AppInfo> {
        if (!usageOrderActive) return apps
        return sortByUsage(apps, { usageScores[it.componentName?.packageName] }, appNameComparator)
    }

    /**
     * Adds [apps] in drawer order. In most-used order, every app gets its own
     * fast scroller section with an empty name, so dragging the scrollbar still
     * scrolls in proportion and shows no letter popup.
     */
    private fun addSortedApps(apps: List<AppInfo>, startPosition: Int): Int {
        if (!usageOrderActive) return super.addAppsWithSections(apps, startPosition)
        val sections = fastScrollerSections
        val firstNewSection = sections.size
        val position = super.addAppsWithSections(sortForDrawer(apps), startPosition)
        sections.subList(firstNewSection, sections.size).clear()
        for (p in startPosition until position) sections.add(FastScrollSectionInfo("", p))
        return position
    }

    override fun onDestroy(owner: LifecycleOwner) {
        context.deviceProfile.inv.removeOnChangeListener(this)
    }

    private fun observeFolders() {
        viewModel.folders.observeOnce(context) { folders ->
            if (folders != null) {
                folderList.clear()
                folderList.addAll(folders)
                updateAdapterItems()
            }
        }
    }

    override fun updateItemFilter(itemFilter: Predicate<ItemInfo>?) {
        mItemFilter = Predicate { info ->
            require(info is AppInfo) { "`info` must be an instance of `AppInfo`." }
            val componentKey = info.toComponentKey().toString()
            (itemFilter?.test(info) != false) && !hiddenApps.contains(componentKey)
        }
        onAppsUpdated()
    }

    override fun addAppsWithSections(appList: List<AppInfo?>?, startPosition: Int): Int {
        if (appList.isNullOrEmpty()) return startPosition
        val drawerListDefault = prefs.drawerList.get()
        filteredList.clear()
        var position = startPosition

        // Show app drawer folders only on main profile, to prevent state complexity.
        // Usage stats cover only the main profile, so work and private apps stay alphabetical.
        if (isWorkOrPrivateSpace(appList)) return super.addAppsWithSections(appList, position)

        if (!drawerListDefault) {
            val validApps = sortForDrawer(appList.filterNotNull())
            val finalCategorizedApps = categorizeAppsWithSystemAndGoogle(validApps, context)

            finalCategorizedApps.forEach { (category, apps) ->
                if (apps.size == 1) {
                    mAdapterItems.add(AdapterItem.asApp(apps.first()))
                } else {
                    val folderInfo = FolderInfo().apply {
                        title = category
                        apps.forEach { add(it) }
                    }
                    mAdapterItems.add(AdapterItem.asFolder(folderInfo))
                }
                position++
            }
        } else {
            folderList.forEach { folderEntry ->
                val resolvedApps = folderEntry.itemComponentKeys.mapNotNull { keyString ->
                    val componentKey = ComponentKey.fromString(keyString) ?: return@mapNotNull null
                    appsStore.getApp(componentKey) as? AppInfo
                }

                val minFolderSize = if (prefs.hideSingleAppFolders.get()) 2 else 1
                if (resolvedApps.size >= minFolderSize) {
                    val folderInfo = FolderInfo().apply {
                        id = folderEntry.id
                        title = folderEntry.title
                        resolvedApps.forEach { add(it) }
                    }
                    mAdapterItems.add(AdapterItem.asFolder(folderInfo))
                    position++

                    if (prefs.folderApps.get()) {
                        filteredList.addAll(resolvedApps)
                    }
                }
            }
            val remainingApps = appList.filterNot { app -> filteredList.contains(app) && prefs.folderApps.get() }
            position = addSortedApps(remainingApps.filterNotNull(), position)
        }

        return position
    }

    override fun onIdpChanged(modelPropertiesChanged: Boolean) {
        onAppsUpdated()
    }
}
