package luci.sixsixsix.powerampache2.data.local

import luci.sixsixsix.powerampache2.data.common.Constants
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Review section 6, item 17: execute the Room auto-migrations 87 -> 88 -> 89 and
 * 88 -> 89 against the exported schemas and verify existing rows survive.
 * Version 88 adds the four podcast tables; 89 only changes the episode-table indices.
 */
@RunWith(AndroidJUnit4::class)
class MusicDatabaseMigrationTest {

    private val testDb = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        MusicDatabase::class.java
    )

    /** MultiUserCredentialEntity is the smallest table that is unchanged from 87 to 89 */
    private fun insertCredentialRow(db: SupportSQLiteDatabase) {
        db.execSQL(
            "INSERT INTO MultiUserCredentialEntity (username, password, authToken, serverUrl, primaryKey) " +
                "VALUES ('lucie', 'hunter2', 'auth-token', 'https://ampache.example', 'pk-1')"
        )
    }

    private fun assertCredentialRowSurvived(db: SupportSQLiteDatabase) {
        db.query(
            "SELECT username, authToken FROM MultiUserCredentialEntity WHERE primaryKey = 'pk-1'"
        ).use { cursor ->
            assertTrue("the row inserted before the migration is gone", cursor.moveToFirst())
            assertEquals("lucie", cursor.getString(0))
            assertEquals("auth-token", cursor.getString(1))
        }
    }

    @Test
    fun migrateFrom87Through88To89PreservingData() {
        helper.createDatabase(testDb, 87).use { db ->
            insertCredentialRow(db)
        }

        helper.runMigrationsAndValidate(testDb, 88, true).use { db ->
            db.query(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'PodcastEntity'"
            ).use { cursor ->
                assertTrue("PodcastEntity should exist at version 88", cursor.moveToFirst())
            }
        }

        helper.runMigrationsAndValidate(testDb, 89, true).use { db ->
            assertCredentialRowSurvived(db)
        }
    }

    @Test
    fun migrateDirectlyFrom88To89PreservingData() {
        helper.createDatabase(testDb, 88).use { db ->
            insertCredentialRow(db)
        }

        helper.runMigrationsAndValidate(testDb, 89, true).use { db ->
            assertCredentialRowSurvived(db)
        }
    }

    @Test
    fun migrateFrom89ToTheWallKeepingTheData() {
        helper.createDatabase(testDb, 89).use { db ->
            insertCredentialRow(db)
        }

        helper.runMigrationsAndValidate(testDb, Constants.DATABASE_VERSION, true).use { db ->
            assertCredentialRowSurvived(db)
            db.query(
                "SELECT name FROM pragma_table_info('timelineactivityentity') WHERE name = 'artistId'"
            ).use { cursor ->
                assertTrue("The wall table should have its artist column at version ${Constants.DATABASE_VERSION}", cursor.moveToFirst())
            }
        }
    }
}
