package com.example.lori.view;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lori.R;
import com.example.lori.data.local.entity.TopicWord;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.IntPredicate;

//Adapter quản lý các flashcard hiển thị trong viewpager2
public class FlashcardPagerAdapter extends RecyclerView.Adapter<FlashcardPagerAdapter.CardViewHolder> {

    //Callback để fragment xử lý việc phát âm từ vựng
    public interface OnSpeakClickListener {
        void onSpeak(String word);
    }

    private List<TopicWord> words = new ArrayList<>();
    private final OnSpeakClickListener speakClickListener;
    private final IntPredicate isFlipped;
    private final BiConsumer<Integer, Boolean> onFlip;

    public FlashcardPagerAdapter(OnSpeakClickListener speakClickListener, IntPredicate isFlipped,
                                 BiConsumer<Integer, Boolean> onFlip) {
        this.speakClickListener = speakClickListener;
        this.isFlipped = isFlipped;
        this.onFlip = onFlip;
    }

    //Cập nhật danh sách từ vựng và yêu cầu recyclerview vẽ lại các item
    public void setWords(List<TopicWord> newWords) {
        this.words = newWords != null ? newWords : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CardViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_flashcard, parent, false);
        return new CardViewHolder(view, speakClickListener, onFlip);
    }

    @Override
    public void onBindViewHolder(@NonNull CardViewHolder holder, int position) {
        TopicWord word = words.get(position);
        holder.bind(word, isFlipped.test(word.id));
    }

    @Override
    public int getItemCount() {
        return words.size();
    }

    //viewholder quản lý giao diện và trạng thái của từng flashcard
    static class CardViewHolder extends RecyclerView.ViewHolder {

        private final MaterialCardView cardFront;
        private final MaterialCardView cardBack;
        private final TextView tvWordFront;
        private final TextView tvPronunciationFront;
        private final TextView tvPronunciationBack;
        private final TextView tvMeaningBack;
        private final TextView tvWordBack;
        private final ImageButton btnSpeakFront;
        private int wordId;

        CardViewHolder(@NonNull View itemView, OnSpeakClickListener speakClickListener,
                       BiConsumer<Integer, Boolean> onFlip) {
            super(itemView);
            cardFront = itemView.findViewById(R.id.cardFront);
            cardBack = itemView.findViewById(R.id.cardBack);
            tvWordFront = itemView.findViewById(R.id.tvWordFront);
            tvPronunciationBack = itemView.findViewById(R.id.tvPronunciationBack);
            tvPronunciationFront = itemView.findViewById(R.id.tvPronunciationFront);
            tvMeaningBack = itemView.findViewById(R.id.tvMeaningBack);
            tvWordBack = itemView.findViewById(R.id.tvWordBack);
            btnSpeakFront = itemView.findViewById(R.id.btnSpeakFront);

            //Tăng khoảng cách camera để hiệu ứng lật 3D không bị méo
            float distance = 8000 * itemView.getResources().getDisplayMetrics().density;
            cardFront.setCameraDistance(distance);
            cardBack.setCameraDistance(distance);

            View.OnClickListener flipListener = v -> {
                boolean showBack = cardFront.getVisibility() == View.VISIBLE;
                onFlip.accept(wordId, showBack);
                flip(showBack);
            };
            cardFront.setOnClickListener(flipListener);
            cardBack.setOnClickListener(flipListener);
            ((View) tvWordFront.getParent()).setOnClickListener(flipListener);
            ((View) tvWordBack.getParent()).setOnClickListener(flipListener);

            //Chuyển yêu cầu phát âm về fragment thông qua callback
            itemView.findViewById(R.id.btnSpeakBack).setOnClickListener(v -> btnSpeakFront.performClick());
            btnSpeakFront.setOnClickListener(v -> {
                if (speakClickListener != null && tvWordFront.getText() != null) {
                    speakClickListener.onSpeak(tvWordFront.getText().toString());
                }
            });
        }

        void bind(TopicWord word, boolean flipped) {
            wordId = word.id;
            cardFront.animate().cancel();
            cardBack.animate().cancel();

            cardFront.setRotationY(0f);
            cardFront.setVisibility(flipped ? View.INVISIBLE : View.VISIBLE);
            cardBack.setRotationY(0f);
            cardBack.setVisibility(flipped ? View.VISIBLE : View.INVISIBLE);

            tvWordFront.setText(word.word);
            tvWordBack.setText(word.word);
            tvMeaningBack.setText(word.meaning);

            for (TextView ipa : new TextView[]{tvPronunciationFront, tvPronunciationBack}) {
                ipa.setText(word.pronunciation);
                ipa.setVisibility(word.pronunciation == null || word.pronunciation.trim().isEmpty()
                        ? View.GONE : View.VISIBLE);
            }
        }

        //Thực hiện hiệu ứng lật giữa mặt trước và mặt sau của flashcard
        private void flip(boolean frontVisible) {
            MaterialCardView viewOut = frontVisible ? cardFront : cardBack;
            MaterialCardView viewIn = frontVisible ? cardBack : cardFront;

            viewOut.animate()
                    .rotationY(90f)
                    .setDuration(150)
                    .withEndAction(() -> {
                        viewOut.setVisibility(View.INVISIBLE);
                        viewIn.setRotationY(-90f);
                        viewIn.setVisibility(View.VISIBLE);
                        viewIn.animate()
                                .rotationY(0f)
                                .setDuration(150)
                                .start();
                    })
                    .start();
        }
    }
}