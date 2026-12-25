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
        String pattern = position == 0 || new SimpleDateFormat("d", Locale.ROOT).format(day.date).equals("1")
                ? "d/M" : "d";
        holder.tvDay.setText(new SimpleDateFormat(pattern, Locale.getDefault()).format(day.date));
        holder.tvDay.setActivated(android.text.format.DateUtils.isToday(day.date.getTime()));
        holder.tvDay.setSelected(day.studied);
        //Ô chỉ hiện số thứ tự hoặc ✓ nên trình đọc màn hình cần ngày thật và trạng thái học
        String date = new SimpleDateFormat("dd/MM", Locale.getDefault()).format(day.date);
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