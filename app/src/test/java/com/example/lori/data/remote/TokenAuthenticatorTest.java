package com.example.lori.data.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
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
import java.net.SocketTimeoutException;

import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.ByteString;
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
    public void networkFailureReachesCallerWithoutExpiringSession() throws IOException {
        IOException failure = new IOException();
        when(call.execute()).thenThrow(failure);
        assertSame(failure, assertThrows(IOException.class, () -> authenticator.authenticate(null, unauthorized)));
        verify(store, never()).expire();
    }

    @Test
    public void refreshTimeoutKeepsItsTypeAndAllowsRetry() throws IOException {
        AuthResponse renewed = new AuthResponse();
        renewed.accessToken = "renewed";
        renewed.refreshToken = "next";
        when(call.execute()).thenThrow(new SocketTimeoutException()).thenReturn(retrofit2.Response.success(renewed));

        assertThrows(SocketTimeoutException.class, () -> authenticator.authenticate(null, unauthorized));
        verify(store, never()).expire();
        verify(store, never()).saveTokens(any(), any());
        Request retry = authenticator.authenticate(null, unauthorized);
        assertEquals("Bearer renewed", retry.header("Authorization"));
        verify(store).saveTokens("renewed", "next");
    }

    @Test
    public void unavailableRefreshDoesNotReturnOriginalUnauthorized() throws IOException {
        when(call.execute()).thenReturn(retrofit2.Response.error(503, ResponseBody.create("", null)));
        TokenAuthenticator.RefreshException failure = assertThrows(TokenAuthenticator.RefreshException.class,
                () -> authenticator.authenticate(null, unauthorized));
        assertEquals(503, failure.code);
        verify(store, never()).expire();
    }

    @Test
    public void incompleteRefreshCannotOverwriteSession() throws IOException {
        AuthResponse incomplete = new AuthResponse();
        incomplete.accessToken = "renewed";
        when(call.execute()).thenReturn(retrofit2.Response.success(incomplete));
        assertThrows(TokenAuthenticator.RefreshException.class, () -> authenticator.authenticate(null, unauthorized));
        verify(store, never()).saveTokens(any(), any());
        verify(store, never()).expire();
    }

    private String accessToken(String user, String version) {
        return "header." + ByteString.encodeUtf8("{\"sub\":\"" + user + "\"}").base64Url() + "." + version;
    }

    private Response sentWith(String token) {
        Request request = unauthorized.request().newBuilder().header("Authorization", "Bearer " + token).build();
        return unauthorized.newBuilder().request(request).build();
    }

    @Test
    public void concurrentRefreshReusesTokenOnlyForSameAccount() throws IOException {
        String current = accessToken("first", "new");
        when(store.getAccessToken()).thenReturn(current);
        Request retry = authenticator.authenticate(null, sentWith(accessToken("first", "old")));
        assertEquals("Bearer " + current, retry.header("Authorization"));
        verify(api, never()).refresh(any());
    }

    @Test
    public void accountChangeCannotReplayPreviousRequest() {
        when(store.getAccessToken()).thenReturn(accessToken("second", "new"));
        Response original = sentWith(accessToken("first", "old"));
        assertThrows(TokenAuthenticator.RefreshException.class, () -> authenticator.authenticate(null, original));
        verify(api, never()).refresh(any());
        verify(store, never()).expire();
    }

    @Test
    public void secondUnauthorizedStopsWithoutDeclaringCurrentSessionExpired() {
        Response retry = unauthorized.newBuilder().priorResponse(unauthorized).build();
        assertThrows(TokenAuthenticator.RefreshException.class, () -> authenticator.authenticate(null, retry));
        verify(api, never()).refresh(any());
        verify(store, never()).expire();
    }

    @Test
    public void authenticationEndpointsKeepTheirOwnErrors() throws IOException {
        Request login = new Request.Builder().url("https://example.org/api/auth/login").build();
        assertNull(authenticator.authenticate(null, unauthorized.newBuilder().request(login).build()));
        verify(api, never()).refresh(any());
    }

    @Test
    public void staleRejectionDoesNotExpireNewSession() throws IOException {
        when(store.getRefreshToken()).thenReturn("old", "new");
        when(call.execute()).thenReturn(retrofit2.Response.error(401, ResponseBody.create("", null)));
        assertThrows(TokenAuthenticator.RefreshException.class, () -> authenticator.authenticate(null, unauthorized));
        verify(store, never()).expire();
    }
}
