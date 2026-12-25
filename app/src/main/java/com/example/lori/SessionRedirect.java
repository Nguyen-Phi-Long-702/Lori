package com.example.lori;

import android.content.Intent;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.Observer;

import com.example.lori.data.local.SessionManager;

final class SessionRedirect implements DefaultLifecycleObserver, Observer<Boolean> {

    private final AppCompatActivity activity;
    private final SessionManager session;

    private SessionRedirect(AppCompatActivity activity) {
        this.activity = activity;
        session = SessionManager.getInstance(activity);
    }

    static void attach(AppCompatActivity activity) {
        activity.getLifecycle().addObserver(new SessionRedirect(activity));
    }

    @Override
    public void onResume(LifecycleOwner owner) {
        if (!session.isLoggedIn()) {
            onChanged(true);
            return;
        }
        session.getExpired().observe(owner, this);
    }

    @Override
    public void onPause(LifecycleOwner owner) {
        session.getExpired().removeObserver(this);
    }

    @Override
    public void onChanged(Boolean expired) {
        if (Boolean.TRUE.equals(expired) && !session.isLoggedIn() && !activity.isFinishing()) {
            Toast.makeText(activity, R.string.auth_error_session_expired, Toast.LENGTH_LONG).show();
            activity.startActivity(new Intent(activity, AuthActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            activity.finish();
        }
    }
}
