package jjs.project.opic.service;

import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.dto.AnswerAnalysis;
import jjs.project.opic.dto.GeneratedQuestion;
import jjs.project.opic.dto.OverallFeedback;

import java.util.List;

public interface GeminiService {

    /** beginnerMode가 true면 문제마다 영어 예시 답안(약 130단어)도 함께 만든다. */
    /** topics가 있으면(주제별 연습 모드) 고른 주제들 안에서만 문제를 만든다. 비어 있거나 null이면 전체/랜덤. */
    List<GeneratedQuestion> generateQuestions(int count, boolean beginnerMode, List<ExamTopic> topics);

    /** sampleAnswer가 있으면(초보자 모드) 발음 · 톤 · 끊어 읽기 중심으로 분석한다. */
    AnswerAnalysis analyzeAnswer(String question, String sampleAnswer, byte[] audio, String mimeType);

    OverallFeedback summarize(String answersReport, boolean beginnerMode);
}
