package com.example.lori.view;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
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

        viewModel.getWords().observe(getViewLifecycleOwner(), words -> {
            adapter.submitList(words);
            tvEmpty.setVisibility(words == null || words.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    //Hỏi xác nhận để không xóa nhầm. Xóa xong danh sách tự cập nhật (LiveData từ Room)
    private void confirmDelete(MyWordsViewModel viewModel, MyWord word) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.my_words_delete_title)
                .setMessage(getString(R.string.my_words_delete_message_format, word.word))
                .setNegativeButton(R.string.my_words_delete_cancel, null)
                .setPositiveButton(R.string.my_words_delete_confirm, (dialog, which) -> viewModel.delete(word))
                .show();
    }

    private void speak(String word) {
        if (!speechHelper.speak(word, "my_word_utt")) {
            Toast.makeText(requireContext(), R.string.tts_not_available, Toast.LENGTH_SHORT).show();
        }
    }
}
