package com.hesabyar.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [Person::class, MoneyTransaction::class, Product::class, AppSettings::class],
    version = 1,
    exportSchema = true
)
abstract class HesabyarDatabase : RoomDatabase() {
    abstract fun dao(): HesabyarDao

    companion object {
        @Volatile private var INSTANCE: HesabyarDatabase? = null
        fun get(context: Context): HesabyarDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HesabyarDatabase::class.java,
                    "hesabyar_local.db"
                ).build().also { INSTANCE = it }
            }
    }
}
