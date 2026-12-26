package com.example.lori.view;

import com.example.lori.viewmodel.ExamReviewRow;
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
import com.example.lori.utils.ExamAudioPlayer;
import com.example.lori.viewmodel.ExamResultViewModel;
import com.google.android.material.progressindicator.LinearProgressIndicator;

//Màn Xem lại bài làm: danh sách từng câu với đáp án bạn chọn, đáp án đúng và giải thích
//Dùng chung ExamResultViewModel (gắn với MainActivity) với màn Kết quả nên thường không phải gọi mạng lại
public class ExamReviewFragment extends Fragment {

    private ExamAudioPlayer audioPlayer;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_exam_review, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ExamResultViewModel viewModel = new ViewModelProvider(requireActivity()).get(ExamResultViewModel.class);

        RecyclerView rvReview = view.findViewById(R.id.rvExamReview);
        View layoutError = view.findViewById(R.id.layoutExamReviewError);
        TextView tvError = view.findViewById(R.id.tvExamReviewError);
        LinearProgressIndicator progress = view.findViewById(R.id.progressExamReview);

        //Cùng cách ExamTakingActivity dùng ExamAudioPlayer: bấm lại đúng câu đang phát thì tạm dừng/phát tiếp
        ExamReviewAdapter adapter = new ExamReviewAdapter(audioUrl -> {
            if (audioUrl.equals(audioPlayer.getCurrentUrl())) {
                audioPlayer.togglePlayPause();
            } else {
                audioPlayer.load(audioUrl, 0L, true);
            }
        });
        audioPlayer = new ExamAudioPlayer(requireContext(), new ExamAudioPlayer.Listener() {
            @Override
            public void onBufferingChanged(boolean buffering) {
                adapter.setBufferingUrl(buffering ? audioPlayer.getCurrentUrl() : null);
            }

            @Override
            public void onPlayingChanged(boolean playing) {
                //Đang phát thì nút của câu đó hiện "Tạm dừng", ngược lại về "Nghe lại"
                adapter.setPlayingUrl(playing ? audioPlayer.getCurrentUrl() : null);
            }

            @Override
            public void onProgress(long positionMs, long durationMs) {
                //Màn Xem lại không có thanh tiến trình, chỉ đổi nhãn nút
            }

            @Override
            public void onError() {
                Toast.makeText(requireContext(), R.string.exam_audio_error, Toast.LENGTH_SHORT).show();
            }
        });
        rvReview.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvReview.setAdapter(adapter);

        view.findViewById(R.id.btnBackExamReview).setOnClickListener(v ->
                Navigation.findNavController(v).navigateUp());
        view.findViewById(R.id.btnExamReviewRetry).setOnClickListener(v -> viewModel.retry());

        android.widget.RadioGroup filters = view.findViewById(R.id.reviewFilters);
        Runnable applyFilter = () -> {
            int selected = filters.getCheckedRadioButtonId();
            ExamReviewRow.Filter filter = selected == R.id.reviewCorrect ? ExamReviewRow.Filter.CORRECT
                    : selected == R.id.reviewWrong ? ExamReviewRow.Filter.WRONG
                    : selected == R.id.reviewSkipped ? ExamReviewRow.Filter.SKIPPED : ExamReviewRow.Filter.ALL;
            adapter.setItems(ExamReviewRow.filter(viewModel.getItems().getValue(), filter));
            android.widget.TextView empty = view.findViewById(R.id.tvReviewEmpty);
            empty.setText(selected == R.id.reviewWrong ? R.string.exam_no_wrong
                    : selected == R.id.reviewSkipped ? R.string.exam_no_skipped
                    : selected == R.id.reviewCorrect ? R.string.exam_no_correct : R.string.search_no_match);
            empty.setVisibility(viewModel.getItems().getValue() != null
                    && adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
        };
        filters.setOnCheckedChangeListener((group, id) -> {
            audioPlayer.pause();
            applyFilter.run();
            rvReview.scrollToPosition(0);
        });
        viewModel.getItems().observe(getViewLifecycleOwner(), items -> applyFilter.run());
        viewModel.getLoading().observe(getViewLifecycleOwner(), loading ->
                progress.setVisibility(Boolean.TRUE.equals(loading) ? View.VISIBLE : View.INVISIBLE));
        viewModel.getErrorMessage().observe(getViewLifecycleOwner(), messageRes -> {
            if (messageRes == null) {
                layoutError.setVisibility(View.GONE);
            } else {
                tvError.setText(messageRes);
                layoutError.setVisibility(View.VISIBLE);
            }
        });

        //Từ màn Kết quả sang: cùng id nên ViewModel không gọi mạng lại. Chỉ tải thật khi app bị thu hồi rồi mở lại đúng màn này
        viewModel.load(requireArguments().getString(ExamResultFragment.ARG_RESULT_ID));
    }

    //Rời màn thì dừng tiếng, tránh còn phát khi đã sang màn khác
    @Override
    public void onStop() {
        if (audioPlayer != null) {
            audioPlayer.pause();
        }
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        if (audioPlayer != null) {
            audioPlayer.release();
            audioPlayer = null;
        }
        super.onDestroyView();
    }
}