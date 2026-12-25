package com.example.lori.view;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.lori.R;
import com.example.lori.utils.SpeechHelper;
import com.google.android.material.button.MaterialButton;

//Fragment hiển thị thông tin chi tiết của một từ vựng
public class WordDetailFragment extends Fragment {

    private static final int NO_TOPIC = -1;

    private SpeechHelper speechHelper;
    private String word;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_word_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        //Nhận thông tin từ vựng được truyền từ màn hình flashcard hoặc từ điển
        Bundle args = requireArguments();
        word = args.getString("word");
        String pronunciation = args.getString("pronunciation");
        String meaning = args.getString("meaning");
        String topicName = args.getString("topicName");
        int topicId = args.getInt("topicId", NO_TOPIC);

        TextView tvWord = view.findViewById(R.id.tvWordDetail);
        TextView tvPronunciation = view.findViewById(R.id.tvPronunciationDetail);
        TextView tvMeaning = view.findViewById(R.id.tvMeaningDetail);
        TextView tvTopic = view.findViewById(R.id.tvTopicDetail);
        ImageButton btnBack = view.findViewById(R.id.btnBackDetail);
        ImageButton btnSpeak = view.findViewById(R.id.btnSpeakDetail);
        MaterialButton btnStartQuiz = view.findViewById(R.id.btnStartQuiz);

        tvWord.setText(word);
        android.text.SpannableString formatted = new android.text.SpannableString(meaning == null ? "" : meaning);
        java.util.regex.Matcher labels = java.util.regex.Pattern.compile("(?m)^\\d+\\. \\([^)]+\\)").matcher(formatted);
        while (labels.find()) {
            formatted.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                    labels.start(), labels.end(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        tvMeaning.setText(formatted);
        tvTopic.setText(topicId == NO_TOPIC ? topicName
                : getString(R.string.word_detail_topic_label_format, topicName));

        //Chỉ hiển thị phần phát âm khi dữ liệu có giá trị
        if (pronunciation != null && !pronunciation.trim().isEmpty()) {
            tvPronunciation.setVisibility(View.VISIBLE);
            tvPronunciation.setText(pronunciation);
        } else {
            tvPronunciation.setVisibility(View.GONE);
        }

        //Chỉ hiện nút làm bài kiểm tra khi từ này thuộc 1 chủ đề cụ thể
        if (topicId != NO_TOPIC) {
            btnStartQuiz.setVisibility(View.VISIBLE);
            btnStartQuiz.setOnClickListener(v -> {
                Bundle quizArgs = new Bundle();
                quizArgs.putString("quizType", "vocab");
                quizArgs.putInt("itemId", topicId);
                quizArgs.putString("itemTitle", topicName);
                Navigation.findNavController(v)
                        .navigate(R.id.action_wordDetailFragment_to_quizFragment, quizArgs);
            });
        } else {
            btnStartQuiz.setVisibility(View.GONE);
        }

        btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        btnSpeak.setOnClickListener(v -> speak());

        speechHelper = SpeechHelper.getInstance(requireContext());
    }

    //Phát âm từ đang được hiển thị
    private void speak() {
        if (!speechHelper.speak(word, "word_detail_utt")) {
            Toast.makeText(requireContext(), R.string.tts_not_available, Toast.LENGTH_SHORT).show();
        }
    }
}