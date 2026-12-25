package com.example.lori.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.app.Application;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.example.lori.R;
import com.example.lori.data.remote.dto.UserResponse;

import org.junit.Rule;
import org.junit.Test;

public class SettingsViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    @Test
    public void missingExpiryIsLifetimeOnlyForLifetimePlan() {
        Application app = mock(Application.class);
        when(app.getString(R.string.settings_premium_row_status_active)).thenReturn("active");
        when(app.getString(R.string.premium_plan_lifetime_name)).thenReturn("lifetime");
        SettingsViewModel model = new SettingsViewModel(app);
        UserResponse user = new UserResponse();
        user.premium = true;
        user.premiumPlanType = "MONTHLY";
        assertEquals("active", model.formatPremium(user));
        user.premiumPlanType = "LIFETIME";
        assertEquals("lifetime", model.formatPremium(user));
    }
}
