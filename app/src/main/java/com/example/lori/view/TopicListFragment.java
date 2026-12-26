package com.example.lori.view;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lori.R;
import com.example.lori.data.local.entity.Topic;
import com.example.lori.viewmodel.TopicListViewModel;
import android.widget.RadioButton;

//Fragment hiển thị danh sách các chủ đề học tập
public class TopicListFragment extends Fragment {

    private TopicListViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_topic_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(TopicListViewModel.class);

        RecyclerView rvTopics = view.findViewById(R.id.rvTopics);
        GridLayoutManager grid = new GridLayoutManager(requireContext(), 2);
        grid.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                int count = grid.getItemCount();
                return count > 1 && count % 2 == 1 && position == count - 1 ? 2 : 1;
            }
        });
        rvTopics.setLayoutManager(grid);

        TopicAdapter adapter = new TopicAdapter(topic -> openFlashcard(view, topic));
        rvTopics.setAdapter(adapter);

        //Quan sát danh sách chủ đề và cập nhật adapter khi dữ liệu thay đổi
        android.widget.EditText search = view.findViewById(R.id.etTopicSearch);
        Runnable filter = () -> {
            adapter.setTopics(SearchText.filter(viewModel.getTopics().getValue(),
                    search.getText().toString(), topic -> topic.nameVi + " " + topic.name));
            view.findViewById(R.id.tvNoTopics).setVisibility(
                    adapter.getItemCount() == 0 && search.length() > 0 ? View.VISIBLE : View.GONE);
        };
        TextChanges.listen(search, text -> filter.run());
        viewModel.getTopics().observe(getViewLifecycleOwner(), topics -> filter.run());
        viewModel.getCompletedTopicIds().observe(getViewLifecycleOwner(), adapter::setCompletedTopicIds);

        RadioButton chipSubtabGrammar = view.findViewById(R.id.chipSubtabGrammar);
        //Chuyển sang màn hình ngữ pháp khi người dùng bấm subtab tương ứng
        chipSubtabGrammar.setOnClickListener(v ->
                NavigationActions.open(this, R.id.action_topicListFragment_to_grammarListFragment));
    }

    @Override
    public void onResume() {
        super.onResume();
        RadioButton chipSubtabVocab = requireView().findViewById(R.id.chipSubtabVocab);
        chipSubtabVocab.setChecked(true);
    }

    //Chuyển sang màn hình flashcard của chủ đề được chọn
    private void openFlashcard(View view, Topic topic) {
        Bundle args = new Bundle();
        args.putInt("topicId", topic.id);
        args.putString("topicName", topic.nameVi);
        NavigationActions.open(this, R.id.action_topicListFragment_to_flashcardFragment, args);
    }
}