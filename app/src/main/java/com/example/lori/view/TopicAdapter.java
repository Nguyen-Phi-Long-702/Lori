package com.example.lori.view;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lori.R;
import com.example.lori.data.local.entity.Topic;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

//Adapter hiển thị danh sách chủ đề học tập
public class TopicAdapter extends RecyclerView.Adapter<TopicAdapter.TopicViewHolder> {

    //Callback để fragment xử lý khi người dùng chọn một chủ đề
    public interface OnTopicClickListener {
        void onTopicClick(Topic topic);
    }

    private List<Topic> topics = new ArrayList<>();
    private Set<Integer> completedTopicIds = new HashSet<>();
    private final OnTopicClickListener listener;

    public TopicAdapter(OnTopicClickListener listener) {
        this.listener = listener;
    }

    //Cập nhật danh sách chủ đề và refresh recyclerview
    public void setTopics(List<Topic> newTopics) {
        this.topics = newTopics != null ? newTopics : new ArrayList<>();
        notifyDataSetChanged();
    }

    //Cập nhật tập hợp id chủ đề đã làm xong quiz và refresh recyclerview
    public void setCompletedTopicIds(Set<Integer> newIds) {
        this.completedTopicIds = newIds != null ? newIds : new HashSet<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TopicViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_topic, parent, false);
        return new TopicViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TopicViewHolder holder, int position) {
        Topic topic = topics.get(position);
        holder.icon.setImageResource(iconForTopic(topic.id));
        holder.tvTopicName.setText(topic.nameVi);
        holder.tvTopicWordCount.setText(holder.itemView.getContext()
                .getString(R.string.topic_word_count_format, topic.wordCount));
        holder.ivTopicStatus.setVisibility(completedTopicIds.contains(topic.id) ? View.VISIBLE : View.GONE);
        //Trả sự kiện chọn chủ đề về fragment thông qua callback
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onTopicClick(topic);
            }
        });
    }

    @Override
    public int getItemCount() {
        return topics.size();
    }

    //viewholder giữ các thành phần giao diện của một chủ đề
    private static int iconForTopic(int id) {
        return switch (id) {
            case 1, 10, 59, 60 -> R.drawable.ic_nav_home;
            case 3, 19, 20, 21, 61, 62, 63, 67 -> R.drawable.ic_feature_partner;
            case 4, 5, 22, 23, 24, 25, 26, 34, 55, 56, 57, 58 -> R.drawable.ic_feature_restaurant;
            case 7, 15, 37, 48, 49 -> R.drawable.ic_feature_airport;
            case 9, 33 -> R.drawable.ic_feature_target;
            case 16, 47, 50 -> R.drawable.ic_feature_interview;
            case 27 -> R.drawable.ic_speaker;
            case 29, 30, 42, 43, 44, 45, 46 -> R.drawable.ic_feature_camera;
            case 31, 39, 40, 41 -> R.drawable.ic_feature_teacher;
            case 2 -> R.drawable.ic_feature_shirt;
            case 6 -> R.drawable.ic_feature_palette;
            case 8, 13, 28, 32, 35, 36 -> R.drawable.ic_feature_daily;
            default -> R.drawable.ic_ob_topics;
        };
    }

    static class TopicViewHolder extends RecyclerView.ViewHolder {
        final android.widget.ImageView icon;
        final TextView tvTopicName;
        final TextView tvTopicWordCount;
        final View ivTopicStatus;

        TopicViewHolder(@NonNull View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.ivTopic);
            tvTopicName = itemView.findViewById(R.id.tvTopicName);
            tvTopicWordCount = itemView.findViewById(R.id.tvTopicWordCount);
            ivTopicStatus = itemView.findViewById(R.id.ivTopicStatus);
        }
    }
}