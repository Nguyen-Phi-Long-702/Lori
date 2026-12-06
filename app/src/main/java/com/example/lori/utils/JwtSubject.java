package com.example.lori.utils;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import okio.ByteString;

//Đọc "sub" (id người dùng) trong phần payload của JWT. Chỉ giải mã, KHÔNG kiểm tra chữ ký (việc đó là của Backend)
public final class JwtSubject {

    private JwtSubject() {
    }

    //Trả về null nếu token null, sai định dạng hoặc không có "sub"
    public static String of(String jwt) {
        if (jwt == null) {
            return null;
        }
        String[] parts = jwt.split("\\.");
        if (parts.length < 2) {
            return null;
        }
        ByteString payload = ByteString.decodeBase64(parts[1]);
        if (payload == null) {
            return null;
        }
        try {
            JsonElement sub = JsonParser.parseString(payload.utf8()).getAsJsonObject().get("sub");
            if (sub == null || !sub.isJsonPrimitive() || sub.getAsString().isEmpty()) {
                return null;
            }
            return sub.getAsString();
        } catch (RuntimeException e) {
            //Payload không phải JSON object
            return null;
        }
    }
}
