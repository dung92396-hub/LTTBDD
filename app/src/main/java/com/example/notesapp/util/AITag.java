package com.example.notesapp.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AITag {
    private static final Map<String, List<String>> Category_keywords = new HashMap<>();

    static {
        Category_keywords.put("Công việc", List.of("họp", "dự án", "deadline", "báo cáo", "task", "email", "check mail", "khách hàng", "kế hoạch", "lịch trình", "khảo sát", "công ty", "văn phòng"));
        Category_keywords.put("Học tập", List.of("học", "bài tập", "ôn thi", "thi", "kiểm tra", "sách", "giáo trình", "đồ án", "lý thuyết", "thực hành", "thuyết trình", "cuối kì", "năm học", "tiếng anh", "kỹ năng", "speaking", "listening", "reading", "writing"));
        Category_keywords.put("Sức khỏe", List.of("thuốc", "bệnh viện", "tập thể dục", "chạy bộ", "vận động", "bác sĩ", "khám", "tiêm", "thiếu chất", "bổ sung vitamin"));
        Category_keywords.put("Cá nhân", List.of("nhật ký", "ý tưởng", "mục tiêu", "sinh nhật", "du lịch", "phim", "nhạc", "sở thích", "mệnh", "ngày sinh", "thích"));
        Category_keywords.put("Chi tiêu", List.of("giá cả", "đồ dùng hàng ngày", "số tiền", "mua", "siêu thị", "chợ", "giá", "lương", "tiết kiệm", "thanh toán", "hóa đơn", "khoản vay", "quần áo", "đồ ăn", "táo", "trái cây", "sữa", "đơn hàng", "đặt hàng online"));
    }
    public static List<String> suggestTags(String content, String title){
        String fullText = (title + " " + content).toLowerCase();
        List<String> suggestedTags = new ArrayList<>();

        for (Map.Entry<String, List<String>> entry : Category_keywords.entrySet()){
            String category = entry.getKey();
            List<String> keywords = entry.getValue();
            for (String keyword : keywords){
             if (fullText.contains(keyword)){
                 if (!suggestedTags.contains(category)){
                     suggestedTags.add(category);
                 }
                 break;
             }
            }
        }
        if (suggestedTags.isEmpty() && fullText.trim().length()>5){
            suggestedTags.add("Cá nhân");
        }
        return suggestedTags;
    }
}
