package com.example.lori.view;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lori.R;
import com.example.lori.utils.ExpFormatter;
import com.example.lori.data.remote.dto.LeaderboardEntryResponse;

import java.util.ArrayList;
import java.util.List;

//Adapter một phần tử duy nhất: bục Top 3. Nối vào đầu danh sách bằng ConcatAdapter để bục cuộn cùng các dòng bên dưới
public class LeaderboardPodiumAdapter extends RecyclerView.Adapter<LeaderboardPodiumAdapter.PodiumViewHolder> {

    private List<LeaderboardEntryResponse> podium = new ArrayList<>();

    //Cập nhật Top 3 (tối đa 3 người); null hoặc rỗng thì ẩn cả bục
    public void setPodium(@Nullable List<LeaderboardEntryResponse> newPodium) {
        podium = newPodium != null ? newPodium : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PodiumViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_leaderboard_podium, parent, false);
        return new PodiumViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PodiumViewHolder holder, int position) {
        bindSlot(holder.slotFirst, holder.avatarFirst, holder.tvNameFirst, holder.tvBarFirst,
                holder.tvScoreFirst,
                entryAt(0));
        bindSlot(holder.slotSecond, holder.avatarSecond, holder.tvNameSecond, holder.tvBarSecond,
                holder.tvScoreSecond,
                entryAt(1));
        bindSlot(holder.slotThird, holder.avatarThird, holder.tvNameThird, holder.tvBarThird,
                holder.tvScoreThird,
                entryAt(2));
    }

    @Override
    public int getItemCount() {
        return podium.isEmpty() ? 0 : 1;
    }

    @Nullable
    private LeaderboardEntryResponse entryAt(int index) {
        return index < podium.size() ? podium.get(index) : null;
    }

    //Chưa đủ 3 người thì ô còn thiếu để invisible, giữ nguyên vị trí các ô còn lại
    private static void bindSlot(View slot, AvatarView avatar, TextView tvName, TextView tvBar,
                                 TextView tvScore, @Nullable LeaderboardEntryResponse entry) {
        if (entry == null) {
            slot.setVisibility(View.INVISIBLE);
            return;
        }
        slot.setVisibility(View.VISIBLE);
        Context context = slot.getContext();
        avatar.bind(entry.displayName, entry.avatarUrl);
        tvName.setText(LeaderboardAdapter.displayName(context, entry));
        float density = context.getResources().getDisplayMetrics().density;
        ViewGroup.LayoutParams params = tvBar.getLayoutParams();
        params.height = Math.round((entry.rank == 1 ? 78 : entry.rank == 2 ? 56 : 40) * density);
        tvBar.setLayoutParams(params);
        tvBar.setElevation(2 * density);
        tvScore.setText(context.getString(R.string.leaderboard_score_format, ExpFormatter.format(entry.score)));
        tvBar.setText(String.valueOf(entry.rank));
        int barColor = entry.rank == 1 ? R.color.leaderboard_gold
                : entry.rank == 2 ? R.color.leaderboard_silver : R.color.leaderboard_bronze;
        //Nền cột là shape màu trắng, tô màu theo hạng
        tvBar.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(context, barColor)));
    }

    //viewholder giữ các thành phần giao diện của bục
    static class PodiumViewHolder extends RecyclerView.ViewHolder {
        final View slotFirst;
        final View slotSecond;
        final View slotThird;
        final AvatarView avatarFirst;
        final AvatarView avatarSecond;
        final AvatarView avatarThird;
        final TextView tvNameFirst;
        final TextView tvNameSecond;
        final TextView tvNameThird;
        final TextView tvScoreFirst;
        final TextView tvScoreSecond;
        final TextView tvScoreThird;
        final TextView tvBarFirst;
        final TextView tvBarSecond;
        final TextView tvBarThird;

        PodiumViewHolder(@NonNull View itemView) {
            super(itemView);
            slotFirst = itemView.findViewById(R.id.slotFirst);
            slotSecond = itemView.findViewById(R.id.slotSecond);
            slotThird = itemView.findViewById(R.id.slotThird);
            avatarFirst = itemView.findViewById(R.id.avatarFirst);
            avatarSecond = itemView.findViewById(R.id.avatarSecond);
            avatarThird = itemView.findViewById(R.id.avatarThird);
            tvNameFirst = itemView.findViewById(R.id.tvNameFirst);
            tvNameSecond = itemView.findViewById(R.id.tvNameSecond);
            tvNameThird = itemView.findViewById(R.id.tvNameThird);
            tvScoreFirst = itemView.findViewById(R.id.tvPodiumScoreFirst);
            tvScoreSecond = itemView.findViewById(R.id.tvPodiumScoreSecond);
            tvScoreThird = itemView.findViewById(R.id.tvPodiumScoreThird);
            tvBarFirst = itemView.findViewById(R.id.tvBarFirst);
            tvBarSecond = itemView.findViewById(R.id.tvBarSecond);
            tvBarThird = itemView.findViewById(R.id.tvBarThird);
        }
    }
}