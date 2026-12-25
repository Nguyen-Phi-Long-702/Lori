package com.example.lori.data.local;

import android.content.Context;
import android.database.Cursor;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.room.migration.Migration;

import com.example.lori.data.local.dao.MyWordDao;
import com.example.lori.data.local.entity.MyWord;
import com.example.lori.data.local.dao.DictionaryDao;
import com.example.lori.data.local.dao.GrammarDao;
import com.example.lori.data.local.dao.ProgressDao;
import com.example.lori.data.local.dao.QuizDao;
import com.example.lori.data.local.dao.TopicDao;
import com.example.lori.data.local.dao.TopicWordDao;
import com.example.lori.data.local.entity.DictionaryPatchState;
import com.example.lori.data.local.entity.Definition;
import com.example.lori.data.local.entity.DictionaryWord;
import com.example.lori.data.local.entity.GrammarExample;
import com.example.lori.data.local.entity.GrammarLesson;
import com.example.lori.data.local.entity.GrammarQuiz;
import com.example.lori.data.local.entity.Topic;
import com.example.lori.data.local.entity.TopicWord;
import com.example.lori.data.local.entity.UserProgressLocal;
import com.example.lori.data.local.entity.VocabQuiz;
import com.example.lori.data.local.entity.WordDefinition;
import com.example.lori.data.local.entity.WordPronunciation;
import com.example.lori.data.local.entity.WordRelation;

@Database(
        entities = {
                DictionaryWord.class, Definition.class, WordPronunciation.class,
                WordDefinition.class, WordRelation.class,
                Topic.class, TopicWord.class,
                GrammarLesson.class, GrammarExample.class,
                VocabQuiz.class, GrammarQuiz.class,
                UserProgressLocal.class, DictionaryPatchState.class, MyWord.class
        },
        version = 4,
        exportSchema = true
)
@TypeConverters({Converters.class})
public abstract class AppDatabase extends RoomDatabase {

    public abstract DictionaryDao dictionaryDao();
    public abstract TopicDao topicDao();
    public abstract TopicWordDao topicWordDao();
    public abstract GrammarDao grammarDao();
    public abstract QuizDao quizDao();
    public abstract ProgressDao progressDao();
    public abstract MyWordDao myWordDao();

    //Version 1 → 2: thêm bảng my_words. Câu lệnh phải khớp đúng những gì Room mong đợi từ MyWord (tên cột, kiểu, NOT NULL, chỉ mục duy nhất)
    private static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `my_words` ("
                    + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`word` TEXT NOT NULL, "
                    + "`ipa` TEXT, "
                    + "`meaning` TEXT NOT NULL, "
                    + "`example` TEXT, "
                    + "`example_vi` TEXT, "
                    + "`saved_at` INTEGER NOT NULL)");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_my_words_word` ON `my_words` (`word`)");
        }
    };

    //Version 2 → 3: thêm owner_id (từ cũ nhận "" ), đổi chỉ mục duy nhất từ (word) sang (owner_id, word). Chỉ mục phải đúng tên Room mong đợi
    private static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE `my_words` ADD COLUMN `owner_id` TEXT NOT NULL DEFAULT ''");
            db.execSQL("DROP INDEX IF EXISTS `index_my_words_word`");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_my_words_owner_id_word` ON `my_words` (`owner_id`, `word`)");
        }
    };

    static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS dictionary_patch (version INTEGER NOT NULL PRIMARY KEY)");
            removeUnusedChatTable(db);
        }
    };

    private static void removeUnusedChatTable(SupportSQLiteDatabase db) {
        try (Cursor table = db.query("SELECT 1 FROM sqlite_master WHERE type='table' AND name='chat_messages'")) {
            if (!table.moveToFirst()) return;
        }
        try (Cursor messages = db.query("SELECT 1 FROM chat_messages LIMIT 1")) {
            if (messages.moveToFirst()) return;
        }
        db.execSQL("DROP TABLE chat_messages");
    }

    //Singleton instance để toàn bộ ứng dụng sử dụng chung một db
    private static volatile AppDatabase INSTANCE;

    public static AppDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = openDatabase(context.getApplicationContext(), "dictionary.db");
                }
            }
        }
        return INSTANCE;
    }

    static AppDatabase openDatabase(Context app, String name) {
        return Room.databaseBuilder(app, AppDatabase.class, name)
                //Khởi tạo db từ file có sẵn trong assets
                .createFromAsset("databases/dictionary.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .addCallback(new Callback() {
                    @Override
                    public void onCreate(@NonNull SupportSQLiteDatabase db) {
                        super.onCreate(db);
                        //Asset có user_version = 0 nên không đi qua migration.
                        removeUnusedChatTable(db);
                    }

                    @Override
                    public void onOpen(@NonNull SupportSQLiteDatabase db) {
                        super.onOpen(db);
                        // Phân biệt chữ hoa/thường khi tìm kiếm bằng like
                        db.execSQL("PRAGMA case_sensitive_like = ON");
                        DictionaryPatch.apply(db, app.getResources());
                    }
                })
                .build();
    }
}
