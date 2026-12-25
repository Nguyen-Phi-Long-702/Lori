package com.example.lori.data.remote;

import static org.junit.Assert.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.lori.data.local.TokenStore;
import com.example.lori.data.remote.api.AuthApi;
import com.example.lori.data.remote.dto.AuthResponse;

import org.junit.Before;
import org.junit.Test;

import java.io.IOException;

import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import retrofit2.Call;

public class TokenAuthenticatorTest {

    private final TokenStore store = mock(TokenStore.class);
    private final AuthApi api = mock(AuthApi.class);
    @SuppressWarnings("unchecked")
    private final Call<AuthResponse> call = mock(Call.class);
    private final TokenAuthenticator authenticator = new TokenAuthenticator(store, api);
    private final Response unauthorized = new Response.Builder()
            .request(new Request.Builder().url("https://example.org/api/me").build())
            .protocol(Protocol.HTTP_1_1).code(401).message("Unauthorized").build();

    @Before
    public void setUp() {
        when(store.getRefreshToken()).thenReturn("refresh");
        when(api.refresh(any())).thenReturn(call);
    }

    @Test
    public void revokedRefreshExpiresSession() throws IOException {
        when(call.execute()).thenReturn(retrofit2.Response.error(401, ResponseBody.create("", null)));
        assertNull(authenticator.authenticate(null, unauthorized));
        verify(store).expire();
    }

    @Test
    public void networkFailureKeepsSession() throws IOException {
        when(call.execute()).thenThrow(new IOException());
        assertNull(authenticator.authenticate(null, unauthorized));
        verify(store, never()).expire();
    }

    @Test
    public void staleRejectionDoesNotExpireNewSession() throws IOException {
        when(store.getRefreshToken()).thenReturn("old", "new");
        when(call.execute()).thenReturn(retrofit2.Response.error(401, ResponseBody.create("", null)));
        assertNull(authenticator.authenticate(null, unauthorized));
        verify(store, never()).expire();
    }
}
