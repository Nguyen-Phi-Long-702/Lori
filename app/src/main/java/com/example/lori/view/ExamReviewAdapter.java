package com.example.lori.view;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.lori.R;
import com.example.lori.data.remote.dto.ExamResultDetailResponse;
import com.example.lori.viewmodel.ExamReviewRow;
import com.example.lori.viewmodel.ExamTakingViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

//Adapter màn Xem lại bài làm: mỗi dòng là một câu (trạng thái, nội dung, các lựa chọn tô màu đúng/sai, giải thích)
public class ExamReviewAdapter extends RecyclerView.Adapter<ExamReviewAdapter.ReviewViewHolder> {

    //Bấm "Nghe lại" ở một câu: Fragment (giữ trình phát) xử lý
    public interface Listener {
        void onAudioClick(@NonNull String audioUrl);
    }

    private final Listener listener;

    public ExamReviewAdapter(Listener listener) {
        this.listener = listener;
    }

    //Ba lựa chọn cố định của dạng Đúng/Sai/Không có thông tin; cũng là giá trị đáp án Backend lưu
    private static final List<String> TRUE_FALSE_NOT_GIVEN_OPTIONS = Arrays.asList("TRUE", "FALSE", "NOT GIVEN");

    //Cách tô màu một dòng lựa chọn
    private enum RowState {
        NEUTRAL,
        CORRECT,
        WRONG
    }

    private final Set<Integer> expandedPassages = new HashSet<>();
    private List<ExamReviewRow> items = new ArrayList<>();
    //Audio đang phát (null = đang dừng); nút "Nghe lại" của câu đó đổi thành "Tạm dừng"
    @Nullable
    private String playingUrl;
    private String bufferingUrl;

    public void setBufferingUrl(@Nullable String url) {
        bufferingUrl = url;
        notifyDataSetChanged();
    }

    //Cập nhật danh sách câu và refresh recyclerview
    public void setItems(List<ExamReviewRow> newItems) {
        expandedPassages.clear();
        this.items = newItems != null ? newItems : new ArrayList<>();
        notifyDataSetChanged();
    }

