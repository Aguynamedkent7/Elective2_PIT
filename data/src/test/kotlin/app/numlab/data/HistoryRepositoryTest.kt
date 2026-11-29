package app.numlab.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.numlab.data.db.HistoryEntity
import app.numlab.data.db.NumLabDatabase
import app.numlab.data.prefs.DataStoreSettingsRepository
import app.numlab.data.repo.HISTORY_CAP
import app.numlab.data.repo.RoomHistoryRepository
import app.numlab.domain.model.RunCodec
import app.numlab.domain.model.RunInput
import app.numlab.domain.model.Settings
import app.numlab.domain.repo.SaveResult
import app.numlab.domain.roots.RootInput
import app.numlab.domain.roots.RootMethod
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
// #52: keep this at 34. For SDK 35+, Robolectric (4.17 and 4.18.1) opens the android-all jar from a
// URL-encoded path, so a space in the user folder (".m2" or temp dir) fails with NoSuchFileException
// and every SQLite call then throws UnsatisfiedLinkError. SDK 34 loads the same native SQLite safely.
@Config(sdk = [34])
class HistoryRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: NumLabDatabase
    private lateinit var repo: RoomHistoryRepository
    private var now = 1_000L

    private fun run(fx: String) = RunInput.Root(RootInput(RootMethod.BISECTION, fx, "1", "2"))

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, NumLabDatabase::class.java).allowMainThreadQueries().build()
        val prefs = PreferenceDataStoreFactory.create { tmp.newFile("p.preferences_pb") }
        repo = RoomHistoryRepository(db, prefs) { now++ }
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun insertDedupeAndOrder() = runTest {
        assertEquals(SaveResult.INSERTED, repo.save(run("x")))
        assertEquals(SaveResult.INSERTED, repo.save(run("x+1")))
        assertEquals(SaveResult.ALREADY_SAVED, repo.save(run("x")))
        val items = repo.observe().first()
        assertEquals(2, items.size)
        assertEquals(run("x"), items[0].run) // re-save bumps updatedAt to the top
    }

    @Test
    fun pinnedFirstAndDeleteRestore() = runTest {
        repo.save(run("a"))
        repo.save(run("b"))
        val a = repo.observe().first().first { it.run == run("a") }
        repo.setPinned(a.id, true)
        assertEquals(run("a"), repo.observe().first()[0].run)
        val removed = repo.delete(a.id)!!
        assertEquals(1, repo.observe().first().size)
        repo.restore(removed)
        assertEquals(removed, repo.observe().first()[0])
    }

    @Test
    fun capDropsOldestUnpinned() = runTest {
        repo.save(run("keep"))
        val keep = repo.observe().first()[0]
        repo.setPinned(keep.id, true)
        repeat(HISTORY_CAP + 5) { repo.save(run("r$it")) }
        val items = repo.observe().first()
        assertEquals(HISTORY_CAP + 1, items.size) // the cap counts unpinned runs only (#20)
        assertTrue(items.any { it.id == keep.id })
        assertTrue(items.none { it.run == run("r0") })
    }

    @Test
    fun seedsOnlyOnce() = runTest {
        repo.seedIfFirstLaunch()
        repo.seedIfFirstLaunch()
        val items = repo.observe().first()
        assertEquals(3, items.size)
        assertTrue(items.all { it.sample })
        assertTrue(items[0].pinned)
    }

    @Test
    fun pinnedRunsDontCountTowardTheCap() = runTest {
        repeat(HISTORY_CAP) {
            repo.save(run("p$it"))
            repo.setPinned(repo.observe().first().first { item -> item.run == run("p$it") }.id, true)
        }
        assertEquals(SaveResult.INSERTED, repo.save(run("new")))
        val items = repo.observe().first()
        assertEquals(HISTORY_CAP + 1, items.size)
        assertTrue(items.any { it.run == run("new") }) // not deleted straight after "Saved" (#20)
        repo.duplicate(items.first { it.run == run("new") }.id)
        assertEquals(HISTORY_CAP + 2, repo.observe().first().size)
    }

    @Test
    fun undecodableRowsAreSkipped() = runTest {
        repo.save(run("good"))
        db.history().insert(HistoryEntity(kind = "root", inputsJson = "{not json", schema = 1, pinned = false,
            createdAt = 0, updatedAt = 0))
        db.history().insert(HistoryEntity(kind = "root", inputsJson = RunCodec.encode(run("future")),
            schema = RunCodec.SCHEMA + 1, pinned = false, createdAt = 0, updatedAt = 0))
        val items = repo.observe().first() // used to throw and crash the app at start (#8)
        assertEquals(listOf(run("good")), items.map { it.run })
    }

    @Test
    fun junkDraftAndUnknownEnumsFallBack() = runTest {
        val store = PreferenceDataStoreFactory.create { tmp.newFile("s.preferences_pb") }
        store.edit {
            it[stringPreferencesKey("lastRootInputs")] = "{\"type\":\"root\",\"input\":{\"method\":\"RENAMED\"}}"
            it[stringPreferencesKey("themeMode")] = "SEPIA"
            it[stringPreferencesKey("reduceMotionOverride")] = "SOMETIMES"
        }
        val settings = DataStoreSettingsRepository(store)
        assertEquals(null, settings.draft.first().roots)
        assertEquals(Settings().themeMode, settings.settings.first().themeMode)
        assertEquals(Settings().motion, settings.settings.first().motion)
    }
}
