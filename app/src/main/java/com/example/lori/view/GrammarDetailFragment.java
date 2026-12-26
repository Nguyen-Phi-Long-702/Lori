package com.example.lori.view;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.style.BulletSpan;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;
import android.content.res.TypedArray;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.text.HtmlCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.example.lori.R;
import com.example.lori.data.local.entity.GrammarExample;
import com.example.lori.data.local.entity.GrammarLesson;
import com.example.lori.data.local.entity.UserProgressLocal;
import com.example.lori.viewmodel.GrammarViewModel;
import com.google.android.material.button.MaterialButton;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

//Fragment hiển thị nội dung chi tiết một bài học ngữ pháp
public class GrammarDetailFragment extends Fragment {
    private static final Pattern TABLE = Pattern.compile("<table\\b[^>]*>(.*?)</table>", Pattern.DOTALL);
    private static final Pattern ROW = Pattern.compile("<tr>(.*?)</tr>", Pattern.DOTALL);
    private static final Pattern CELL = Pattern.compile("<t([hd])>(.*?)</t\\1>", Pattern.DOTALL);

    private GrammarViewModel viewModel;
    private LinearLayout lessonBody;
    private TextView tvEyebrow;
    private TextView tvLessonTitle;
    private LinearLayout llExamples;
    private LinearLayout llAfterContent;
    private MaterialButton btnComplete;
    private MaterialButton btnStartQuiz;
    private int lessonId;
    private String lessonTitle;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_grammar_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        lessonId = requireArguments().getInt("lessonId");

        ImageButton btnBack = view.findViewById(R.id.btnBackGrammarDetail);
        tvEyebrow = view.findViewById(R.id.tvGrammarEyebrow);
        tvLessonTitle = view.findViewById(R.id.tvGrammarLessonTitle);
        lessonBody = view.findViewById(R.id.grammarLessonBody);
        llExamples = view.findViewById(R.id.llGrammarExamples);
        llAfterContent = view.findViewById(R.id.llGrammarAfterContent);
        btnComplete = view.findViewById(R.id.btnGrammarComplete);
        btnStartQuiz = view.findViewById(R.id.btnGrammarStartQuiz);

        btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        btnStartQuiz.setOnClickListener(v -> {
            Bundle quizArgs = new Bundle();
            quizArgs.putString("quizType", "grammar");
            quizArgs.putInt("itemId", lessonId);
            quizArgs.putString("itemTitle", lessonTitle);
            NavigationActions.open(this, R.id.action_grammarDetailFragment_to_quizFragment, quizArgs);
        });
        viewModel = new ViewModelProvider(this).get(GrammarViewModel.class);
        viewModel.loadLesson(lessonId);
        viewModel.getLesson().observe(getViewLifecycleOwner(), this::onLessonLoaded);
        viewModel.getExamples().observe(getViewLifecycleOwner(), this::onExamplesLoaded);
        viewModel.getProgress().observe(getViewLifecycleOwner(), this::onProgressChanged);

