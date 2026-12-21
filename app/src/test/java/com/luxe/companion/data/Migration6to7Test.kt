package com.luxe.companion.data

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.luxe.companion.data.db.LuxeDatabase
import com.luxe.companion.data.db.ShotEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class Migration6to7Test {
    @Test fun migratesV6ShotTablePreservingLegacyRowsAsScale25() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_6_7_test.db"
        ctx.deleteDatabase(dbName)

        // Create a v6 schema and insert a legacy shot row.
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(ctx)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE `bean` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `roastEpochDay` INTEGER NOT NULL, `active` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE `setting` (`name` TEXT NOT NULL, `value` TEXT NOT NULL, PRIMARY KEY(`name`))")
                        db.execSQL("CREATE TABLE `puck` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `atMillis` INTEGER NOT NULL, `shotId` INTEGER, `stage` TEXT NOT NULL, `path` TEXT NOT NULL, `verdict` TEXT, `checks` TEXT, `source` TEXT, `issue` TEXT)")
                        db.execSQL(
                            "CREATE TABLE `shot` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `atMillis` INTEGER NOT NULL, `drinkId` TEXT NOT NULL, " +
                                "`beanId` INTEGER, `grindUsed` INTEGER NOT NULL, `grindRec` INTEGER, `strengthDots` INTEGER NOT NULL, `brewTemp` TEXT, " +
                                "`seconds` REAL NOT NULL, `firstDripSeconds` REAL, `yieldMl` REAL, `taste` TEXT, `notes` TEXT, `recipeId` TEXT, `mainStartS` REAL, `doseG` REAL)",
                        )
                        db.execSQL(
                            "INSERT INTO `shot` (`atMillis`,`drinkId`,`beanId`,`grindUsed`,`grindRec`,`strengthDots`,`brewTemp`,`seconds`) " +
                                "VALUES (1000, 'espresso_double', 1, 14, 14, 2, 'M', 32.0)",
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        helper.writableDatabase.close()

        val room = Room.databaseBuilder(ctx, LuxeDatabase::class.java, dbName)
            .addMigrations(LuxeDatabase.V6_V7)
            .allowMainThreadQueries()
            .build()
        try {
            val migrated = room.dao().shots().first()
            assertEquals(1, migrated.size)
            assertNull(migrated.first().grindMax)
            assertEquals(25, migrated.first().scale)

            room.dao().insertShot(
                ShotEntity(
                    atMillis = 2000L, drinkId = "espresso_double", beanId = 1L,
                    grindUsed = 18, grindRec = 18, strengthDots = 2, brewTemp = "M",
                    seconds = 34.0, firstDripSeconds = null, yieldMl = null, grindMax = 60,
                ),
            )
            val all = room.dao().shots().first()
            assertEquals(2, all.size)
            assertEquals(60, all.first().grindMax)
            assertEquals(60, all.first().scale)
        } finally {
            room.close()
            ctx.deleteDatabase(dbName)
        }
    }
}
