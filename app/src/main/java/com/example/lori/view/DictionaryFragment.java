package com.example.lori.view;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lori.R;
import com.example.lori.utils.ExpFormatter;
import com.example.lori.data.local.entity.DictionaryDefinition;
import com.example.lori.data.local.entity.DictionarySuggestion;
import com.example.lori.data.local.entity.DictionaryWord;
import com.example.lori.viewmodel.DictionaryViewModel;
import com.example.lori.viewmodel.DictionaryWordDetail;
import android.widget.RadioButton;

import java.util.List;

//Fragment tra cứu từ điển offline
public class DictionaryFragment extends Fragment {
    private static final long SEARCH_DEBOUNCE_MS = 300;

    private DictionaryViewModel viewModel;
    private DictionaryAdapter adapter;
    private EditText etSearch;
    private ImageButton btnClear;
    private TextView tvEmpty;

    private final Handler debounceHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearch;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_dictionary, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(DictionaryViewModel.class);

        TextView banner = view.findViewById(R.id.tvDictionaryCount);
        viewModel.getWordCount().observe(getViewLifecycleOwner(), count ->
                banner.setText(getString(R.string.dictionary_info_banner, ExpFormatter.format(count))));
        etSearch = view.findViewById(R.id.etDictionarySearch);
        btnClear = view.findViewById(R.id.btnDictionaryClear);
        tvEmpty = view.findViewById(R.id.tvDictionaryEmpty);
        RecyclerView rvResults = view.findViewById(R.id.rvDictionaryResults);

        rvResults.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvResults.addItemDecoration(new DividerItemDecoration(requireContext(), DividerItemDecoration.VERTICAL));
        adapter = new DictionaryAdapter(this::onWordSelected);
        rvResults.setAdapter(adapter);

        btnClear.setOnClickListener(v -> etSearch.setText(""));

        view.findViewById(R.id.btnDictionarySample).setOnClickListener(v ->
                etSearch.setText(R.string.dictionary_sample));

        viewModel.getSearchResults().observe(getViewLifecycleOwner(), this::onSearchResultsChanged);
        viewModel.getWordDetail().observe(getViewLifecycleOwner(), this::onWordDetailLoaded);

