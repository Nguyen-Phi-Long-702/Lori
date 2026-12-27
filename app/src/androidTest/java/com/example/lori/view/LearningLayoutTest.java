package com.example.lori.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.lori.R;
import com.example.lori.data.local.entity.GrammarLesson;
import com.example.lori.data.local.entity.Topic;
import com.example.lori.data.remote.dto.ExamResultDetailResponse.Item;
import com.example.lori.viewmodel.ChatItem;
import com.example.lori.viewmodel.ExamReviewRow;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputLayout;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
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

    @Test
    public void levelAndRewardLabelsAreReadableInBothThemes() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            for (int mode : new int[]{Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES}) {
                Context context = themedContext(mode);
                FrameLayout parent = new FrameLayout(context);
                LayoutInflater inflater = LayoutInflater.from(context);
                View home = inflater.inflate(R.layout.fragment_home, parent, false);
                View quiz = inflater.inflate(R.layout.fragment_quiz, parent, false);
                View exam = inflater.inflate(R.layout.fragment_exam_result, parent, false);
                for (TextView badge : new TextView[]{home.findViewById(R.id.tvLevelBadge), home.findViewById(R.id.tvExpGain),
                        quiz.findViewById(R.id.tvQuizEarned), exam.findViewById(R.id.tvExamEarned)}) {
                    GradientDrawable background = (GradientDrawable) badge.getBackground();
                    assertSurface(badge, background.getColor().getDefaultColor(), mode);
                }
            }
        });
    }

    @Test
    public void onlyTodayHasAnOutlineInTheStudyGrid() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            for (int mode : new int[]{Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES}) {
                Context context = themedContext(mode);
                View day = LayoutInflater.from(context).inflate(R.layout.item_streak_day, new FrameLayout(context), false);
                Drawable background = day.getBackground();
                int size = Math.round(36 * context.getResources().getDisplayMetrics().density);
                Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bitmap);
                background.setBounds(0, 0, size, size);
                for (boolean studied : new boolean[]{false, true}) {
                    day.setSelected(studied);
                    day.setActivated(false);
                    background.draw(canvas);
                    int fill = bitmap.getPixel(size / 2, size / 2);
                    assertEquals(fill, bitmap.getPixel(0, size / 2));
                    day.setActivated(true);
                    background.draw(canvas);
                    assertTrue(fill != bitmap.getPixel(0, size / 2));
                }
            }
        });
    }

    @Test
    public void missingProfileUsesIconUntilNameIsAvailable() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            AvatarView avatar = new AvatarView(themedContext(Configuration.UI_MODE_NIGHT_NO));
            ImageView photo = avatar.findViewById(R.id.ivAvatarPhoto);
            TextView initial = avatar.findViewById(R.id.tvAvatarInitial);
            avatar.bind(null, null);
            assertEquals(0, initial.length());
            assertEquals(View.VISIBLE, photo.getVisibility());
            assertNotNull(photo.getDrawable());
            avatar.bind("Linh", null);
            assertEquals(View.INVISIBLE, photo.getVisibility());
            assertEquals("L", initial.getText().toString());
        });
    }

    @Test
    public void missingNameKeepsAnIconWhilePhotoIsUnavailable() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            AvatarView avatar = new AvatarView(themedContext(Configuration.UI_MODE_NIGHT_YES));
            avatar.bind(" ", "file:///missing-avatar.jpg");
            ImageView photo = avatar.findViewById(R.id.ivAvatarPhoto);
            assertEquals(View.VISIBLE, photo.getVisibility());
            assertNotNull(photo.getDrawable());
            avatar.bind("Minh", null);
            assertEquals(View.INVISIBLE, photo.getVisibility());
        });
    }

    @Test
    public void grammarRowsKeepTheirStatusIconWhenReused() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            GrammarLesson lesson = new GrammarLesson();
            lesson.id = 1;
            lesson.titleVi = "Thì hiện tại đơn";
            lesson.level = "beginner";
            GrammarAdapter adapter = new GrammarAdapter(null);
            adapter.setLessons(Collections.singletonList(lesson));
            for (int mode : new int[]{Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES}) {
                Context context = themedContext(mode);
                GrammarAdapter.GrammarViewHolder holder = adapter.onCreateViewHolder(new FrameLayout(context), 0);
                for (boolean done : new boolean[]{false, true, false}) {
                    adapter.setCompletedLessonIds(done ? Collections.singleton(lesson.id) : Collections.emptySet());
                    adapter.onBindViewHolder(holder, 0);
                    int icon = done ? R.drawable.ic_action_check : R.drawable.ic_action_minus;
                    assertIcon(context, icon, holder.tvLessonStatus.getCompoundDrawablesRelative()[0]);
                    assertEquals(context.getString(done ? R.string.grammar_progress_done : R.string.grammar_progress_not_done),
                            holder.tvLessonStatusLabel.getText().toString());
                }
            }
        });
    }

    @Test
    public void emptyWordListAndEmptySearchShowDifferentIcons() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            for (int mode : new int[]{Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES}) {
                Context context = themedContext(mode);
                View screen = LayoutInflater.from(context).inflate(R.layout.fragment_my_words, new FrameLayout(context), false);
                TextView message = screen.findViewById(R.id.tvMyWordsEmpty);
                View add = screen.findViewById(R.id.btnAddWords);
                for (boolean empty : new boolean[]{true, false, true}) {
                    MyWordsFragment.bindEmptyState(message, add, empty);
                    int icon = empty ? R.drawable.ic_feature_camera : R.drawable.ic_state_search_off;
                    assertIcon(context, icon, message.getCompoundDrawablesRelative()[1]);
                    assertEquals(context.getString(empty ? R.string.my_words_empty : R.string.search_no_match),
                            message.getText().toString());
                    assertEquals(empty ? View.VISIBLE : View.GONE, add.getVisibility());
                }
            }
        });
    }

    private void assertIcon(Context context, int expectedId, Drawable actual) {
        assertNotNull(actual);
        Drawable expected = context.getDrawable(expectedId);
        assertEquals(expected.getIntrinsicWidth(), actual.getBounds().width());
        assertEquals(expected.getIntrinsicHeight(), actual.getBounds().height());
        expected.setBounds(actual.getBounds());
        if (expectedId == R.drawable.ic_feature_camera) {
            expected.mutate().setTint(context.getColor(R.color.lori_primary));
        } else {
            expected.mutate().setTint(Color.BLACK);
            actual.mutate().setTint(Color.BLACK);
        }
        assertTrue(renderIcon(expected).sameAs(renderIcon(actual)));
    }

    private Bitmap renderIcon(Drawable icon) {
        Bitmap bitmap = Bitmap.createBitmap(icon.getBounds().width(), icon.getBounds().height(), Bitmap.Config.ARGB_8888);
        icon.draw(new Canvas(bitmap));
        return bitmap;
    }

    @Test
    public void premiumExamLogosHaveTransparentCorners() {
        Context context = ApplicationProvider.getApplicationContext();
        for (int logo : new int[]{R.drawable.ic_toeic, R.drawable.ic_ielts}) {
            Bitmap image = BitmapFactory.decodeResource(context.getResources(), logo);
            assertTrue(image.hasAlpha());
            for (int x : new int[]{0, image.getWidth() - 1}) {
                for (int y : new int[]{0, image.getHeight() - 1}) {
                    assertEquals(0, Color.alpha(image.getPixel(x, y)));
                }
            }
        }
    }

    @Test
    public void topicCompletionDoesNotChangeCardHeight() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = themedContext(Configuration.UI_MODE_NIGHT_YES);
            Topic topic = new Topic();
            topic.id = 6;
            topic.nameVi = "Hobbies";
            TopicAdapter adapter = new TopicAdapter(null);
            adapter.setTopics(Collections.singletonList(topic));
            TopicAdapter.TopicViewHolder holder = adapter.onCreateViewHolder(new FrameLayout(context), 0);
            int width = View.MeasureSpec.makeMeasureSpec(Math.round(160 * context.getResources()
                    .getDisplayMetrics().density), View.MeasureSpec.EXACTLY);
            adapter.onBindViewHolder(holder, 0);
            assertEquals(View.GONE, holder.ivTopicStatus.getVisibility());
            holder.itemView.measure(width, 0);
            int height = holder.itemView.getMeasuredHeight();
            adapter.setCompletedTopicIds(Collections.singleton(topic.id));
            adapter.onBindViewHolder(holder, 0);
            assertEquals(View.VISIBLE, holder.ivTopicStatus.getVisibility());
            holder.itemView.measure(width, 0);
            assertEquals(height, holder.itemView.getMeasuredHeight());
        });
    }

    @Test
    public void translationSampleCanBeClearedWithoutFocus() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = themedContext(Configuration.UI_MODE_NIGHT_NO);
            View screen = LayoutInflater.from(context).inflate(R.layout.fragment_translate, new FrameLayout(context), false);
            TextInputLayout layout = screen.findViewById(R.id.layoutTranslateInput);
            EditText input = screen.findViewById(R.id.etTranslateInput);
            TextView sample = screen.findViewById(R.id.btnSample);
            TextChanges.suggest(input, sample);
            TextChanges.bindClearIcon(input, layout);
            assertFalse(layout.isEndIconVisible());
            sample.performClick();
            assertFalse(input.hasFocus());
            assertTrue(layout.isEndIconVisible());
            layout.findViewById(com.google.android.material.R.id.text_input_end_icon).performClick();
            assertEquals(0, input.length());
            assertFalse(layout.isEndIconVisible());
            assertEquals(View.VISIBLE, sample.getVisibility());
        });
    }

    @Test
    public void onboardingTextRemainsReadableOnShortScreens() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = themedContext(Configuration.UI_MODE_NIGHT_NO);
            View slide = LayoutInflater.from(context).inflate(
                    R.layout.item_onboarding_slide, new FrameLayout(context), false);
            TextView title = slide.findViewById(R.id.tvSlideTitle);
            TextView description = slide.findViewById(R.id.tvSlideDesc);
            title.setText(R.string.onboarding_title_4);
            description.setText(R.string.onboarding_desc_4);

            float density = context.getResources().getDisplayMetrics().density;
            int width = Math.round(600 * density);
            int height = Math.round(160 * density);
            slide.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            slide.layout(0, 0, width, height);

            assertTrue(title.getHeight() >= title.getLayout().getHeight());
            assertTrue(description.getHeight() >= description.getLayout().getHeight());
            assertTrue(description.getBottom() <= height || slide.canScrollVertically(1));
        });
    }

    @Test
    public void usefulPhrasesRequireCompleteExamples() {
        assertFalse(AiConversationFeedbackFragment.isCompletePhrase("I study [subject] at [university name]."));
        assertFalse(AiConversationFeedbackFragment.isCompletePhrase("I’m currently working as a/an [job title]."));
        assertFalse(AiConversationFeedbackFragment.isCompletePhrase("[year]"));
        assertFalse(AiConversationFeedbackFragment.isCompletePhrase(null));
        assertTrue(AiConversationFeedbackFragment.isCompletePhrase("I study English."));
    }

    @Test
    public void greetingsAndRepliesOfferTextActions() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = themedContext(Configuration.UI_MODE_NIGHT_NO);
            AiChatAdapter adapter = new AiChatAdapter(context);
            adapter.submitList(Arrays.asList(new ChatItem(1, ChatItem.TYPE_GREETING, "Hello", false),
                    new ChatItem(2, ChatItem.TYPE_BOT, "Hello", false)));
            AiChatAdapter.BotViewHolder holder = (AiChatAdapter.BotViewHolder) adapter.onCreateViewHolder(
                    new FrameLayout(context), adapter.getItemViewType(0));
            adapter.onBindViewHolder(holder, 0);
            assertEquals(View.VISIBLE, holder.itemView.findViewById(R.id.chatTextActions).getVisibility());
            adapter.onBindViewHolder(holder, 1);
            assertEquals(View.VISIBLE, holder.itemView.findViewById(R.id.chatTextActions).getVisibility());
            MaterialButton copy = holder.itemView.findViewById(R.id.btnCopyText);
            assertNotNull(copy.getIcon());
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