        btnComplete.setOnClickListener(v -> {
            viewModel.markLessonCompleted();
            Toast.makeText(requireContext(), R.string.grammar_completed_label, Toast.LENGTH_SHORT).show();
            Navigation.findNavController(v).navigateUp();
        });
    }

    private void onLessonLoaded(GrammarLesson lesson) {
        if (lesson == null) return;
        lessonTitle = lesson.titleVi;
        tvEyebrow.setText(getString(R.string.grammar_lesson_eyebrow_format, levelLabel(lesson.level), lesson.orderIndex));
        tvLessonTitle.setText(lesson.titleVi);

        lessonBody.removeAllViews();
        Matcher tables = TABLE.matcher(lesson.contentHtml);
        int start = 0;
        while (tables.find()) {
            addText(lesson.contentHtml.substring(start, tables.start()));
            addTable(tables.group(1));
            start = tables.end();
        }
        addText(lesson.contentHtml.substring(start));
        llAfterContent.setVisibility(View.VISIBLE);
    }

    private void addText(String html) {
        if (html.trim().isEmpty()) return;
        SpannableStringBuilder text = new SpannableStringBuilder(
                HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT));
        int gap = Math.round(8 * getResources().getDisplayMetrics().density);
        for (BulletSpan bullet : text.getSpans(0, text.length(), BulletSpan.class)) {
            text.setSpan(new BulletSpan(gap), text.getSpanStart(bullet), text.getSpanEnd(bullet),
                    text.getSpanFlags(bullet));
            text.removeSpan(bullet);
        }
        TextView body = new TextView(requireContext());
        body.setTextSize(15);
        body.setTextColor(resolveThemeColor(com.google.android.material.R.attr.colorOnSurface));
        body.setLineSpacing(0, 1.2f);
        body.setText(text);
        lessonBody.addView(body);
    }

    private void addTable(String html) {
        HorizontalScrollView scroll = new HorizontalScrollView(requireContext());
        scroll.setFillViewport(true);
        TableLayout table = new TableLayout(requireContext());
        table.setStretchAllColumns(true);
        int padding = Math.round(8 * getResources().getDisplayMetrics().density);
        int background = resolveThemeColor(com.google.android.material.R.attr.colorSurfaceVariant);
        int foreground = resolveThemeColor(com.google.android.material.R.attr.colorOnSurface);
        Matcher rows = ROW.matcher(html);
        while (rows.find()) {
            TableRow row = new TableRow(requireContext());
            Matcher cells = CELL.matcher(rows.group(1));
            while (cells.find()) {
                TextView cell = new TextView(requireContext());
                cell.setText(HtmlCompat.fromHtml(cells.group(2), HtmlCompat.FROM_HTML_MODE_COMPACT));
                cell.setTextColor(foreground);
                cell.setTextSize(14);
                cell.setGravity(Gravity.CENTER);
                cell.setPadding(padding, padding, padding, padding);
                if ("h".equals(cells.group(1))) {
                    cell.setTypeface(null, Typeface.BOLD);
                }
                row.addView(cell);
            }
            if (table.getChildCount() % 2 == 0) row.setBackgroundColor(background);
            table.addView(row);
        }
        scroll.addView(table);
        lessonBody.addView(scroll);
    }

    private int resolveThemeColor(int attrResId) {
        TypedArray typedArray = requireContext().obtainStyledAttributes(new int[]{attrResId});
        int color = typedArray.getColor(0, 0xFF000000);
        typedArray.recycle();
        return color;
    }

    //Chuyển màu dạng số nguyên sang chuỗi mã hex
    private void onExamplesLoaded(List<GrammarExample> examples) {
        llExamples.removeAllViews();
        if (examples == null) return;
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (GrammarExample example : examples) {
            View exampleView = inflater.inflate(R.layout.item_grammar_example, llExamples, false);
            TextView tvSentenceEn = exampleView.findViewById(R.id.tvExampleSentenceEn);
            TextView tvSentenceVi = exampleView.findViewById(R.id.tvExampleSentenceVi);
            TextView tvWrongLabel = exampleView.findViewById(R.id.tvExampleWrongLabel);
            TextView tvExplanation = exampleView.findViewById(R.id.tvExampleExplanation);

            tvSentenceEn.setText(example.sentenceEn);
            if (!example.isCorrect) {
                int error = resolveThemeColor(androidx.appcompat.R.attr.colorError);
                tvSentenceEn.setTextColor(error);
                tvWrongLabel.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_action_close, 0, 0, 0);
                tvWrongLabel.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(error));
            }
            tvSentenceVi.setText(example.sentenceVi);

            tvWrongLabel.setVisibility(example.isCorrect ? View.GONE : View.VISIBLE);
            if (example.explanation != null && !example.explanation.isEmpty()) {
                tvExplanation.setVisibility(View.VISIBLE);
                tvExplanation.setText(example.explanation);
                tvExplanation.setTextColor(resolveThemeColor(example.isCorrect
                        ? com.google.android.material.R.attr.colorOnSurfaceVariant
                        : androidx.appcompat.R.attr.colorError));
            } else {
                tvExplanation.setVisibility(View.GONE);
            }
            llExamples.addView(exampleView);
        }
    }

    //Cập nhật trạng thái nút hoàn thành dựa theo tiến độ đã lưu
    private void onProgressChanged(UserProgressLocal progress) {
        boolean done = progress != null && UserProgressLocal.STATUS_COMPLETED.equals(progress.status);
        btnComplete.setEnabled(!done);
        btnComplete.setText(done ? R.string.grammar_completed_label : R.string.grammar_complete_button);
    }

    private String levelLabel(String level) {
        if ("beginner".equals(level)) return getString(R.string.grammar_level_beginner);
        if ("intermediate".equals(level)) return getString(R.string.grammar_level_intermediate);
        if ("advanced".equals(level)) return getString(R.string.grammar_level_advanced);
        return level;
    }
}