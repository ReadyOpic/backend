package jjs.project.opic.service.impl;

import jjs.project.opic.domain.common.Highlight;
import jjs.project.opic.domain.enums.HighlightType;
import jjs.project.opic.dto.GeminiDto;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// Gemini가 짚어 준 표현이 답변 원문의 몇 번째 글자인지 찾는다.
// Gemini는 글자 위치를 자주 틀리게 세므로, 위치 대신 원문 표현과 그 문장을 받아서 직접 찾는다.
// 원문에서 못 찾거나 형식이 이상한 것은 조용히 뺀다 (표시 하나 때문에 분석 전체가 실패하지 않게).
final class HighlightLocator {

    private HighlightLocator() {
    }

    static List<Highlight> locate(String transcript, List<GeminiDto.AnswerIssue> issues) {
        if (transcript == null || issues == null) {
            return List.of();
        }
        List<Highlight> highlights = new ArrayList<>();
        for (GeminiDto.AnswerIssue issue : issues) {
            Highlight highlight = locateOne(transcript, issue, highlights);
            if (highlight != null) {
                highlights.add(highlight);
            }
        }
        // 앞에서부터, 시작이 같으면 긴 것(바깥쪽)부터
        highlights.sort(Comparator.comparingInt(Highlight::getStart)
                .thenComparing(Comparator.comparingInt(Highlight::getEnd).reversed()));
        return highlights;
    }

    private static Highlight locateOne(String transcript, GeminiDto.AnswerIssue issue, List<Highlight> found) {
        if (issue == null || isBlank(issue.getOriginal())) {
            return null;
        }
        HighlightType type = parseType(issue.getType());
        if (type == null || unifyQuotes(issue.getOriginal()).equals(unifyQuotes(issue.getCorrection()))) {
            return null; // 모르는 종류이거나 고친 게 없음
        }
        int[] range = findRange(transcript, issue, found);
        if (range == null || found.stream().anyMatch(h -> crosses(h, range))) {
            return null;
        }
        return new Highlight(type, range[0], range[1], strip(issue.getCorrection()), strip(issue.getExplanation()));
    }

    // 같은 단어가 여러 번 나올 수 있으므로 Gemini가 알려 준 문장 안에서 찾는다. 똑같은 문장이 여러 번 나오면 차례로 본다.
    // 문장을 원문에서 못 찾으면 그 표현이 원문에 한 번만 나올 때만 쓴다. 여러 번이면 맞는 표현을 틀렸다고 표시할 수 있다.
    private static int[] findRange(String transcript, GeminiDto.AnswerIssue issue, List<Highlight> found) {
        Matcher matcher = pattern(issue.getOriginal()).matcher(transcript);
        if (!isBlank(issue.getSentence())) {
            Matcher sentence = pattern(issue.getSentence()).matcher(transcript);
            boolean foundInSentence = false;
            while (sentence.find()) {
                // 문장 밖의 앞뒤 글자도 보고 단어 경계를 판단한다
                matcher.region(sentence.start(), sentence.end()).useTransparentBounds(true);
                if (matcher.find()) {
                    foundInSentence = true;
                    int[] range = firstFree(matcher, found);
                    if (range != null) {
                        return range;
                    }
                }
            }
            if (foundInSentence) {
                return null; // 문장 안의 자리는 모두 이미 표시했다
            }
            matcher.reset();
        }
        if (matcher.results().count() != 1) {
            return null;
        }
        matcher.reset();
        matcher.find();
        return firstFree(matcher, found);
    }

    // 이미 표시한 자리와 똑같으면 다음에 나오는 같은 표현으로 넘어간다
    private static int[] firstFree(Matcher matcher, List<Highlight> found) {
        do {
            int start = matcher.start();
            int end = matcher.end();
            if (found.stream().noneMatch(h -> h.getStart() == start && h.getEnd() == end)) {
                return new int[]{start, end};
            }
        } while (matcher.find());
        return null;
    }

    // 일부만 겹치는지. 어색한 문장 안에 시제 오류가 있는 것처럼 완전히 포함되는 것은 괜찮다.
    private static boolean crosses(Highlight h, int[] range) {
        boolean overlaps = h.getStart() < range[1] && range[0] < h.getEnd();
        boolean contains = h.getStart() <= range[0] && range[1] <= h.getEnd();
        boolean inside = range[0] <= h.getStart() && h.getEnd() <= range[1];
        return overlaps && !contains && !inside;
    }

    // 대소문자, 공백 개수, 따옴표 모양(' ’) 차이는 무시하고 단어 단위로 찾는다 ("go"가 "good"에 걸리지 않게)
    private static Pattern pattern(String text) {
        String words = Arrays.stream(text.strip().split("\\s+"))
                .map(word -> Arrays.stream(word.split("(?<=['’])|(?=['’])"))
                        .map(part -> part.equals("'") || part.equals("’") ? "['’]" : Pattern.quote(part))
                        .collect(Collectors.joining()))
                .collect(Collectors.joining("\\s+"));
        String regex = "(?<![\\p{L}\\p{N}])" + words + "(?!['’]?[\\p{L}\\p{N}])";
        return Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    private static HighlightType parseType(String type) {
        for (HighlightType value : HighlightType.values()) {
            if (value.name().equalsIgnoreCase(strip(type))) {
                return value;
            }
        }
        return null;
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }

    // 따옴표 모양(' ‘ ’)만 다르면 고친 게 없는 것으로 본다
    private static String unifyQuotes(String text) {
        return text == null ? null : text.strip().replaceAll("[‘’]", "'");
    }

    private static String strip(String text) {
        return text == null ? null : text.strip();
    }
}
