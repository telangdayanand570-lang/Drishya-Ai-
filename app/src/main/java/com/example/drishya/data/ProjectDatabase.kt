package com.example.drishya.data

import android.content.Context
import androidx.room.*
import com.example.drishya.model.DrishyaProject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Entity(tableName = "drishya_projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val workflowType: String,
    val updatedAt: Long,
    val payloadJson: String
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM drishya_projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM drishya_projects ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<ProjectEntity>

    @Query("SELECT * FROM drishya_projects WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ProjectEntity)

    @Query("DELETE FROM drishya_projects WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(entities = [ProjectEntity::class], version = 1, exportSchema = false)
abstract class DrishyaDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao

    companion object {
        @Volatile
        private var INSTANCE: DrishyaDatabase? = null

        fun getInstance(context: Context): DrishyaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DrishyaDatabase::class.java,
                    "drishya_studio.db"
                ).fallbackToDestructiveMigration(true).build().also { INSTANCE = it }
            }
        }
    }
}

class ProjectRepository(private val dao: ProjectDao) {
    val allProjects: Flow<List<DrishyaProject>> = dao.observeAll().map { entities ->
        entities.mapNotNull { entity ->
            runCatching { ProjectJsonCodec.fromJson(entity.payloadJson) }.getOrNull()
        }
    }

    suspend fun getProject(id: String): DrishyaProject? {
        val entity = dao.getById(id) ?: return null
        return runCatching { ProjectJsonCodec.fromJson(entity.payloadJson) }.getOrNull()
    }

    suspend fun saveProject(project: DrishyaProject) {
        val updated = project.copy(updatedAt = System.currentTimeMillis())
        val entity = ProjectEntity(
            id = updated.id,
            title = updated.title,
            workflowType = updated.workflowType.key,
            updatedAt = updated.updatedAt,
            payloadJson = ProjectJsonCodec.toJson(updated)
        )
        dao.upsert(entity)
    }

    suspend fun renameProject(id: String, newTitle: String) {
        val project = getProject(id) ?: return
        saveProject(project.copy(title = newTitle.trim().ifBlank { project.title }))
    }

    suspend fun duplicateProject(id: String): DrishyaProject? {
        val project = getProject(id) ?: return null
        val now = System.currentTimeMillis()
        val copy = project.copy(
            id = UUID.randomUUID().toString(),
            title = "${project.title} (Copy)",
            createdAt = now,
            updatedAt = now
        )
        saveProject(copy)
        return copy
    }

    suspend fun deleteProject(id: String) {
        dao.deleteById(id)
    }

    suspend fun exportBackupJson(): String {
        val all = dao.getAllOnce()
        val root = JSONObject()
        root.put("app", "Drishya")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        val arr = JSONArray()
        all.forEach { entity ->
            arr.put(JSONObject(entity.payloadJson))
        }
        root.put("projects", arr)
        return root.toString(2)
    }

    suspend fun importBackupJson(jsonText: String): Int {
        val root = JSONObject(jsonText)
        val arr = root.optJSONArray("projects") ?: return 0
        var count = 0
        for (i in 0 until arr.length()) {
            val itemObj = arr.optJSONObject(i) ?: continue
            val project = runCatching { ProjectJsonCodec.fromJson(itemObj.toString()) }.getOrNull() ?: continue
            saveProject(project)
            count++
        }
        return count
    }
}
