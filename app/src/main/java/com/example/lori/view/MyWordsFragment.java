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
        add.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());
        View review = view.findViewById(R.id.btnReviewWords);
        Runnable filter = () -> {
            List<MyWord> words = viewModel.getWords().getValue();
            if (words == null) return;
            List<MyWord> results = SearchText.filter(words, search.getText().toString(),
                    word -> word.word + " " + word.meaning);
            count.setText(getString(R.string.topic_word_count_format, words.size()));
            view.findViewById(R.id.layoutWordTools).setVisibility(words.isEmpty() ? View.GONE : View.VISIBLE);
            view.findViewById(R.id.layoutMyWordsEmpty).setVisibility(results.isEmpty() ? View.VISIBLE : View.GONE);
            tvEmpty.setText(words.isEmpty() ? R.string.my_words_empty : R.string.search_no_match);
            add.setVisibility(words.isEmpty() ? View.VISIBLE : View.GONE);
            review.setEnabled(!results.isEmpty());
            review.setOnClickListener(v -> reviewWords(results, 0));
            adapter.submitList(results);
        };
        TextChanges.listen(search, text -> filter.run());
        viewModel.getWords().observe(getViewLifecycleOwner(), words -> filter.run());
    }

    //Hỏi xác nhận để không xóa nhầm. Xóa xong danh sách tự cập nhật (LiveData từ Room)
    private void reviewWords(List<MyWord> words, int index) {
        MyWord word = words.get(index);
        boolean last = index + 1 == words.size();
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(word.word)
                .setMessage(word.ipa == null ? "" : word.ipa)
                .setNegativeButton(R.string.settings_dialog_close, null)
                .setPositiveButton(R.string.my_words_reveal, null)
                .show();
        android.widget.Button action = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        action.setOnClickListener(v -> {
            dialog.setMessage(word.meaning);
            if (last) {
                action.setVisibility(View.GONE);
            } else {
                action.setText(R.string.my_words_next);
                action.setOnClickListener(next -> {
                    dialog.dismiss();
                    reviewWords(words, index + 1);
                });
            }
        });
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
