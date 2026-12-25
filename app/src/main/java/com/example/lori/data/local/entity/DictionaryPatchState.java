package com.example.lori.data.local.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "dictionary_patch")
public class DictionaryPatchState {
    @PrimaryKey
    public int version;
}
