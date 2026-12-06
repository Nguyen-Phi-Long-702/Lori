package com.example.lori.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import okio.ByteString;

public class JwtSubjectTest {

    //Dựng JWT giả: header.payload.chữ-ký (payload mã hóa base64url như Backend)
    private static String jwt(String payloadJson) {
        return "eyJhbGciOiJIUzI1NiJ9." + ByteString.encodeUtf8(payloadJson).base64Url() + ".signature";
    }

    @Test
    public void of_validToken_returnsSubject() {
        String id = "0b6d6c1e-5a3f-4c0e-9a77-7f2f1f1d9c11";

        assertEquals(id, JwtSubject.of(jwt("{\"sub\":\"" + id + "\",\"exp\":1}")));
    }

    @Test
    public void of_malformedToken_returnsNull() {
        assertNull(JwtSubject.of(null));
        assertNull(JwtSubject.of(""));
        assertNull(JwtSubject.of("khong-co-dau-cham"));
        assertNull(JwtSubject.of("a.%%%.c"));
        assertNull(JwtSubject.of(jwt("khong phai json")));
        assertNull(JwtSubject.of(jwt("[1,2]")));
    }

    @Test
    public void of_missingOrEmptySubject_returnsNull() {
        assertNull(JwtSubject.of(jwt("{\"exp\":1}")));
        assertNull(JwtSubject.of(jwt("{\"sub\":\"\"}")));
        assertNull(JwtSubject.of(jwt("{\"sub\":{\"a\":1}}")));
    }
}
