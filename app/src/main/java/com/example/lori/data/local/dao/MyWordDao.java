package com.example.lori.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.lori.data.local.entity.MyWord;

import java.util.List;

@Dao
public interface MyWordDao {
    //Từ đã có (trùng word) thì bị bỏ qua. Trả về id dòng cho từng từ theo đúng thứ tự; từ bị bỏ qua có id = -1
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long[] insertAll(List<MyWord> words);

    //Từ của một tài khoản, từ mới lưu nằm trên cùng. LiveData: danh sách tự cập nhật khi bảng đổi
    @Query("SELECT * FROM my_words WHERE owner_id = :ownerId ORDER BY saved_at DESC, id DESC")
    LiveData<List<MyWord>> observeByOwner(String ownerId);

    //Gán các từ cũ chưa có chủ ("") cho tài khoản này. OR IGNORE: từ trùng với từ tài khoản đã có thì để nguyên, không báo lỗi
    @Query("UPDATE OR IGNORE my_words SET owner_id = :ownerId WHERE owner_id = ''")
    int adoptLegacy(String ownerId);

    //Xóa một từ của tài khoản. Có owner_id để không xóa nhầm từ của tài khoản khác; trả số dòng đã xóa
    @Query("DELETE FROM my_words WHERE id = :id AND owner_id = :ownerId")
    int deleteByIdAndOwner(int id, String ownerId);

    //Dùng để kiểm tra trong test
    @Query("SELECT COUNT(*) FROM my_words")
    int count();

    @Query("SELECT COUNT(*) FROM my_words WHERE owner_id = :ownerId")
    int countByOwner(String ownerId);
}