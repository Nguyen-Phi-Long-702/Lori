package com.example.lori.view;

import com.example.lori.utils.DialogActions;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lori.R;
import com.example.lori.data.local.entity.MyWord;
import com.example.lori.utils.SpeechHelper;
import com.example.lori.viewmodel.MyWordsViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

//Màn "Từ vựng của tôi": danh sách từ đã lưu từ màn Nhận diện ảnh (chỉ xem và nghe, dữ liệu nằm trên máy nên không cần mạng)
public class MyWordsFragment extends Fragment {

    private SpeechHelper speechHelper;
    private AlertDialog reviewDialog;
    private int reviewIndex = -1;
    private boolean revealed;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_my_words, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        MyWordsViewModel viewModel = new ViewModelProvider(this).get(MyWordsViewModel.class);
        speechHelper = SpeechHelper.getInstance(requireContext());

        RecyclerView rvWords = view.findViewById(R.id.rvMyWords);
        TextView tvEmpty = view.findViewById(R.id.tvMyWordsEmpty);

        view.findViewById(R.id.btnBackMyWords)
                .setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        MyWordAdapter adapter = new MyWordAdapter(new MyWordAdapter.Listener() {
            @Override
            public void onSpeak(String word) {
                speak(word);
            }

            @Override
            public void onDelete(MyWord word) {
                confirmDelete(viewModel, word);
            }
        });
        rvWords.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvWords.setAdapter(adapter);

        EditText search = view.findViewById(R.id.etWordSearch);
        TextView count = view.findViewById(R.id.tvWordCount);
        View add = view.findViewById(R.id.btnAddWords);
        add.setOnClickListener(v -> {
            androidx.navigation.NavController nav = Navigation.findNavController(v);
            if (nav.getPreviousBackStackEntry() != null
                    && nav.getPreviousBackStackEntry().getDestination().getId() == R.id.imageLearningFragment) {
                nav.navigateUp();
            } else if (com.example.lori.utils.PremiumManager.isPremium(requireContext())) {
                NavigationActions.open(this, R.id.action_myWordsFragment_to_imageLearningFragment);
            } else {
                PremiumPromptDialog.newInstance(getString(R.string.image_feature_name))
                        .show(getChildFragmentManager(), "premium_prompt");
            }
        });
        if (savedInstanceState != null) {
            reviewIndex = savedInstanceState.getInt("reviewIndex", -1);
            revealed = savedInstanceState.getBoolean("revealed");
        }
        View review = view.findViewById(R.id.btnReviewWords);
        Runnable filter = () -> {
            List<MyWord> words = viewModel.getWords().getValue();
            if (words == null) return;
            List<MyWord> results = SearchText.filter(words, search.getText().toString(),
                    word -> word.word + " " + word.meaning);
            count.setText(getString(R.string.topic_word_count_format, results.size()));
            view.findViewById(R.id.layoutWordTools).setVisibility(words.isEmpty() ? View.GONE : View.VISIBLE);
            view.findViewById(R.id.layoutMyWordsEmpty).setVisibility(results.isEmpty() ? View.VISIBLE : View.GONE);
            if (results.isEmpty()) bindEmptyState(tvEmpty, add, words.isEmpty());
            review.setEnabled(!results.isEmpty());
            review.setOnClickListener(v -> reviewWords(results, 0, false));
            if (reviewDialog == null && reviewIndex >= 0 && reviewIndex < results.size()) {
                reviewWords(results, reviewIndex, revealed);
            }
            adapter.submitList(results);
        };
        TextChanges.listen(search, text -> filter.run());
        viewModel.getWords().observe(getViewLifecycleOwner(), words -> filter.run());
    }

    static void bindEmptyState(TextView message, View add, boolean noSavedWords) {
        message.setCompoundDrawablesRelativeWithIntrinsicBounds(0,
                noSavedWords ? R.drawable.ic_feature_camera : R.drawable.ic_state_search_off, 0, 0);
        if (noSavedWords) {
            message.getCompoundDrawablesRelative()[1].mutate().setTint(message.getContext().getColor(R.color.lori_primary));
        }
        message.setText(noSavedWords ? R.string.my_words_empty : R.string.search_no_match);
        add.setVisibility(noSavedWords ? View.VISIBLE : View.GONE);
    }

    private void reviewWords(List<MyWord> words, int index, boolean showMeaning) {
        MyWord word = words.get(index);
        reviewIndex = index;
        revealed = showMeaning;
        String ipa = word.ipa == null ? "" : word.ipa.trim();
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.my_words_review_title, index + 1, words.size(), word.word))
                .setMessage(ipa)
                .setNeutralButton(R.string.cd_speak, null)
                .setNegativeButton(R.string.settings_dialog_close, null)
                .setPositiveButton(R.string.my_words_reveal, null)
                .show();
        reviewDialog = dialog;
        dialog.setOnDismissListener(ignored -> {
            if (reviewDialog == dialog) {
                reviewIndex = -1;
                reviewDialog = null;
            }
        });
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> speak(word.word));
        android.widget.Button action = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        action.setOnClickListener(v -> {
            revealed = true;
            dialog.setMessage(ipa.isEmpty() ? word.meaning : ipa + "\n\n" + word.meaning);
            if (index + 1 == words.size()) {
                action.setVisibility(View.GONE);
            } else {
                action.setText(R.string.my_words_next);
                action.setOnClickListener(next -> {
                    dialog.dismiss();
                    reviewWords(words, index + 1, false);
                });
            }
        });
        if (showMeaning) action.performClick();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("reviewIndex", reviewIndex);
        state.putBoolean("revealed", revealed);
    }

    @Override
    public void onDestroyView() {
        if (reviewDialog != null) {
            reviewDialog.dismiss();
            reviewDialog = null;
        }
        super.onDestroyView();
    }

    private void confirmDelete(MyWordsViewModel viewModel, MyWord word) {
        DialogActions.markDestructive(new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.my_words_delete_title)
                .setMessage(getString(R.string.my_words_delete_message_format, word.word))
                .setNegativeButton(R.string.my_words_delete_cancel, null)
                .setPositiveButton(R.string.my_words_delete_confirm, (dialog, which) -> viewModel.delete(word))
                .show());
    }

    private void speak(String word) {
        if (!speechHelper.speak(word, "my_word_utt")) {
            Toast.makeText(requireContext(), R.string.tts_not_available, Toast.LENGTH_SHORT).show();
        }
    }
}
