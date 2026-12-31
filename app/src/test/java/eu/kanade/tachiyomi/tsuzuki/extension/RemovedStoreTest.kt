package eu.kanade.tachiyomi.tsuzuki.extension

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import eu.kanade.tachiyomi.data.backup.restore.restorers.createTestDatabase
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import mihon.data.extension.repository.ExtensionStoreRepositoryImpl
import mihon.data.extension.service.ExtensionStoreService
import mihon.domain.extension.model.ExtensionStore
import org.junit.jupiter.api.Test

class RemovedStoreTest {

    private fun store(url: String, name: String) = ExtensionStore(
        indexUrl = url,
        name = name,
        badgeLabel = name,
        signingKey = "key",
        contact = ExtensionStore.Contact(website = "", discord = null),
        isLegacy = false,
        extensionListUrl = null,
    )

    @Test
    fun `a store removed while it is asked does not come back and the others are updated`() = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            val service = mockk<ExtensionStoreService>()
            val stores = ExtensionStoreRepositoryImpl(service, driver.createTestDatabase())
            coEvery { service.fetch(any()) } answers { Result.success(store(firstArg(), "old")) }
            stores.insert("removed", isNovel = false)
            stores.insert("moved", isNovel = true)
            coEvery { service.fetch("removed") } coAnswers {
                stores.remove("removed")
                Result.success(store("removed", "new"))
            }
            coEvery { service.fetch("moved") } returns Result.success(store("here", "new"))

            stores.refreshAll()

            stores.getAll().map { Triple(it.indexUrl, it.name, it.isNovel) } shouldBe
                listOf(Triple("here", "new", true))
        }
    }
}
