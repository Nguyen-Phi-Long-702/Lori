package com.example.lori.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.SQLException;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.sqlite.db.SupportSQLiteDatabase;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

//Sửa dữ liệu của dictionary.db đóng sẵn trong APK. Chạy ở mỗi lần mở DB nên mỗi bước tự kiểm tra, chạy lại không tạo dòng trùng
final class DictionaryPatch {

    private static final String TAG = "DictionaryPatch";

    //{từ, từ loại, nghĩa}: các từ cơ bản đóng gói thiếu nghĩa (L20-09)
    private static final String[][] MISSING_DEFINITIONS = {
            {"baby", "N", "Em bé, trẻ sơ sinh."},
            {"baby", "N", "Con vật mới sinh, con non."},
            {"eat", "V", "Ăn."},
            {"eat", "V", "Ăn mòn, làm mòn dần."},
            {"friendship", "N", "Tình bạn, tình hữu nghị."},
            {"machine", "N", "Máy, máy móc."},
            {"machine", "N", "Bộ máy, cỗ máy (của một tổ chức)."},
            {"music", "N", "Âm nhạc, nhạc."},
            {"music", "N", "Bản nhạc, bản ký âm."},
            {"new", "A", "Mới."},
            {"new", "A", "Mới lạ, chưa quen thuộc."},
            {"table", "N", "Cái bàn."},
            {"table", "N", "Bảng, bảng biểu."},
            {"white", "A", "Trắng."},
            {"white", "N", "Màu trắng."},
            {"white", "N", "Lòng trắng (trứng)."}
    };

    //Mục gõ sai chính tả, đã có mục đúng đứng cạnh (L20-03)
    private static final String MISSPELLED_WORD = "apple-cheecked";

    //word_id của 153 dòng word_definitions trong dictionary.db đóng gói không còn mục từ cha trong words (LORI-1210-03)
    private static final String ORPHAN_WORD_IDS = "63649, 278072, 278314, 278403, 325334, 326126";

    //{nhãn, nghĩa đang thiếu nhãn}: nghĩa xúc phạm đang hiện như nghĩa thường (LORI-03). Nhãn theo khuôn các nghĩa đã gắn nhãn trong dữ liệu
    private static final String[][] OFFENSIVE_LABELS = {
            {"(xúc phạm, xúc phạm dân tộc, từ lóng) ", "Người Mỹ bản địa hành động và/hoặc suy nghĩ như người da trắng."}
    };

    //Mã đánh dấu wiki còn sót trong nghĩa, ví dụ [[Mỹ><thgt]] hoặc [[|]] (ND-08)
    private static final Pattern WIKI_MARKUP = Pattern.compile("\\[\\[[^\\[\\]]*\\]\\]");

    private DictionaryPatch() {
    }

    static void apply(@NonNull SupportSQLiteDatabase db) {
        db.beginTransaction();
        try {
            for (String[] row : MISSING_DEFINITIONS) {
                addDefinition(db, row[0], row[1], row[2]);
            }
            for (String[] row : DictionaryPatchData.MORE_DEFINITIONS) {
                addDefinition(db, row[0], row[1], row[2]);
            }
            for (String[] row : OFFENSIVE_LABELS) {
                addLabel(db, row[0], row[1]);
            }
            removeWord(db, MISSPELLED_WORD);
            removeOrphanDefinitions(db);
            fixContent(db);
            removeWrongCards(db);
            removeDuplicateCards(db);
            fixGrammarExamples(db);
            cleanDefinitions(db);
            db.setTransactionSuccessful();
        } catch (SQLException e) {
            //Dữ liệu từ điển chỉ là phần bổ sung: lỗi ở đây không được làm app không mở được
            Log.w(TAG, "Không áp dụng được bản vá từ điển", e);
        } finally {
            db.endTransaction();
        }
    }

    private static void addDefinition(SupportSQLiteDatabase db, String word, String pos, String meaning) {
        long wordId = firstLong(db, "SELECT id FROM words WHERE lang_code = 'en' AND word = ?", word);
        if (wordId < 0) {
            return;
        }
        long existing = firstLong(db, "SELECT 1 FROM word_definitions wd "
                + "JOIN definitions d ON d.id = wd.definition_id "
                + "WHERE wd.word_id = ? AND d.definition = ?", wordId, meaning);
        if (existing >= 0) {
            return;
        }
        ContentValues definition = new ContentValues();
        definition.put("definition", meaning);
        definition.put("pos", pos);
        long definitionId = db.insert("definitions", SQLiteDatabase.CONFLICT_NONE, definition);

        ContentValues link = new ContentValues();
        link.put("word_id", wordId);
        link.put("definition_id", definitionId);
        db.insert("word_definitions", SQLiteDatabase.CONFLICT_NONE, link);
    }

    //Gắn nhãn vào đầu nghĩa; chạy lại không gắn hai lần vì nghĩa đã đổi nên không còn khớp điều kiện
    private static void addLabel(SupportSQLiteDatabase db, String label, String definition) {
        db.execSQL("UPDATE definitions SET definition = ? || definition WHERE definition = ?",
                new Object[]{label, definition});
    }

    //Chỉ xóa mục từ và liên kết nghĩa của nó; dòng trong definitions giữ lại vì mục đúng còn dùng chung
    private static void removeWord(SupportSQLiteDatabase db, String word) {
        long wordId = firstLong(db, "SELECT id FROM words WHERE lang_code = 'en' AND word = ?", word);
        if (wordId < 0) {
            return;
        }
        db.execSQL("DELETE FROM word_definitions WHERE word_id = ?", new Object[]{wordId});
        db.execSQL("DELETE FROM words WHERE id = ?", new Object[]{wordId});
    }

