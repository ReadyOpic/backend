package jjs.project.opic.service;

import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.dto.GeminiDto;

import java.util.List;

public interface GeminiService {

    // beginnerMode가 true면 문제마다 영어 예시 답안(약 130단어)도 함께 만든다.
    // topics가 있으면(주제별 연습 모드) 고른 주제들 안에서만 문제를 만든다. 비어 있거나 null이면 전체/랜덤.
    List<GeminiDto.GeneratedQuestion> generateQuestions(int count, boolean beginnerMode, List<ExamTopic> topics);

    // sampleAnswer가 있으면(초보자 모드) 발음 · 톤 · 끊어 읽기 중심으로 분석한다.
    GeminiDto.AnswerAnalysis analyzeAnswer(String question, String sampleAnswer, byte[] audio, String mimeType);

    GeminiDto.OverallFeedback summarize(String answersReport, boolean beginnerMode);

    // 문장 연습 예문(한국어 + 정답 영어 문장). recentSentences와 겹치지 않게 만든다.
    List<GeminiDto.GeneratedSentence> generateSentences(int count, boolean beginnerMode, List<ExamTopic> topics, List<String> recentSentences);

    // 정답 문장의 단어마다 잘 말했는지 녹음을 듣고 판단한다.
    GeminiDto.SentenceAnalysis analyzeSentence(List<String> words, byte[] audio, String mimeType);
}
