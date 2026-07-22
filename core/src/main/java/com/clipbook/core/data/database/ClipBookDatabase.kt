package com.clipbook.core.data.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        AudioSourceEntity::class,
        SavedSegmentEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class ClipBookDatabase : RoomDatabase() {
    abstract fun clipBookDao(): ClipBookDao
}
