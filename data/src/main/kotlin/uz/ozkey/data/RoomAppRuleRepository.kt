package uz.ozkey.data

import kotlinx.coroutines.flow.map
import uz.ozkey.core.database.AppProfileRuleEntity
import uz.ozkey.core.database.AppRuleDao
import uz.ozkey.core.model.AppRuleRepository

class RoomAppRuleRepository(private val dao: AppRuleDao) : AppRuleRepository {
    override val rules = dao.observe().map { rows -> rows.associate { it.packageName to it.profileId } }

    override suspend fun set(packageName: String, profileId: Long?) {
        if (profileId == null) dao.delete(packageName) else dao.upsert(AppProfileRuleEntity(packageName, profileId))
    }
}
