package com.jrweb.callerpopup.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [TagEntity::class, CustomerEntity::class, CustomerFieldEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "jrweb_caller_db"
                ).build()
                INSTANCE = instance
                CoroutineScope(Dispatchers.IO).launch {
                    if (instance.dao().getTagCount() == 0) {
                        instance.dao().insertTag(TagEntity(name = "مشتری کامپیوتر", colorHex = "#FF6F00"))
                        instance.dao().insertTag(TagEntity(name = "مشتری سایت", colorHex = "#6A1B9A"))
                        instance.dao().insertTag(TagEntity(name = "مشتری VPN", colorHex = "#D32F2F"))
                    }
                }
                instance
            }
        }

        fun normalizePhone(phone: String): String {
            val digits = phone.filter { it.isDigit() }
            return if (digits.length >= 10) digits.takeLast(10) else digits
        }
    }
}
