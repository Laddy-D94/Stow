package app.stow.persist

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.stow.model.FolderPlan
import kotlinx.coroutines.flow.first

private val Context.dataStore by preferencesDataStore(name = "stow")

class DataStorePlanStore(context: Context) : PlanStore {
    private val appContext = context.applicationContext
    private val plansKey = stringPreferencesKey("plans_json")

    override suspend fun load(): List<FolderPlan> {
        val raw = appContext.dataStore.data.first()[plansKey].orEmpty()
        return PlanJson.decode(raw)
    }

    override suspend fun save(plans: List<FolderPlan>) {
        appContext.dataStore.edit { prefs ->
            prefs[plansKey] = PlanJson.encode(plans)
        }
    }
}
