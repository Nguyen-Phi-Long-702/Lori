package com.example.lori.view;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lori.R;
import com.example.lori.data.local.entity.MyWord;

import java.util.Objects;

//Adapter danh sách từ đã lưu: từ, IPA, nghĩa, ví dụ (nếu có), bấm loa để nghe
public class MyWordAdapter extends ListAdapter<MyWord, MyWordAdapter.WordViewHolder> {

    public interface Listener {
        void onSpeak(String word);

        void onDelete(MyWord word);
    }

    private static final DiffUtil.ItemCallback<MyWord> DIFF_CALLBACK = new DiffUtil.ItemCallback<MyWord>() {
        @Override
        public boolean areItemsTheSame(@NonNull MyWord oldItem, @NonNull MyWord newItem) {
            return oldItem.id == newItem.id;
        }

        @Override
        public boolean areContentsTheSame(@NonNull MyWord oldItem, @NonNull MyWord newItem) {
            return Objects.equals(oldItem.word, newItem.word)
                    && Objects.equals(oldItem.ipa, newItem.ipa)
                    && Objects.equals(oldItem.meaning, newItem.meaning)
                    && Objects.equals(oldItem.example, newItem.example)
                    && Objects.equals(oldItem.exampleVi, newItem.exampleVi);
        }
    };

    private final Listener listener;

    public MyWordAdapter(Listener listener) {
        super(DIFF_CALLBACK);
        this.listener = listener;
    }

    @NonNull
    @Override
    public WordViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_my_word, parent, false);
        return new WordViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull WordViewHolder holder, int position) {
        MyWord item = getItem(position);

        holder.tvWord.setText(item.word);
        show(holder.tvIpa, item.ipa);
        holder.tvMeaning.setText(item.meaning);
        show(holder.tvExample, isBlank(item.example) ? null
                : holder.itemView.getContext().getString(R.string.image_example_text_format, item.example));
        show(holder.tvExampleVi, item.exampleVi);
        holder.btnSpeak.setOnClickListener(v -> listener.onSpeak(item.word));
        holder.btnDelete.setOnClickListener(v -> listener.onDelete(item));
    }

    private static boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }

    //Hiện dòng chữ nếu có nội dung, ngược lại ẩn hẳn dòng đó
    private static void show(TextView view, String text) {
        boolean has = !isBlank(text);
        view.setVisibility(has ? View.VISIBLE : View.GONE);
        view.setText(has ? text : null);
    }

    static class WordViewHolder extends RecyclerView.ViewHolder {
        final TextView tvWord;
        final TextView tvIpa;
        final TextView tvMeaning;
        final TextView tvExample;
        final TextView tvExampleVi;
        final ImageButton btnSpeak;
        final ImageButton btnDelete;

        WordViewHolder(@NonNull View itemView) {
            super(itemView);
            tvWord = itemView.findViewById(R.id.tvMyWord);
            tvIpa = itemView.findViewById(R.id.tvMyWordIpa);
            tvMeaning = itemView.findViewById(R.id.tvMyWordMeaning);
            tvExample = itemView.findViewById(R.id.tvMyWordExample);
            tvExampleVi = itemView.findViewById(R.id.tvMyWordExampleVi);
            btnSpeak = itemView.findViewById(R.id.btnMyWordSpeak);
            btnDelete = itemView.findViewById(R.id.btnMyWordDelete);
        }
    }
}
