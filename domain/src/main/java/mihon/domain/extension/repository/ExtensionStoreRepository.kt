package mihon.domain.extension.repository

import eu.kanade.tachiyomi.extension.model.Extension
import kotlinx.coroutines.flow.Flow
import mihon.domain.extension.model.ExtensionStore

data class ExtensionCatalogues(
    val extensions: List<Extension.Available>,
    val failedIndexUrls: Set<String>,
)

interface ExtensionStoreRepository {
    suspend fun insert(indexUrl: String, isNovel: Boolean = false): Result<Unit>

    suspend fun insertFromPreference(indexUrl: String, name: String)

    suspend fun refreshAll()

    suspend fun fetchExtensions(disabledIndexUrls: Set<String> = emptySet()): ExtensionCatalogues

    suspend fun getAll(): List<ExtensionStore>

    fun getAllAsFlow(): Flow<List<ExtensionStore>>

    fun getCountAsFlow(): Flow<Long>

    suspend fun remove(indexUrl: String)
}
