package com.example.lori.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.RadioGroup;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.lori.R;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class LearningLayoutTest {
    @Test
    public void segmentedTabsAreSelectableInBothThemes() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            verifyTabs(Configuration.UI_MODE_NIGHT_NO);
            verifyTabs(Configuration.UI_MODE_NIGHT_YES);
        });
    }

    private void verifyTabs(int mode) {
        Context app = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(app.getResources().getConfiguration());
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | mode;
        Context context = new ContextThemeWrapper(app.createConfigurationContext(config), R.style.Theme_Lori);
        FrameLayout parent = new FrameLayout(context);
        LayoutInflater inflater = LayoutInflater.from(context);
        for (int layout : new int[]{R.layout.fragment_topic_list, R.layout.fragment_dictionary,
                R.layout.fragment_translate, R.layout.fragment_grammar_list, R.layout.fragment_exam_review,
                R.layout.fragment_exam_list, R.layout.fragment_leaderboard}) {
            View screen = inflater.inflate(layout, parent, false);
            RadioGroup group = findTabs(screen);
            assertTrue(group.getCheckedRadioButtonId() != View.NO_ID);
            View last = group.getChildAt(group.getChildCount() - 1);
            last.performClick();
            assertEquals(last.getId(), group.getCheckedRadioButtonId());
        }
    }

    private RadioGroup findTabs(View screen) {
        for (int id : new int[]{R.id.chipGroupSubtabs, R.id.chipGroupDictionarySubtabs, R.id.reviewFilters,
                R.id.chipGroupExam, R.id.chipGroupLeaderboard}) {
            RadioGroup group = screen.findViewById(id);
            if (group != null) return group;
        }
        throw new AssertionError();
    }
}
