package com.example.lori.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.Cursor;

import androidx.room.Room;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.lori.data.local.dao.DictionaryDao;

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
            try (Cursor repeated = connection.query("SELECT 1 FROM grammar_lessons l "
                    + "JOIN grammar_examples e ON e.lesson_id = l.id "
                    + "WHERE instr(l.content_html, e.sentence_en) > 0")) {
                assertFalse(repeated.moveToFirst());
            }
            try (Cursor table = connection.query("SELECT content_html FROM grammar_lessons WHERE id = 8")) {
                assertTrue(table.moveToFirst());
                assertTrue(table.getString(0).contains("<td>theirs</td>"));
            }
            assertTrue(copy.dictionaryDao().searchByPrefix("metrical").stream()
                    .anyMatch(item -> "Có vận luật (thơ ca).".equals(item.meaning)));
            assertCorrectedWords(copy);
            assertTrue(copy.dictionaryDao().searchByPrefix("apple").stream()
                    .anyMatch(item -> "apple".equals(item.word.word) && item.meaning != null));
        } finally {
            copy.close();
            context.deleteDatabase(name);
        }
    }

    @Test
    public void upgradeCorrectsWordsAfterPreviousLabelCleanup() {
        AppDatabase.MIGRATION_3_4.migrate(db);
        db.execSQL("INSERT INTO dictionary_patch (version) VALUES (5)");
        db.execSQL("INSERT INTO words (id, word, lang_code) VALUES "
                + "(1, 'commode', 'en'), (2, 'commondo', 'en'), (3, 'seventi', 'en')");
        db.execSQL("INSERT INTO definitions (id, definition, pos) VALUES (1, 'Tủ nhiều ngăn.', 'N'), "
                + "(2, 'Ghế đi ỉa (thủng giữa để đặt bô đi ỉa) (cũng night commondo).', 'N'), "
                + "(3, '(the seventies) những năm bảy mươi (từ 70 đến 70 của (thế kỷ))', 'N')");
        db.execSQL("INSERT INTO definitions (id, definition, pos) VALUES (4, 'Tủ com mốt.', 'N')");
        db.execSQL("INSERT INTO word_definitions (word_id, definition_id) VALUES (1, 1), (2, 2), (3, 3), (2, 4)");
        Context context = ApplicationProvider.getApplicationContext();
        DictionaryPatch.apply(db, context.getResources());
        assertCorrectedWords(room);
        assertEquals("Tủ nhiều ngăn.", room.dictionaryDao().getDefinitions(1).get(0).definition);
    }

    private static void assertCorrectedWords(AppDatabase database) {
        DictionaryDao dao = database.dictionaryDao();
        assertNull(dao.getExactWord("commondo"));
        assertNull(dao.getExactWord("seventi"));
        int nightCommode = dao.getExactWord("night commode").id;
        assertEquals(1, dao.getDefinitions(nightCommode).size());
        assertTrue(dao.getDefinitions(nightCommode).get(0).definition.contains("night commode"));
        assertTrue(dao.getDefinitions(dao.getExactWord("seventy").id).stream()
                .anyMatch(item -> item.definition.contains("từ năm 70 đến năm 79")));
    }

    @Test
    public void upgradeAlignsParticipleExplanationWithRevisedExample() {
        AppDatabase.MIGRATION_3_4.migrate(db);
        db.execSQL("INSERT INTO dictionary_patch (version) VALUES (4)");
        String example = "<em>Written in English, the book reached a wider audience.</em> ";
        db.execSQL("INSERT INTO grammar_lessons (id, title, title_vi, level, content_html, order_index) "
                + "VALUES (91, 'Participle Clauses', 'Mệnh đề phân từ', 'advanced', ?, 29)",
                new Object[]{example + "(= The book, which was written in 1990...)"});
        Context context = ApplicationProvider.getApplicationContext();
        DictionaryPatch.apply(db, context.getResources());
        try (Cursor lesson = db.query("SELECT content_html FROM grammar_lessons WHERE id = 91")) {
            assertTrue(lesson.moveToFirst());
            assertEquals(example + "(= The book, which was written in English...)", lesson.getString(0));
        }
    }

    @Test
    public void upgradePreservesNestedMeaningAndRemovesDuplicateParentheses() {
        AppDatabase.MIGRATION_3_4.migrate(db);
        db.execSQL("INSERT INTO dictionary_patch (version) VALUES (3)");
        db.execSQL("INSERT INTO definitions VALUES (1, 'Sách ((nghĩa đen) & (nghĩa bóng)).', 'N'), "
                + "(2, 'Hàm (ví dụ f(x)).', 'N'), (3, 'Người bán hàng ((cũng) shop assistant).', 'N'), "
                + "(4, 'Tường chung (của hai căn nhà)).', 'N'), (5, 'Đánh ((quả bóng).', 'V')");
        Context context = ApplicationProvider.getApplicationContext();
        DictionaryPatch.apply(db, context.getResources());
        try (Cursor rows = db.query("SELECT definition FROM definitions ORDER BY id")) {
            assertTrue(rows.moveToFirst());
            assertEquals("Sách (nghĩa đen & nghĩa bóng).", rows.getString(0));
            assertTrue(rows.moveToNext());
            assertEquals("Hàm (ví dụ f(x)).", rows.getString(0));
            assertTrue(rows.moveToNext());
            assertEquals("Người bán hàng (cũng shop assistant).", rows.getString(0));
            assertTrue(rows.moveToNext());
            assertEquals("Tường chung (của hai căn nhà).", rows.getString(0));
            assertTrue(rows.moveToNext());
            assertEquals("Đánh (quả bóng).", rows.getString(0));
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
