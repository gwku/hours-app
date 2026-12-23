package com.gerwinkuijntjes.hours.data

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class HoursRepositoryTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val db = Room.inMemoryDatabaseBuilder(context, HoursDatabase::class.java).build()
    private val dao = db.hoursDao()
    private val repository = HoursRepository(context, dao)

    private val monday = LocalDate.of(2026, 12, 21)
    private val jansen = Client("c1", "Jansen", 15.0, 3.0, "1", 5.0, 0xFF3D7AC2L, 0)

    @After
    fun close() = db.close()

    @Test
    fun `a double tap records one visit`() = runBlocking {
        dao.saveClient(jansen)
        val saved = List(5) { async { repository.addVisit(jansen, monday, 3.0) } }.awaitAll()
        assertEquals(1, saved.count { it })
        assertEquals(1, dao.allVisitsNow().size)
    }

    @Test
    fun `a client with visits is archived and keeps them`() = runBlocking {
        dao.saveClient(jansen)
        repository.addVisit(jansen, monday, 3.0)
        repository.removeClient(jansen)
        assertEquals(listOf(jansen.copy(archived = true)), dao.clientsNow())
        assertEquals(1, dao.allVisitsNow().size)
    }

    @Test
    fun `a client without visits is deleted, along with their skips`() = runBlocking {
        dao.saveClient(jansen)
        repository.addSkip(jansen, monday)
        repository.removeClient(jansen)
        assertTrue(dao.clientsNow().isEmpty())
        assertTrue(dao.allSkipsNow().isEmpty())
    }

    @Test
    fun `a visit and a skip never exist for the same day`() = runBlocking {
        dao.saveClient(jansen)
        assertTrue(repository.addSkip(jansen, monday))
        assertTrue(repository.addVisit(jansen, monday, 3.0))
        assertTrue(dao.allSkipsNow().isEmpty())
        assertFalse(repository.addSkip(jansen, monday))
        assertTrue(dao.allSkipsNow().isEmpty())
    }

    @Test
    fun `a backup brings everything back`() = runBlocking {
        val clients = listOf(
            jansen.copy(weekInterval = 3, weekAnchor = monday.toString()),
            jansen.copy(id = "c2", name = "Bakker", sortOrder = 1, archived = true)
        )
        dao.saveClients(clients)
        repository.addVisit(clients[1], monday, 2.5)
        repository.addSkip(clients[0], monday)
        repository.saveVacation(null, monday, monday.plusDays(13))
        val vacations = dao.vacationsNow()
        val visits = dao.allVisitsNow()

        val json = repository.exportJson("test")
        repository.eraseAll()
        assertTrue(dao.vacationsNow().isEmpty())
        repository.importJson(json)

        assertEquals(clients, dao.clientsNow())
        assertEquals(visits, dao.allVisitsNow())
        assertEquals(listOf(Skip(monday.toString(), "c1")), dao.allSkipsNow())
        assertEquals(1, vacations.size)
        assertEquals(vacations, dao.vacationsNow())
    }

    @Test
    fun `a backup from before this version still restores, orphans included`() = runBlocking {
        repository.importJson(
            """{"clients":[{"id":"c1","name":"Jansen","rate":15.0,"defaultHours":3.0,
               "days":[1],"extra":0.0,"color":"#3D7AC2"}],
               "visits":[{"id":"v1","date":"2026-01-05","clientId":"gone","hours":2.0,
               "amount":32.0,"extra":0.0,"rate":16.0}]}"""
        )
        val (known, orphan) = dao.clientsNow()
        assertFalse(known.archived)
        assertEquals(1, known.weekInterval)
        assertEquals(null, known.weekAnchor)
        assertEquals("gone", orphan.id)
        assertTrue(orphan.archived)
    }

    @Test
    fun `an unreadable backup leaves everything as it was`() = runBlocking {
        dao.saveClient(jansen)
        repository.addVisit(jansen, monday, 3.0)
        val bad = """{"clients":[{"id":"x","name":"X","rate":1.0,"defaultHours":1.0,"days":[],
            "extra":0.0,"color":"#000000"}],"visits":[{"id":"v","date":"05-01-2026",
            "clientId":"x","hours":1.0,"amount":1.0,"extra":0.0,"rate":1.0}]}"""
        assertTrue(runCatching { repository.importJson(bad) }.isFailure)
        assertEquals(listOf(jansen), dao.clientsNow())
        assertEquals(1, dao.allVisitsNow().size)
    }

    @Test
    fun `a restore that fails halfway through writing is rolled back`() = runBlocking {
        dao.saveClient(jansen)
        repository.addVisit(jansen, monday, 3.0)
        // Fails on the write itself, after the old data has been cleared.
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail BEFORE INSERT ON visits WHEN NEW.id = 'boom' " +
                "BEGIN SELECT RAISE(ABORT, 'disk full'); END"
        )
        val boom = Visit("boom", monday.toString(), "x", 1.0, 1.0, 0.0, 1.0)
        val result = runCatching {
            dao.replaceAll(listOf(jansen.copy(id = "x")), listOf(boom), emptyList(), emptyList(), "?")
        }
        assertTrue(result.isFailure)
        assertEquals(listOf(jansen), dao.clientsNow())
        assertEquals(1, dao.allVisitsNow().size)
    }

    @Test
    fun `upgrading from version 1 keeps the data and adopts orphaned visits`() = runBlocking {
        val name = "migration-test"
        val file = context.getDatabasePath(name).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { v1 ->
            v1.execSQL(
                "CREATE TABLE clients (id TEXT NOT NULL, name TEXT NOT NULL, rate REAL NOT NULL, " +
                    "defaultHours REAL NOT NULL, fixedDays TEXT NOT NULL, extra REAL NOT NULL, " +
                    "color INTEGER NOT NULL, sortOrder INTEGER NOT NULL, PRIMARY KEY(id))"
            )
            v1.execSQL(
                "CREATE TABLE visits (id TEXT NOT NULL, date TEXT NOT NULL, clientId TEXT NOT NULL, " +
                    "hours REAL NOT NULL, amount REAL NOT NULL, extra REAL NOT NULL, " +
                    "rate REAL NOT NULL, PRIMARY KEY(id))"
            )
            v1.execSQL("CREATE INDEX index_visits_date ON visits (date)")
            v1.execSQL("CREATE INDEX index_visits_clientId ON visits (clientId)")
            v1.execSQL("INSERT INTO clients VALUES ('c1','Jansen',15.0,3.0,'1',5.0,4282219202,0)")
            v1.execSQL("INSERT INTO visits VALUES ('v1','2026-12-21','c1',3.0,50.0,5.0,15.0)")
            v1.execSQL("INSERT INTO visits VALUES ('v2','2026-12-21','gone',2.0,32.0,0.0,16.0)")
            v1.version = 1
        }

        val upgraded = Room.databaseBuilder(context, HoursDatabase::class.java, name)
            .addMigrations(HoursDatabase.migration1To2(context))
            .build()
        try {
            val (known, orphan) = upgraded.hoursDao().clientsNow()
            assertEquals(jansen, known)
            assertEquals("gone", orphan.id)
            assertEquals("Deleted client", orphan.name)
            assertTrue(orphan.archived)
            assertEquals(2, upgraded.hoursDao().allVisitsNow().size)
        } finally {
            upgraded.close()
        }
    }
}
