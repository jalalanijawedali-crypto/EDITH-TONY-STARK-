package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.EdithDatabase
import com.example.data.local.MemoryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LocalMemoryModuleTest {

    private lateinit var db: EdithDatabase
    private lateinit var repository: MemoryRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, EdithDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = MemoryRepository(db.edithDao())
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun seedsAbidSirIdentityAndLanguagePreferences() = runTest {
        val profile = repository.getProfile()
        assertEquals("Abid", profile.preferredName)
        assertEquals("Sir", profile.preferredAddress)
        assertEquals("AUTO", profile.preferredLanguage)

        val memories = repository.memories.first()
        assertTrue(memories.any { it.content == "Abid" })
        assertTrue(memories.any { it.content.contains("Sir") })
    }

    @Test
    fun updatesAndDeletesPreferencesAndMemories() = runTest {
        repository.updateIdentityAndLanguage("Abid", "Abid Sir", "ROMAN_URDU")
        val updated = repository.getProfile()
        assertEquals("Abid Sir", updated.preferredAddress)
        assertEquals("ROMAN_URDU", updated.preferredLanguage)

        val memId = repository.addMemory("PREFERENCE", "Favorite Tea", "Doodh Patti")
        val afterAdd = repository.memories.first()
        assertTrue(afterAdd.any { it.id == memId && it.content == "Doodh Patti" })

        repository.deleteMemory(memId)
        val afterDelete = repository.memories.first()
        assertTrue(afterDelete.none { it.id == memId })
    }
}
