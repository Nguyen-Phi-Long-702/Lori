package com.example.lori.data.local.entity;

import androidx.room.Embedded;

public class DictionarySuggestion {
    @Embedded
    public DictionaryWord word;
    public String meaning;
}
