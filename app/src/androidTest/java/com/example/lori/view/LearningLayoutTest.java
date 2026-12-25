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
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.lori.R;
import com.example.lori.data.remote.dto.ExamResultDetailResponse.Item;
import com.example.lori.viewmodel.ExamReviewRow;
import com.google.android.material.card.MaterialCardView;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public class LearningLayoutTest {
    @Test
    public void segmentedTabsAreSelectableInBothThemes() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            verifyTabs(Configuration.UI_MODE_NIGHT_NO);
            verifyTabs(Configuration.UI_MODE_NIGHT_YES);
        });
    }

    @Test
    public void searchHintsAndExamSurfacesWorkInBothThemes() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            for (int mode : new int[]{Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES}) {
                Context context = themedContext(mode);
                FrameLayout parent = new FrameLayout(context);
                LayoutInflater inflater = LayoutInflater.from(context);
                TextView topics = inflater.inflate(R.layout.fragment_topic_list, parent, false)
                        .findViewById(R.id.etTopicSearch);
                TextView words = inflater.inflate(R.layout.fragment_my_words, parent, false)
                        .findViewById(R.id.etWordSearch);
                assertEquals(context.getString(R.string.topic_search), topics.getHint());
                assertEquals(context.getString(R.string.my_words_search), words.getHint());

                MaterialCardView audio = inflater.inflate(R.layout.activity_exam_taking, parent, false)
                        .findViewById(R.id.layoutExamAudio);
                MaterialCardView explanation = inflater.inflate(R.layout.item_exam_review, parent, false)
                        .findViewById(R.id.cardReviewExplanation);
                View rank = inflater.inflate(R.layout.fragment_leaderboard, parent, false)
                        .findViewById(R.id.cardLeaderboardMe);
                assertSurface(audio.findViewById(R.id.tvAudioTitle), audio.getCardBackgroundColor().getDefaultColor(), mode);
                assertSurface(explanation.findViewById(R.id.tvReviewExplanation),
                        explanation.getCardBackgroundColor().getDefaultColor(), mode);
                assertSurface(rank.findViewById(R.id.tvMeSubtitle), rank.getBackgroundTintList().getDefaultColor(), mode);
            }
        });
    }

    @Test
    public void reviewCollapsesPassagesOnFilterAndKeepsExpansionAcrossRebinds() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            List<Item> items = new ArrayList<>();
            for (int i = 0; i < 40; i++) items.add(new Item());
            Item reading = new Item();
            reading.passageText = "Reading passage";
            reading.questionText = "Question";
            reading.correct = true;
            reading.yourAnswer = reading.correctAnswer = "A";
            items.add(reading);
            Item next = new Item();
            next.passageText = reading.passageText;
            items.add(next);

            Context context = themedContext(Configuration.UI_MODE_NIGHT_YES);
            ExamReviewAdapter adapter = new ExamReviewAdapter(url -> {});
            ExamReviewAdapter.ReviewViewHolder holder = adapter.onCreateViewHolder(new FrameLayout(context), 0);
            adapter.setItems(ExamReviewRow.filter(items, ExamReviewRow.Filter.ALL));
            adapter.onBindViewHolder(holder, 40);
            assertEquals(View.GONE, holder.tvPassage.getVisibility());
            holder.passageToggle.performClick();
            assertEquals(View.VISIBLE, holder.tvPassage.getVisibility());
            assertEquals(reading.passageText, holder.tvPassage.getText().toString());
            adapter.onBindViewHolder(holder, 41);
            assertEquals(View.GONE, holder.cardPassage.getVisibility());
            adapter.setPlayingUrl(null);
            adapter.onBindViewHolder(holder, 40);
            assertEquals(View.VISIBLE, holder.tvPassage.getVisibility());

            adapter.setItems(ExamReviewRow.filter(items, ExamReviewRow.Filter.CORRECT));
            assertEquals(1, adapter.getItemCount());
            adapter.onBindViewHolder(holder, 0);
            assertEquals(View.VISIBLE, holder.cardPassage.getVisibility());
            assertEquals(View.GONE, holder.tvPassage.getVisibility());
            assertEquals(context.getString(R.string.exam_review_question_format, 41, reading.questionText),
                    holder.tvQuestion.getText().toString());
            holder.passageToggle.performClick();
            assertEquals(View.VISIBLE, holder.tvPassage.getVisibility());
            holder.passageToggle.performClick();
            assertEquals(View.GONE, holder.tvPassage.getVisibility());
        });
    }

    private void assertSurface(TextView label, int background, int mode) {
        assertTrue(ColorUtils.calculateContrast(label.getCurrentTextColor(), background) >= 4.5);
        if (mode == Configuration.UI_MODE_NIGHT_YES) {
            assertTrue(ColorUtils.calculateLuminance(background) < 0.2);
        }
    }

    private Context themedContext(int mode) {
        Context app = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(app.getResources().getConfiguration());
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | mode;
        return new ContextThemeWrapper(app.createConfigurationContext(config), R.style.Theme_Lori);
    }

    private void verifyTabs(int mode) {
        Context context = themedContext(mode);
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
