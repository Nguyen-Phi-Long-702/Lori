package com.example.lori.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.Cursor;

import androidx.room.Room;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class AppDatabaseMigrationTest {
    private AppDatabase room;
    private SupportSQLiteDatabase db;

    @Before
    public void setUp() {
        Context context = ApplicationProvider.getApplicationContext();
        room = Room.inMemoryDatabaseBuilder(context, AppDatabase.class).allowMainThreadQueries().build();
        db = room.getOpenHelper().getWritableDatabase();
        db.execSQL("DROP TABLE dictionary_patch");
        db.execSQL("CREATE TABLE chat_messages (id INTEGER PRIMARY KEY)");
        db.execSQL("INSERT INTO my_words (owner_id, word, meaning, saved_at) VALUES ('one','apple','fruit',1)");
    }

    @After
    public void tearDown() {
        room.close();
    }

    @Test
    public void packagedDatabaseOpensWithNewSchemaAndSearchableDefinitions() {
        Context context = ApplicationProvider.getApplicationContext();
        String name = "asset-test-" + java.util.UUID.randomUUID() + ".db";
        AppDatabase copy = AppDatabase.openDatabase(context, name);
        try {
            SupportSQLiteDatabase connection = copy.getOpenHelper().getWritableDatabase();
            try (Cursor tables = connection.query("SELECT 1 FROM sqlite_master WHERE name='chat_messages'")) {
                assertFalse(tables.moveToFirst());
            }
            try (Cursor patches = connection.query("SELECT version FROM dictionary_patch")) {
                assertTrue(patches.moveToFirst());
            }
            assertTrue(copy.dictionaryDao().searchByPrefix("apple").stream()
                    .anyMatch(item -> "apple".equals(item.word.word) && item.meaning != null));
        } finally {
            copy.close();
            context.deleteDatabase(name);
        }
    }

    @Test
    public void upgradeRemovesEmptyTableAndKeepsSavedWords() {
        AppDatabase.MIGRATION_3_4.migrate(db);
        try (Cursor tables = db.query("SELECT 1 FROM sqlite_master WHERE name='chat_messages'")) {
            assertFalse(tables.moveToFirst());
        }
        try (Cursor words = db.query("SELECT word FROM my_words WHERE owner_id='one'")) {
            assertTrue(words.moveToFirst());
            assertEquals("apple", words.getString(0));
        }
        try (Cursor patches = db.query("SELECT version FROM dictionary_patch")) {
            assertFalse(patches.moveToFirst());
        }
    }

    @Test
    public void patchUsesContentAfterIdsChangeAndRunsOnce() {
        AppDatabase.MIGRATION_3_4.migrate(db);
        Context context = ApplicationProvider.getApplicationContext();
        db.execSQL("INSERT INTO grammar_examples VALUES (900, 7, 'She looks for her little brother.', 'old', 0, NULL)");
        db.execSQL("INSERT INTO grammar_examples VALUES (63, 7, 'Other sentence.', 'original', 0, NULL)");
        db.execSQL("INSERT INTO definitions VALUES (90, 'sample [[tag]]', 'N')");
        db.execSQL("INSERT INTO pronunciations VALUES (91, 42, '/.bad', NULL)");
        db.execSQL("INSERT INTO topic_words (id,topic_id,word,meaning) VALUES (920, 8, 'Bosum','test')");
        DictionaryPatch.apply(db, context.getResources());
        try (Cursor rows = db.query("SELECT is_correct FROM grammar_examples ORDER BY id")) {
            assertTrue(rows.moveToFirst());
            assertEquals(0, rows.getInt(0));
            assertTrue(rows.moveToNext());
            assertEquals(1, rows.getInt(0));
        }
        try (Cursor words = db.query("SELECT word FROM topic_words WHERE id=920")) {
            assertTrue(words.moveToFirst());
            assertEquals("Bosom", words.getString(0));
        }
        try (Cursor definitions = db.query("SELECT definition FROM definitions WHERE id=90")) {
            assertTrue(definitions.moveToFirst());
            assertEquals("sample", definitions.getString(0));
        }
        try (Cursor ipa = db.query("SELECT 1 FROM pronunciations")) {
            assertFalse(ipa.moveToFirst());
        }
        db.execSQL("UPDATE definitions SET definition='sample [[new]]' WHERE id=90");
        DictionaryPatch.apply(db, context.getResources());
        try (Cursor definitions = db.query("SELECT definition FROM definitions WHERE id=90")) {
            assertTrue(definitions.moveToFirst());
            assertEquals("sample [[new]]", definitions.getString(0));
        }
    }

    @Test
    public void upgradeKeepsNonEmptyLegacyTable() {
        db.execSQL("INSERT INTO chat_messages VALUES (1)");
        AppDatabase.MIGRATION_3_4.migrate(db);
        try (Cursor messages = db.query("SELECT id FROM chat_messages")) {
            assertTrue(messages.moveToFirst());
            assertEquals(1, messages.getInt(0));
        }
    }
}
