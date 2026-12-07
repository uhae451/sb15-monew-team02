package com.sprint.mission.sb15monewteam02.interest.ontology;

import java.util.Locale;

// 관심사·키워드 문자열 정규화 및 편집 거리 기반 유사도(80%) 계산 유틸리티
public final class InterestSimilarity {

    public static final double SIMILAR_THRESHOLD = 0.8;

    private InterestSimilarity() {
    }

    // 앞뒤 공백 제거 및 소문자 정규화
    public static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.strip().toLowerCase(Locale.ROOT);
    }

    // 공백·슬래시·하이픈을 제거한 비교용 키 ("생성형 AI" == "생성형ai", "K-POP" == "kpop")
    public static String normalizeCompact(String text) {
        if (text == null) {
            return "";
        }
        return text.strip()
                .toLowerCase(Locale.ROOT)
                .replace(" ", "")
                .replace("/", "")
                .replace("-", "");
    }

    // 기존 InterestService와 동일한 80% 이상 레벤슈타인 유사도 판정
    public static boolean isSimilar(String a, String b) {
        return calculateSimilarity(normalize(a), normalize(b)) >= SIMILAR_THRESHOLD;
    }

    // 공백 제거 기준 유사도 판정 ("개발 교육" <-> "개발자 교육")
    public static boolean isCompactSimilar(String a, String b) {
        String ca = normalizeCompact(a);
        String cb = normalizeCompact(b);
        if (ca.length() < 3 || cb.length() < 3) {
            return ca.equals(cb);
        }
        return calculateSimilarity(ca, cb) >= SIMILAR_THRESHOLD;
    }

    // 줄임말 여부 판정 (예: "진격거" -> "진격의 거인", "멋사" -> "멋쟁이사자처럼")
    public static boolean isAbbreviationOf(String shorter, String longer) {
        String s = normalizeCompact(shorter);
        String l = normalizeCompact(longer);
        if (s.length() < 2 || s.length() >= l.length()) {
            return false;
        }
        if (s.charAt(0) != l.charAt(0)) {
            return false;
        }
        int sIdx = 0;
        for (int lIdx = 0; lIdx < l.length() && sIdx < s.length(); lIdx++) {
            if (s.charAt(sIdx) == l.charAt(lIdx)) {
                sIdx++;
            }
        }
        return sIdx == s.length();
    }

    public static double calculateSimilarity(String a, String b) {
        int maxLength = Math.max(a.length(), b.length());
        if (maxLength == 0) {
            return 1.0;
        }
        return 1.0 - (double) levenshteinDistance(a, b) / maxLength;
    }

    private static int levenshteinDistance(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] curr = new int[b.length() + 1];

        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }

        for (int i = 1; i <= a.length(); i++) {
            curr[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(
                        Math.min(curr[j - 1] + 1, prev[j] + 1),
                        prev[j - 1] + cost
                );
            }
            int[] temp = prev;
            prev = curr;
            curr = temp;
        }
        return prev[b.length()];
    }
}
