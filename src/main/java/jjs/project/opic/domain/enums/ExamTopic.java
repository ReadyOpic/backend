package jjs.project.opic.domain.enums;

import lombok.Getter;

import java.util.Arrays;
import java.util.List;

/**
 * 주제별 연습 모드에서 고를 수 있는 주제 목록. 주제를 더하거나 고칠 때는 이 파일만 바꾸면 된다.
 * label은 화면에 보이는 이름, prompt는 Gemini에게 넘기는 영어 설명이다.
 * 시작 화면에서 여러 개를 고를 수 있고, 고른 주제들을 섞어서 문제 10개를 만든다.
 */
@Getter
public enum ExamTopic {

    LIVING_ALONE("개인 주택/아파트 홀로 거주", "living alone in a house or an apartment"),
    MOVIES("영화 보기", "watching movies"),
    PERFORMANCES("공연 보기", "going to see performances and shows (plays, musicals)"),
    CONCERTS("콘서트 보기", "going to concerts"),
    PARKS("공원 가기", "going to parks"),
    SHOPPING("쇼핑하기", "shopping"),
    MUSIC("음악 감상하기", "listening to music"),
    READING("독서", "reading books"),
    COOKING("요리하기", "cooking"),
    PHOTOGRAPHY("사진 촬영하기", "taking photos"),
    OVERSEAS_TRAVEL("해외여행", "traveling abroad"),
    DOMESTIC_TRAVEL("국내여행", "traveling within Korea"),
    STAYCATION("집에서 보내는 휴가", "spending vacations at home");

    private final String label;
    private final String prompt;

    ExamTopic(String label, String prompt) {
        this.label = label;
        this.prompt = prompt;
    }

    /** 화면에 보여 줄 주제 목록 (선언 순서대로) */
    public static List<ExamTopic> selectable() {
        return Arrays.asList(values());
    }
}