    //Fragment báo audio nào đang phát (null = đang dừng) để đổi nhãn nút
    public void setPlayingUrl(@Nullable String url) {
        this.playingUrl = url;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ReviewViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_exam_review, parent, false);
        return new ReviewViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ReviewViewHolder holder, int position) {
        ExamReviewRow row = items.get(position);
        ExamResultDetailResponse.Item item = row.item;
        Context context = holder.itemView.getContext();
        boolean skipped = isBlank(item.yourAnswer);

        //Đoạn văn chỉ hiện ở câu đầu của nhóm: câu liền trước cùng đoạn thì bỏ qua
        boolean showPassage = !isBlank(item.passageText)
                && (position == 0 || !item.passageText.equals(items.get(position - 1).item.passageText));
        holder.cardPassage.setVisibility(showPassage ? View.VISIBLE : View.GONE);
        holder.showPassage(showPassage && expandedPassages.contains(row.number) ? item.passageText : null);
        holder.passageToggle.setOnClickListener(showPassage ? v -> {
            boolean expand = expandedPassages.add(row.number);
            if (!expand) expandedPassages.remove(row.number);
            holder.showPassage(expand ? item.passageText : null);
        } : null);
        holder.tvInstruction.setVisibility(row.instruction == null ? View.GONE : View.VISIBLE);
        holder.tvInstruction.setText(row.instruction);
        holder.tvQuestion.setText(isBlank(row.question)
                ? context.getString(R.string.exam_review_question_no_text_format, row.number)
                : context.getString(R.string.exam_review_question_format, row.number, row.question));
        ExamResultDetailResponse.Item previous = position == 0 ? null : items.get(position - 1).item;
        boolean hasImage = !isBlank(item.imageUrl) && (previous == null || !item.imageUrl.equals(previous.imageUrl));
        holder.ivImage.setVisibility(hasImage ? View.VISIBLE : View.GONE);
        if (hasImage) {
            Glide.with(holder.itemView).load(item.imageUrl).into(holder.ivImage);
        } else {
            Glide.with(holder.itemView).clear(holder.ivImage);
        }
        boolean hasAudio = !isBlank(item.audioUrl) && (previous == null || !item.audioUrl.equals(previous.audioUrl));
        holder.btnAudio.setVisibility(hasAudio ? View.VISIBLE : View.GONE);
        holder.btnAudio.setOnClickListener(hasAudio ? v -> listener.onAudioClick(item.audioUrl) : null);
        boolean playing = hasAudio && item.audioUrl.equals(playingUrl);
        boolean loading = hasAudio && item.audioUrl.equals(bufferingUrl);
        holder.btnAudio.setEnabled(!loading);
        holder.btnAudio.setText(loading ? R.string.exam_audio_loading : playing ? R.string.exam_review_audio_pause : R.string.exam_review_audio_button);
        holder.btnAudio.setIconResource(playing ? R.drawable.ic_action_pause : R.drawable.ic_action_play);
        bindStatus(holder.tvStatus, context, item.correct, skipped);
        bindAnswers(holder.layoutOptions, context, item, skipped);

        boolean hasExplanation = !isBlank(item.explanation);
        holder.cardExplanation.setVisibility(hasExplanation ? View.VISIBLE : View.GONE);
        if (hasExplanation) {
            holder.tvExplanation.setText(context.getString(R.string.exam_review_explanation_format, item.explanation));
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    //Nhãn Đúng / Sai / Bỏ trống (nền và chữ đổi màu theo trạng thái)
    private static void bindStatus(TextView tvStatus, Context context, boolean correct, boolean skipped) {
        int textRes;
        int bgColor;
        int textColor;
        if (correct) {
            textRes = R.string.exam_review_status_correct;
            bgColor = R.color.quiz_correct_bg;
            textColor = R.color.quiz_correct_text;
        } else if (skipped) {
            textRes = R.string.exam_review_status_skipped;
            bgColor = R.color.lori_surface_container_high;
            textColor = R.color.lori_on_surface;
        } else {
            textRes = R.string.exam_review_status_wrong;
            bgColor = R.color.quiz_incorrect_bg;
            textColor = R.color.quiz_incorrect_text;
        }
        tvStatus.setText(textRes);
        tvStatus.setCompoundDrawablesRelativeWithIntrinsicBounds(skipped ? R.drawable.ic_action_minus : 0, 0, 0, 0);
        tvStatus.setCompoundDrawableTintList(ColorStateList.valueOf(color(context, textColor)));
        tvStatus.setBackgroundTintList(ColorStateList.valueOf(color(context, bgColor)));
        tvStatus.setTextColor(color(context, textColor));
    }

    //Dựng các dòng lựa chọn (hoặc dòng câu trả lời với câu điền từ) và tô màu theo đáp án
    private static void bindAnswers(LinearLayout container, Context context,
                                    ExamResultDetailResponse.Item item, boolean skipped) {
        container.removeAllViews();
        String yours = skipped ? null : item.yourAnswer.trim();
        String correctAnswer = item.correctAnswer == null ? "" : item.correctAnswer.trim();

        boolean trueFalse = ExamTakingViewModel.TYPE_TRUE_FALSE_NOT_GIVEN.equals(item.questionType);
        boolean hasOptions = item.options != null && !item.options.isEmpty();
        boolean choice = !ExamTakingViewModel.TYPE_FILL_BLANK.equals(item.questionType) && (trueFalse || hasOptions);

        if (!choice) {
            //Điền từ (hoặc câu không có lựa chọn): câu bạn viết, rồi đáp án đúng nếu bạn sai
            if (skipped) {
                addRow(container, context, null, context.getString(R.string.exam_review_unanswered_row),
                        RowState.NEUTRAL, 0);
            } else {
                addRow(container, context, null, yours,
                        item.correct ? RowState.CORRECT : RowState.WRONG, R.string.exam_review_tag_yours_written);
            }
            if (!item.correct) {
                addRow(container, context, null, correctAnswer, RowState.CORRECT, R.string.exam_review_tag_correct);
            }
            return;
        }

        List<String> texts = trueFalse ? TRUE_FALSE_NOT_GIVEN_OPTIONS : item.options;
        for (int i = 0; i < texts.size(); i++) {
            String text = texts.get(i);
            //Trắc nghiệm/nối: đáp án là chữ cái A, B, C... Đúng/Sai/Không có thông tin: đáp án chính là chữ của lựa chọn
            String value = trueFalse ? text : String.valueOf((char) ('A' + i));
            boolean isCorrect = sameAnswer(value, correctAnswer);
            boolean isYours = yours != null && sameAnswer(value, yours);

            RowState state = isCorrect ? RowState.CORRECT : (isYours ? RowState.WRONG : RowState.NEUTRAL);
            int tagRes = isYours ? R.string.exam_review_tag_yours : (isCorrect ? R.string.exam_review_tag_correct : 0);
            //TOEIC Part 1-2 không in nội dung lựa chọn (options chỉ là "A", "B"...): chỉ hiện chữ cái
            boolean textIsRedundant = !trueFalse
                    && (text == null || text.trim().isEmpty() || text.trim().equals(value));
            addRow(container, context, trueFalse ? null : value, textIsRedundant ? "" : text, state, tagRes);
        }
    }

    //Thêm một dòng vào container. letter = null thì ẩn huy hiệu chữ cái; tagRes = 0 thì không có nhãn bên phải
    private static void addRow(ViewGroup container, Context context, @Nullable String letter, String text,
                               RowState state, @StringRes int tagRes) {
        MaterialCardView card = (MaterialCardView) LayoutInflater.from(context)
                .inflate(R.layout.item_exam_review_option, container, false);
        TextView tvLetter = card.findViewById(R.id.tvReviewOptionLetter);
        TextView tvText = card.findViewById(R.id.tvReviewOptionText);
        TextView tvTag = card.findViewById(R.id.tvReviewOptionTag);

        if (letter == null) {
            tvLetter.setVisibility(View.GONE);
        } else {
            tvLetter.setText(letter);
        }
        //Ô chữ luôn có mặt (có thể rỗng) để nhãn bên phải luôn nằm sát mép phải
        tvText.setText(text);
        if (tagRes != 0) {
            tvTag.setText(tagRes);
            tvTag.setVisibility(View.VISIBLE);
        }

        if (state != RowState.NEUTRAL) {
            boolean correct = state == RowState.CORRECT;
            int bg = color(context, correct ? R.color.quiz_correct_bg : R.color.quiz_incorrect_bg);
            int fg = color(context, correct ? R.color.quiz_correct_text : R.color.quiz_incorrect_text);
            card.setCardBackgroundColor(bg);
            card.setStrokeColor(fg);
            tvLetter.setBackgroundTintList(ColorStateList.valueOf(fg));
            tvLetter.setTextColor(bg);
            tvText.setTextColor(fg);
            tvTag.setTextColor(fg);
        }
        container.addView(card);
    }

    //So đáp án giống cách Backend chấm: bỏ khoảng trắng thừa và không phân biệt hoa/thường ("not given" = "NOT GIVEN")
    private static boolean sameAnswer(String first, String second) {
        return normalize(first).equals(normalize(second));
    }

    private static String normalize(String text) {
        return text.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static boolean isBlank(@Nullable String text) {
        return text == null || text.trim().isEmpty();
    }

    private static int color(Context context, @ColorRes int colorRes) {
        return ContextCompat.getColor(context, colorRes);
    }

    //viewholder giữ các thành phần giao diện của một câu
    static class ReviewViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView cardPassage;
        final View passageToggle;
        final View passageArrow;
        final TextView tvPassage;
        final TextView tvStatus;
        final TextView tvInstruction;
        final TextView tvQuestion;
        final ImageView ivImage;
        final MaterialButton btnAudio;
        final LinearLayout layoutOptions;
        final MaterialCardView cardExplanation;
        final TextView tvExplanation;

        void showPassage(@Nullable String text) {
            tvPassage.setText(text);
            tvPassage.setVisibility(text == null ? View.GONE : View.VISIBLE);
            passageArrow.setRotation(text == null ? 0f : 180f);
        }

        ReviewViewHolder(@NonNull View itemView) {
            super(itemView);
            cardPassage = itemView.findViewById(R.id.cardReviewPassage);
            passageToggle = itemView.findViewById(R.id.btnPassageToggle);
            passageArrow = itemView.findViewById(R.id.ivPassageToggle);
            tvPassage = itemView.findViewById(R.id.tvReviewPassage);
            tvInstruction = itemView.findViewById(R.id.tvReviewInstruction);
            tvStatus = itemView.findViewById(R.id.tvReviewStatus);
            tvQuestion = itemView.findViewById(R.id.tvReviewQuestion);
            ivImage = itemView.findViewById(R.id.ivReviewImage);
            ivImage.setClipToOutline(true);
            btnAudio = itemView.findViewById(R.id.btnReviewAudio);
            layoutOptions = itemView.findViewById(R.id.layoutReviewOptions);
            cardExplanation = itemView.findViewById(R.id.cardReviewExplanation);
            tvExplanation = itemView.findViewById(R.id.tvReviewExplanation);
        }
    }
}