        //Chuyển sang màn dịch thuật khi người dùng bấm subtab tương ứng
        RadioButton chipSubtabTranslate = view.findViewById(R.id.chipSubtabTranslate);
        chipSubtabTranslate.setOnClickListener(v -> {
            requireContext().getSystemService(android.view.inputmethod.InputMethodManager.class)
                    .hideSoftInputFromWindow(etSearch.getWindowToken(), 0);
            etSearch.clearFocus();
            NavigationActions.open(this, R.id.action_dictionaryFragment_to_translateFragment);
        });
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        String query = etSearch.getText().toString();
        btnClear.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
        viewModel.search(query);
        TextChanges.listen(etSearch, this::scheduleSearch);
    }

    //Trì hoãn tìm kiếm 300ms sau lần gõ cuối cùng, tránh query liên tục theo từng ký tự
    private void scheduleSearch(String query) {
        btnClear.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
        if (pendingSearch != null) {
            debounceHandler.removeCallbacks(pendingSearch);
        }
        if (query.trim().isEmpty()) {
            viewModel.search("");
            return;
        }
        viewModel.clearPendingResults();
        pendingSearch = () -> viewModel.search(query);
        debounceHandler.postDelayed(pendingSearch, SEARCH_DEBOUNCE_MS);
    }

    //Cập nhật danh sách kết quả và thông báo "không tìm thấy" khi cần
    private void onSearchResultsChanged(List<DictionarySuggestion> results) {
        adapter.setResults(results);
        String currentQuery = etSearch.getText().toString().trim();
        boolean recent = currentQuery.isEmpty() && results != null && !results.isEmpty();
        requireView().findViewById(R.id.tvRecentWords).setVisibility(recent ? View.VISIBLE : View.GONE);
        requireView().findViewById(R.id.btnDictionarySample).setVisibility(
                currentQuery.isEmpty() && !recent ? View.VISIBLE : View.GONE);
        boolean showEmpty = !currentQuery.isEmpty() && results != null && results.isEmpty();
        tvEmpty.setVisibility(showEmpty ? View.VISIBLE : View.GONE);
        if (showEmpty) {
            tvEmpty.setText(getString(R.string.dictionary_empty_result_format, currentQuery));
        }
    }

    //Yêu cầu viewmodel tải chi tiết đầy đủ của từ được chọn
    private void onWordSelected(DictionaryWord word) {
        viewModel.loadWordDetail(word);
    }

    //Khi chi tiết từ đã sẵn sàng, ghép thành 1 chuỗi và mở màn Chi tiết từ dùng chung
    private void onWordDetailLoaded(DictionaryWordDetail detail) {
        if (detail == null) return;

        Bundle args = new Bundle();
        args.putString("word", detail.word);
        args.putString("pronunciation", detail.ipa);
        args.putString("meaning", buildMeaningText(detail));
        args.putString("topicName", getString(R.string.dictionary_detail_source_label));
        NavigationActions.open(this, R.id.action_dictionaryFragment_to_wordDetailFragment, args);
        //Đánh dấu đã xử lý xong để tránh mở lại màn chi tiết khi LiveData phát lại giá trị cũ (ví dụ sau khi xoay màn hình)
        viewModel.consumeWordDetail();
    }

    private String partOfSpeech(String pos) {
        if (pos == null) return getString(R.string.dictionary_other);
        return switch (pos) {
            case "X" -> getString(R.string.dictionary_abbreviation);
            case "Z" -> getString(R.string.dictionary_affix);
            case "O" -> getString(R.string.dictionary_interjection);
            case "S" -> getString(R.string.dictionary_phrase);
            case "M" -> getString(R.string.dictionary_numeral);
            case "N" -> getString(R.string.dictionary_noun);
            case "V" -> getString(R.string.dictionary_verb);
            case "A" -> getString(R.string.dictionary_adjective);
            case "D" -> getString(R.string.dictionary_adverb);
            case "E" -> getString(R.string.dictionary_preposition);
            case "P" -> getString(R.string.dictionary_pronoun);
            case "C" -> getString(R.string.dictionary_conjunction);
            default -> getString(R.string.dictionary_other);
        };
    }

    //Ghép toàn bộ định nghĩa, ví dụ, đồng nghĩa, trái nghĩa thành 1 chuỗi nhiều dòng để hiển thị trong ô nghĩa của WordDetailFragment (màn này chỉ có 1 TextView nghĩa)
    private String buildMeaningText(DictionaryWordDetail detail) {
        List<DictionaryDefinition> definitions = detail.definitions;
        if (definitions == null || definitions.isEmpty()) {
            return getString(R.string.dictionary_no_definition);
        }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < definitions.size(); i++) {
            DictionaryDefinition def = definitions.get(i);
            if (i > 0) sb.append("\n\n");
            sb.append(getString(R.string.dictionary_definition_line_format, i + 1, partOfSpeech(def.pos), def.definition));
            if (def.example != null && !def.example.trim().isEmpty()) {
                sb.append("\n").append(getString(R.string.dictionary_example_line_format, def.example));
            }
        }

        if (detail.synonyms != null && !detail.synonyms.isEmpty()) {
            sb.append("\n\n").append(getString(R.string.dictionary_synonyms_label, TextUtils.join(", ", detail.synonyms)));
        }
        if (detail.antonyms != null && !detail.antonyms.isEmpty()) {
            sb.append("\n\n").append(getString(R.string.dictionary_antonyms_label, TextUtils.join(", ", detail.antonyms)));
        }
        return sb.toString();
    }

    @Override
    public void onDestroyView() {
        debounceHandler.removeCallbacksAndMessages(null);
        pendingSearch = null;
        super.onDestroyView();
    }

    @Override
    public void onResume() {
        super.onResume();
        RadioButton chipSubtabDictionary = requireView().findViewById(R.id.chipSubtabDictionary);
        chipSubtabDictionary.setChecked(true);
    }
}