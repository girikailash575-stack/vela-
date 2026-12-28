package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        WakeWordEntity::class,
        RoutineEntity::class,
        CommandHistoryEntity::class,
        ContactAliasEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class VelaDatabase : RoomDatabase() {
    abstract fun wakeWordDao(): WakeWordDao
    abstract fun routineDao(): RoutineDao
    abstract fun commandHistoryDao(): CommandHistoryDao
    abstract fun contactAliasDao(): ContactAliasDao

    companion object {
        @Volatile
        private var INSTANCE: VelaDatabase? = null

        private val seedScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `contact_aliases` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `alias` TEXT NOT NULL,
                        `contactName` TEXT NOT NULL,
                        `phoneNumber` TEXT NOT NULL,
                        `preferredApp` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): VelaDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }

        private fun buildDatabase(context: Context): VelaDatabase =
            Room.databaseBuilder(
                context,
                VelaDatabase::class.java,
                "vela_local.db"
            )
                .addMigrations(MIGRATION_1_2)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        seedScope.launch {
                            INSTANCE?.let { populateDefaults(it) }
                        }
                    }
                })
                .build()

        private suspend fun populateDefaults(database: VelaDatabase) {
            val wakeWordDao = database.wakeWordDao()
            wakeWordDao.insert(
                WakeWordEntity(phrase = "Hey Vela", isEnabled = true, isDefault = true)
            )
            wakeWordDao.insert(
                WakeWordEntity(phrase = "Ok Phone", isEnabled = true, isDefault = false)
            )

            val aliasDao = database.contactAliasDao()
            aliasDao.insert(
                ContactAliasEntity(
                    alias = "sister",
                    contactName = "Didi",
                    phoneNumber = "",
                    preferredApp = "messenger"
                )
            )

            val routineDao = database.routineDao()
            routineDao.insert(
                RoutineEntity(
                    name = "Night mode",
                    triggerPhrase = "night mode",
                    isEnabled = true,
                    actionsJson = RoutineActionsCodec.encode(
                        listOf(
                            RoutineAction(RoutineActionType.FLASHLIGHT_OFF),
                            RoutineAction(RoutineActionType.VOLUME_SET, "15"),
                            RoutineAction(RoutineActionType.PANEL_DISPLAY)
                        )
                    ),
                    spokenConfirmation = "Night mode ready. Light off, volume softened, and display settings opened."
                )
            )
            routineDao.insert(
                RoutineEntity(
                    name = "Quick light",
                    triggerPhrase = "quick light",
                    isEnabled = true,
                    actionsJson = RoutineActionsCodec.encode(
                        listOf(RoutineAction(RoutineActionType.FLASHLIGHT_TOGGLE))
                    ),
                    spokenConfirmation = "Toggled flashlight."
                )
            )
            routineDao.insert(
                RoutineEntity(
                    name = "Focus start",
                    triggerPhrase = "start focus",
                    isEnabled = true,
                    actionsJson = RoutineActionsCodec.encode(
                        listOf(
                            RoutineAction(RoutineActionType.VOLUME_MUTE),
                            RoutineAction(RoutineActionType.SET_TIMER, "25")
                        )
                    ),
                    spokenConfirmation = "Focus started. Media muted and a 25 minute timer is ready."
                )
            )
        }
    }
}
