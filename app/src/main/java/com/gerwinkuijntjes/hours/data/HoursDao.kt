package com.gerwinkuijntjes.hours.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HoursDao {

    // ---- clients ----

    @Query("SELECT * FROM clients ORDER BY sortOrder, name")
    fun clients(): Flow<List<Client>>

    @Query("SELECT * FROM clients ORDER BY sortOrder, name")
    suspend fun clientsNow(): List<Client>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveClient(client: Client)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveClients(clients: List<Client>)

    @Update
    suspend fun updateClient(client: Client)

    @Delete
    suspend fun deleteClient(client: Client)

    @Query("SELECT COUNT(*) FROM clients")
    suspend fun clientCount(): Int

    /**
     * Archives a client who has visits, so those keep their name and stay editable.
     * Only a client nothing was ever recorded for is really deleted.
     */
    @Transaction
    suspend fun removeClient(client: Client) {
        if (visitCountFor(client.id) > 0) {
            updateClient(client.copy(archived = true))
        } else {
            clearSkipsOf(client.id)
            deleteClient(client)
        }
    }

    @Query(ADOPT_ORPHANED_VISITS)
    suspend fun adoptOrphanedVisits(name: String)

    // ---- visits ----

    @Query("SELECT COUNT(*) FROM visits WHERE clientId = :clientId")
    suspend fun visitCountFor(clientId: String): Int

    @Query("SELECT COUNT(*) FROM visits WHERE clientId = :clientId AND date = :date")
    suspend fun visitCountFor(clientId: String, date: String): Int

    /**
     * Records a visit unless this client already has one that day, and says whether
     * it did. Checking inside the transaction is what makes a double tap harmless:
     * the second tap lands before the screen has caught up with the first.
     */
    @Transaction
    suspend fun recordVisit(visit: Visit): Boolean {
        if (visitCountFor(visit.clientId, visit.date) > 0) return false
        deleteSkip(Skip(visit.date, visit.clientId))
        saveVisit(visit)
        return true
    }

    @Query("SELECT * FROM visits WHERE date = :date")
    fun visitsOn(date: String): Flow<List<Visit>>

    @Query("SELECT * FROM visits WHERE date = :date")
    suspend fun visitsOnNow(date: String): List<Visit>

    @Query("SELECT * FROM visits WHERE date BETWEEN :from AND :to ORDER BY date DESC")
    fun visitsBetween(from: String, to: String): Flow<List<Visit>>

    @Query("SELECT * FROM visits ORDER BY date")
    fun allVisits(): Flow<List<Visit>>

    @Query("SELECT * FROM visits ORDER BY date")
    suspend fun allVisitsNow(): List<Visit>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveVisit(visit: Visit)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveVisits(visits: List<Visit>)

    @Update
    suspend fun updateVisit(visit: Visit)

    @Delete
    suspend fun deleteVisit(visit: Visit)

    // ---- skips ----

    @Query("SELECT * FROM skips")
    fun allSkips(): Flow<List<Skip>>

    @Query("SELECT * FROM skips ORDER BY date")
    suspend fun allSkipsNow(): List<Skip>

    @Query("SELECT * FROM skips WHERE date = :date")
    suspend fun skipsOnNow(date: String): List<Skip>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSkips(skips: List<Skip>)

    @Delete
    suspend fun deleteSkip(skip: Skip)

    /** Marks a day as not worked, unless a visit was recorded after all. */
    @Transaction
    suspend fun recordSkip(skip: Skip): Boolean {
        if (visitCountFor(skip.clientId, skip.date) > 0) return false
        saveSkips(listOf(skip))
        return true
    }

    @Query("DELETE FROM skips WHERE clientId = :clientId")
    suspend fun clearSkipsOf(clientId: String)

    // ---- vacations ----

    @Query("SELECT * FROM vacations ORDER BY start")
    fun vacations(): Flow<List<Vacation>>

    @Query("SELECT * FROM vacations ORDER BY start")
    suspend fun vacationsNow(): List<Vacation>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveVacations(vacations: List<Vacation>)

    @Delete
    suspend fun deleteVacation(vacation: Vacation)

    // ---- everything at once ----

    @Transaction
    suspend fun eraseAll() {
        clearVisits()
        clearSkips()
        clearVacations()
        clearClients()
    }

    /** All or nothing: if any of it fails, what was there before is still there. */
    @Transaction
    suspend fun replaceAll(
        clients: List<Client>,
        visits: List<Visit>,
        skips: List<Skip>,
        vacations: List<Vacation>,
        orphanName: String
    ) {
        eraseAll()
        saveClients(clients)
        saveVisits(visits)
        saveSkips(skips)
        saveVacations(vacations)
        adoptOrphanedVisits(orphanName)
    }

    @Query("DELETE FROM vacations")
    suspend fun clearVacations()

    @Query("DELETE FROM skips")
    suspend fun clearSkips()

    @Query("DELETE FROM visits")
    suspend fun clearVisits()

    @Query("DELETE FROM clients")
    suspend fun clearClients()
}

/**
 * Gives visits whose client no longer exists an archived client to belong to.
 * Deleting a client used to leave them behind: counted in the totals, but on no
 * screen where they could be corrected. Their name is gone, so they get :name.
 */
internal const val ADOPT_ORPHANED_VISITS = """
    INSERT INTO clients
        (id, name, rate, defaultHours, fixedDays, extra, color, sortOrder, archived)
    SELECT clientId, :name, MAX(rate), MAX(hours), '', MAX(extra), 4287137928, 9999, 1
    FROM visits
    WHERE clientId NOT IN (SELECT id FROM clients)
    GROUP BY clientId
"""
