package com.example.lori.view;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lori.R;
import com.example.lori.viewmodel.ProfileViewModel;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

//Adapter hiển thị lưới 30 ngày streak học tập trên profilefragment
public class StreakDayAdapter extends RecyclerView.Adapter<StreakDayAdapter.StreakDayViewHolder> {

    private List<ProfileViewModel.StreakDay> days = new ArrayList<>();

    //Cập nhật danh sách ngày và refresh recyclerview
    public void setDays(List<ProfileViewModel.StreakDay> newDays) {
        this.days = newDays != null ? newDays : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public StreakDayViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_streak_day, parent, false);
        return new StreakDayViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull StreakDayViewHolder holder, int position) {
        ProfileViewModel.StreakDay day = days.get(position);
        //Ô chưa học hiện ngày trong tháng (khớp lịch thật); ô đã học hiện ✓
        SimpleDateFormat format = new SimpleDateFormat("dd/MM", Locale.getDefault());
        format.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        String date = format.format(day.date);
        format.applyPattern("d");
        holder.tvDay.setText(format.format(day.date));
        holder.tvDay.setActivated(position == days.size() - 1);
        holder.tvDay.setSelected(day.studied);
        holder.tvDay.setContentDescription(holder.itemView.getContext().getString(
                day.studied ? R.string.cd_streak_day_studied : R.string.cd_streak_day_missed, date));
    }

    @Override
    public int getItemCount() {
        return days.size();
    }

    static class StreakDayViewHolder extends RecyclerView.ViewHolder {
        final TextView tvDay;

        StreakDayViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDay = itemView.findViewById(R.id.tvStreakDay);
        }
    }
}