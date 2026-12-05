package com.fixnow.app.data.remote.ai;

import com.fixnow.app.data.model.KetQuaChanDoanAi;
import com.fixnow.app.utils.Constants;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.Collections;

public class AiResponseParser {

    private static final Gson gson = new Gson();

    public static KetQuaChanDoanAi parse(String rawResponse) {
        if (rawResponse == null || rawResponse.trim().isEmpty()) {
            return createFallbackResult("");
        }

        String cleanedJson = cleanMarkdownCodeFences(rawResponse);
        try {
            KetQuaChanDoanAi result = gson.fromJson(cleanedJson, KetQuaChanDoanAi.class);
            if (result != null) {
                // Đảm bảo mã chuyên môn luôn khớp 5 giá trị hợp lệ của firestore.rules
                String normalizedCat = normalizeCategoryCode(result.getCategoryCode());
                result.setCategoryCode(normalizedCat);
                if (result.getEstimatedMinPrice() <= 0) {
                    result.setEstimatedMinPrice(100000);
                }
                if (result.getEstimatedMaxPrice() < result.getEstimatedMinPrice()) {
                    result.setEstimatedMaxPrice(result.getEstimatedMinPrice() + 150000);
                }
                if (result.getRecommendedSkills() == null || result.getRecommendedSkills().isEmpty()) {
                    result.setRecommendedSkills(Collections.singletonList(normalizedCat));
                }
                result.setDetectedIssue(truncate(result.getDetectedIssue(), 500));
                result.setSeverity(truncate(result.getSeverity(), 50));
                result.setPriceExplanation(truncate(result.getPriceExplanation(), 2000));
                result.setSafetyAdvice(truncate(result.getSafetyAdvice(), 1000));
                return result;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return createFallbackResult(rawResponse);
    }

    public static String cleanMarkdownCodeFences(String input) {
        if (input == null) return "";
        String trimmed = input.trim();
        if (trimmed.startsWith("```json")) {
            trimmed = trimmed.substring(7);
        } else if (trimmed.startsWith("```")) {
            trimmed = trimmed.substring(3);
        }
        if (trimmed.endsWith("```")) {
            trimmed = trimmed.substring(0, trimmed.length() - 3);
        }
        return trimmed.trim();
    }

    public static String normalizeCategoryCode(String rawCategory) {
        if (rawCategory == null || rawCategory.trim().isEmpty()) {
            return Constants.CAT_GIA_DUNG;
        }
        String decomposed = java.text.Normalizer.normalize(rawCategory.trim(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        String normalized = decomposed
                .toUpperCase(java.util.Locale.ROOT)
                .replace('Đ', 'D')
                .replaceAll("\\s+", "_");
        if (Constants.CAT_DIEN.equals(normalized) || normalized.contains("DIEN")) {
            return Constants.CAT_DIEN;
        }
        if (Constants.CAT_NUOC.equals(normalized) || normalized.contains("NUOC")) {
            return Constants.CAT_NUOC;
        }
        if (Constants.CAT_DIEU_HOA.equals(normalized) || normalized.contains("DIEU_HOA") || normalized.contains("LANH")) {
            return Constants.CAT_DIEU_HOA;
        }
        if (Constants.CAT_MAY_TINH.equals(normalized) || normalized.contains("MAY_TINH") || normalized.contains("LAPTOP")) {
            return Constants.CAT_MAY_TINH;
        }
        return Constants.CAT_GIA_DUNG;
    }

    private static String truncate(String value, int maxLen) {
        if (value == null) return null;
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }

    public static KetQuaChanDoanAi createFallbackResult(String description) {
        KetQuaChanDoanAi fallback = new KetQuaChanDoanAi();
        fallback.setValidIssue(true);

        String descLower = description != null ? description.toLowerCase() : "";
        if (descLower.contains("điện") || descLower.contains("chập") || descLower.contains("aptomat") || descLower.contains("ổ cắm")) {
            fallback.setCategoryCode(Constants.CAT_DIEN);
            fallback.setDetectedIssue("Sự cố hệ thống điện");
            fallback.setEstimatedMinPrice(150000);
            fallback.setEstimatedMaxPrice(300000);
            fallback.setPriceExplanation("Chi phí kiểm tra và xử lý đường dây điện cơ bản");
            fallback.setRecommendedSkills(Collections.singletonList(Constants.CAT_DIEN));
            fallback.setSafetyAdvice("Ngắt cầu dao điện tổng trước khi thợ tới kiểm tra");
        } else if (descLower.contains("nước") || descLower.contains("rò") || descLower.contains("vỡ ống") || descLower.contains("bồn cầu")) {
            fallback.setCategoryCode(Constants.CAT_NUOC);
            fallback.setDetectedIssue("Sự cố rò rỉ / tắc nghẽn đường nước");
            fallback.setEstimatedMinPrice(120000);
            fallback.setEstimatedMaxPrice(250000);
            fallback.setPriceExplanation("Chi phí thông tắc hoặc thay phụ kiện ống nước tiêu chuẩn");
            fallback.setRecommendedSkills(Collections.singletonList(Constants.CAT_NUOC));
            fallback.setSafetyAdvice("Khóa van nước tổng cấp vào khu vực sự cố");
        } else if (descLower.contains("điều hòa") || descLower.contains("máy lạnh") || descLower.contains("gas")) {
            fallback.setCategoryCode(Constants.CAT_DIEU_HOA);
            fallback.setDetectedIssue("Sự cố máy lạnh / điều hòa");
            fallback.setEstimatedMinPrice(200000);
            fallback.setEstimatedMaxPrice(450000);
            fallback.setPriceExplanation("Chi phí kiểm tra, vệ sinh hoặc nạp gas bổ sung");
            fallback.setRecommendedSkills(Collections.singletonList(Constants.CAT_DIEU_HOA));
            fallback.setSafetyAdvice("Tắt máy lạnh và ngắt nguồn aptomat điều hòa");
        } else if (descLower.contains("máy tính") || descLower.contains("laptop") || descLower.contains("pc")) {
            fallback.setCategoryCode(Constants.CAT_MAY_TINH);
            fallback.setDetectedIssue("Sự cố phần cứng / phần mềm máy tính");
            fallback.setEstimatedMinPrice(150000);
            fallback.setEstimatedMaxPrice(350000);
            fallback.setPriceExplanation("Chi phí chẩn đoán và khắc phục lỗi máy tính tại chỗ");
            fallback.setRecommendedSkills(Collections.singletonList(Constants.CAT_MAY_TINH));
            fallback.setSafetyAdvice("Rút sạc pin và sao lưu dữ liệu quan trọng nếu có thể");
        } else {
            fallback.setCategoryCode(Constants.CAT_GIA_DUNG);
            fallback.setDetectedIssue("Sự cố thiết bị dân dụng cần thợ kiểm tra trực tiếp");
            fallback.setEstimatedMinPrice(100000);
            fallback.setEstimatedMaxPrice(250000);
            fallback.setPriceExplanation("Khoảng giá tham khảo dịch vụ sửa chữa dân dụng cơ bản");
            fallback.setRecommendedSkills(Collections.singletonList(Constants.CAT_GIA_DUNG));
            fallback.setSafetyAdvice("Giữ nguyên hiện trạng và đảm bảo an toàn khu vực xung quanh");
        }

        fallback.setSeverity("TRUNG_BINH");
        return fallback;
    }
}