    //Chỉ xóa liên kết nghĩa của các word_id đã biết mà words vẫn chưa có; dòng trong definitions giữ nguyên
    private static void removeOrphanDefinitions(SupportSQLiteDatabase db) {
        db.execSQL("DELETE FROM word_definitions WHERE word_id IN (" + ORPHAN_WORD_IDS + ") "
                + "AND word_id NOT IN (SELECT id FROM words)");
    }

    //Chỉ ghi đè khi cột còn đúng giá trị cũ nên chạy lại không ghi đè nội dung đã sửa
    private static void fixContent(SupportSQLiteDatabase db) {
        for (String[] row : DictionaryPatchData.CONTENT_FIXES) {
            db.execSQL("UPDATE " + row[0] + " SET " + row[2] + " = ? WHERE id = ? AND " + row[2] + " IS ?",
                    new Object[]{row[4], Long.valueOf(row[1]), row[3]});
        }
    }

    //Điều kiện nghĩa giúp không xóa nhầm nếu dữ liệu đã khác
    private static void removeWrongCards(SupportSQLiteDatabase db) {
        for (String[] row : DictionaryPatchData.WRONG_CARDS) {
            db.execSQL("DELETE FROM topic_words WHERE id = ? AND meaning = ?",
                    new Object[]{Long.valueOf(row[0]), row[1]});
        }
    }

    //Cùng chủ đề, cùng từ: giữ thẻ đứng trước (id nhỏ nhất), xóa các thẻ sau rồi cập nhật lại số từ của chủ đề. Tiến độ học tính theo chủ đề nên không mất tiến độ
    private static void removeDuplicateCards(SupportSQLiteDatabase db) {
        db.execSQL("DELETE FROM topic_words WHERE id IN (SELECT d.id FROM topic_words d "
                + "JOIN topic_words k ON k.topic_id = d.topic_id "
                + "AND lower(trim(k.word)) = lower(trim(d.word)) AND k.id < d.id)");
        db.execSQL("UPDATE topics SET word_count = (SELECT COUNT(*) FROM topic_words WHERE topic_id = topics.id) "
                + "WHERE word_count <> (SELECT COUNT(*) FROM topic_words WHERE topic_id = topics.id)");
    }

    //Ví dụ 63 đúng ngữ pháp nên không đánh dấu sai; bỏ chữ "(Câu sai)" ở đầu nghĩa vì giao diện đã có nhãn "Câu sai"
    private static void fixGrammarExamples(SupportSQLiteDatabase db) {
        db.execSQL("UPDATE grammar_examples SET is_correct = 1, sentence_vi = 'Cô ấy tìm kiếm em trai mình.' "
                + "WHERE id = 63 AND is_correct = 0");
        db.execSQL("UPDATE grammar_examples SET sentence_vi = substr(sentence_vi, 11) "
                + "WHERE sentence_vi LIKE '(Câu sai) %'");
    }

    //Gỡ mã wiki khỏi nghĩa. Nghĩa còn mã không gỡ được hoặc rỗng thì bỏ liên kết với từ; nghĩa "." chỉ bỏ liên kết khi từ còn nghĩa khác. Chỉ chạy khi nghĩa mẫu 155021 còn mã wiki, để không quét cả bảng definitions ở mỗi lần mở DB
    private static void cleanDefinitions(SupportSQLiteDatabase db) {
        if (firstLong(db, "SELECT 1 FROM definitions WHERE id = 155021 AND definition LIKE '[[%'") < 0) {
            return;
        }
        List<Long> ids = new ArrayList<>();
        List<String> texts = new ArrayList<>();
        try (Cursor cursor = db.query("SELECT id, definition FROM definitions "
                + "WHERE definition LIKE '%[[%' OR definition LIKE '%]]%'")) {
            while (cursor.moveToNext()) {
                ids.add(cursor.getLong(0));
                texts.add(cursor.getString(1));
            }
        }
        for (int i = 0; i < ids.size(); i++) {
            String cleaned = WIKI_MARKUP.matcher(texts.get(i)).replaceAll("").replaceAll("\\s{2,}", " ").trim();
            if (!cleaned.equals(texts.get(i))) {
                db.execSQL("UPDATE definitions SET definition = ? WHERE id = ?", new Object[]{cleaned, ids.get(i)});
            }
        }
        db.execSQL("DELETE FROM word_definitions WHERE definition_id IN (SELECT id FROM definitions "
                + "WHERE definition LIKE '%[[%' OR definition LIKE '%]]%' OR definition LIKE '%{{%' OR definition = '')");
        db.execSQL("DELETE FROM word_definitions WHERE definition_id IN (SELECT id FROM definitions WHERE definition = '.') "
                + "AND EXISTS (SELECT 1 FROM word_definitions o JOIN definitions od ON od.id = o.definition_id "
                + "WHERE o.word_id = word_definitions.word_id AND od.definition <> '.')");
    }

    //Giá trị cột đầu của dòng đầu tiên; -1 nếu không có dòng nào
    private static long firstLong(SupportSQLiteDatabase db, String sql, Object... args) {
        try (Cursor cursor = db.query(sql, args)) {
            return cursor.moveToFirst() ? cursor.getLong(0) : -1;
        }
    }
}
