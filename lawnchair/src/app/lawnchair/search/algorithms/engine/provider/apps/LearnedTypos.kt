package app.lawnchair.search.algorithms.engine.provider.apps

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.util.Executors.ORDERED_BG_EXECUTOR

/**
 * The app-wide [TypoLearner], saved to its own shared preferences file. Every call does nothing
 * while the typo tolerance preference is off.
 */
object LearnedTypos {
    private const val TAG = "LearnedTypos"
    private const val PREFS_NAME = "lawnchair_learned_typos"
    private const val KEY_ENTRIES = "entries"

    @Volatile
    private var learner: TypoLearner? = null

    fun lookup(context: Context, normalizedQuery: String): List<String> = if (isEnabled(context)) learner(context).lookup(normalizedQuery) else emptyList()

    fun onQueryChanged(context: Context, query: String) {
        if (isEnabled(context)) learner(context).onQueryChanged(AppSearchProvider.normalizeQuery(query))
    }

    fun endSession(context: Context) {
        learner(context).endSession()
    }

    fun onAppLaunched(context: Context, app: AppInfo) {
        if (!isEnabled(context)) return
        val learner = learner(context)
        val name = AppSearchProvider.normalizeQuery(app.title?.toString().orEmpty())
        if (learner.onAppLaunched(app.toComponentKey().toString(), name).isNotEmpty()) save(context, learner)
    }

    fun clear(context: Context) {
        val learner = learner(context)
        learner.clear()
        save(context, learner)
    }

    private fun isEnabled(context: Context) = PreferenceManager2.getInstance(context).enableTypoTolerance.firstCached()

    private fun learner(context: Context): TypoLearner = learner ?: synchronized(this) {
        learner ?: TypoLearner().also { learner ->
            prefs(context).getString(KEY_ENTRIES, null)?.let { json ->
                runCatching { learner.loadJson(json) }.onFailure { Log.w(TAG, "Dropping unreadable learned typos", it) }
            }
            this.learner = learner
        }
    }

    private fun save(context: Context, learner: TypoLearner) {
        val json = learner.toJson()
        ORDERED_BG_EXECUTOR.execute { prefs(context).edit { putString(KEY_ENTRIES, json) } }
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
