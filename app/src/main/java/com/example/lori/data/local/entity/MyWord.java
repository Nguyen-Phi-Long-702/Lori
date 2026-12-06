package com.example.lori.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import java.util.Date;

//Một từ user lưu vào "Từ vựng của tôi" (hiện chỉ lưu từ màn Nhận diện ảnh). Chỉ lưu trên máy, không đồng bộ lên Backend
//Mỗi từ thuộc về một tài khoản; trong cùng tài khoản word là duy nhất: lưu lại từ đã có thì bị bỏ qua
@Entity(tableName = "my_words", indices = {@Index(value = {"owner_id", "word"}, unique = true)})
public class MyWord {
    @PrimaryKey(autoGenerate = true)
    public int id;

    //Id người dùng (UUID) sở hữu từ này. "" = từ lưu từ bản cũ chưa có tài khoản, tài khoản đầu tiên dùng tới sẽ nhận (MyWordDao.adoptLegacy)
    @NonNull
    @ColumnInfo(name = "owner_id", defaultValue = "''")
    public String ownerId = "";

    @NonNull
    public String word;

    //IPA lấy từ từ điển Lori; null nếu từ điển không có
    public String ipa;

    @NonNull
    public String meaning;

    //Câu ví dụ do AI tạo và bản dịch tiếng Việt; null nếu AI không tạo được
    public String example;

    @ColumnInfo(name = "example_vi")
    public String exampleVi;

    @NonNull
    @ColumnInfo(name = "saved_at")
    public Date savedAt;
}