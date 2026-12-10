package dev.reifold.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.reifold.app.data.local.entity.CustomFieldDefinitionEntity
import dev.reifold.app.data.local.entity.CustomFieldValueEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomFieldDao {

    /** A project's own definitions, in the order they were added. */
    @Query(
        "SELECT * FROM custom_field_definitions " +
            "WHERE scopeType = 'PROJECT' AND scopeId = :projectId " +
            "ORDER BY sortOrder, name",
    )
    fun observeForProject(projectId: String): Flow<List<CustomFieldDefinitionEntity>>

    @Query(
        "SELECT * FROM custom_field_definitions " +
            "WHERE scopeType = 'PROJECT' AND scopeId = :projectId " +
            "ORDER BY sortOrder, name",
    )
    suspend fun listForProject(projectId: String): List<CustomFieldDefinitionEntity>

    @Query("SELECT * FROM custom_field_definitions WHERE id = :id")
    suspend fun findDefinition(id: String): CustomFieldDefinitionEntity?

    @Upsert
    suspend fun upsertDefinition(definition: CustomFieldDefinitionEntity)

    @Query("DELETE FROM custom_field_definitions WHERE id = :id")
    suspend fun deleteDefinition(id: String)

    @Query("SELECT * FROM custom_field_values WHERE taskId = :taskId")
    fun observeValues(taskId: String): Flow<List<CustomFieldValueEntity>>

    @Query(
        "SELECT * FROM custom_field_values " +
            "WHERE taskId = :taskId AND fieldDefinitionId = :definitionId",
    )
    suspend fun findValue(taskId: String, definitionId: String): CustomFieldValueEntity?

    @Upsert
    suspend fun upsertValue(value: CustomFieldValueEntity)

    @Query(
        "DELETE FROM custom_field_values " +
            "WHERE taskId = :taskId AND fieldDefinitionId = :definitionId",
    )
    suspend fun deleteValue(taskId: String, definitionId: String)
}
