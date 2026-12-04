package com.wedding.platform.platform.web;

import java.util.List;

/** 后台列表统一分页信封：content + 总数 + 页码信息。page 从 0 开始。 */
public record PageResponse<T>(List<T> content, long totalElements, int totalPages, int page, int size) {

    public static <T> PageResponse<T> of(List<T> all, int page, int size) {
        int safeSize = size <= 0 ? 20 : Math.min(size, 200);
        int safePage = Math.max(page, 0);
        long total = all.size();
        int totalPages = total == 0 ? 0 : (int) ((total + safeSize - 1) / safeSize);
        int from = Math.min(safePage * safeSize, all.size());
        int to = Math.min(from + safeSize, all.size());
        return new PageResponse<>(all.subList(from, to), total, totalPages, safePage, safeSize);
    }

    /** 关键词匹配：任一字段包含关键词（忽略大小写）即命中。 */
    public static boolean matches(String keyword, String... fields) {
        if (keyword == null || keyword.isBlank()) return true;
        String needle = keyword.trim().toLowerCase();
        for (String field : fields) {
            if (field != null && field.toLowerCase().contains(needle)) return true;
        }
        return false;
    }

    public static boolean matches(String keyword, java.util.Collection<String> fields) {
        if (keyword == null || keyword.isBlank()) return true;
        if (fields == null) return false;
        String needle = keyword.trim().toLowerCase();
        for (String field : fields) {
            if (field != null && field.toLowerCase().contains(needle)) return true;
        }
        return false;
    }
}
