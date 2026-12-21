package jjs.project.opic.dto;

import jjs.project.opic.domain.enums.ExamTopic;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

public class ExamDto {

    // ======== < Request DTO > ======== //

    // 시작 버튼 요청. 초보자 모드를 켰는지, 어떤 주제들로 연습할지 담는다.
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
    public static class StartRequest {

        private boolean beginnerMode;
        // 고른 주제들
        private List<ExamTopic> topics;

        public StartRequest(boolean beginnerMode, List<ExamTopic> topics) {
            this.beginnerMode = beginnerMode;
            this.topics = topics;
        }
    }

    // 회차 id 하나만 담는 요청 body
    @Getter
    @NoArgsConstructor(access = AccessLevel.PROTECTED) // JSON 역직렬화용
    public static class IdRequest {

        private Long examId;

        public IdRequest(Long examId) {
            this.examId = examId;
        }
    }


    // ======== < Response DTO > ======== //

    // 시작 화면의 주제 선택지 하나
    @Getter
    public static class TopicResponse {

        private final String code;
        private final String label;

        public TopicResponse(String code, String label) {
            this.code = code;
            this.label = label;
        }

        public static TopicResponse from(ExamTopic topic) {
            return new TopicResponse(topic.name(), topic.getLabel());
        }
    }

    @Getter
    public static class StartResponse {

        private final Long examId;
        private final boolean beginnerMode;
        // 주제별 연습 모드로 고른 주제의 이름
        private final String topic;
        private final List<QuestionDto.Response> questions;

        public StartResponse(Long examId, boolean beginnerMode, List<QuestionDto.Response> questions) {
            this(examId, beginnerMode, null, questions);
        }

        public StartResponse(Long examId, boolean beginnerMode, String topic, List<QuestionDto.Response> questions) {
            this.examId = examId;
            this.beginnerMode = beginnerMode;
            this.topic = topic;
            this.questions = questions;
        }
    }

    // 중간에 나온 회차를 이어서 풀 때 필요한 정보
    @Getter
    public static class UnfinishedResponse {

        private final Long examId;
        private final boolean beginnerMode;
        // 주제별 연습 모드로 고른 주제의 이름
        private final String topic;
        private final List<QuestionDto.Response> questions;
        // 녹음해 둔 문제 수
        private final int answeredCount;
        // 이어서 풀 문제의 위치
        private final int startIndex;

        public UnfinishedResponse(Long examId, boolean beginnerMode, List<QuestionDto.Response> questions,
                                  int answeredCount, int startIndex) {
            this(examId, beginnerMode, null, questions, answeredCount, startIndex);
        }

        public UnfinishedResponse(Long examId, boolean beginnerMode, String topic, List<QuestionDto.Response> questions,
                                  int answeredCount, int startIndex) {
            this.examId = examId;
            this.beginnerMode = beginnerMode;
            this.topic = topic;
            this.questions = questions;
            this.answeredCount = answeredCount;
            this.startIndex = startIndex;
        }
    }

    // 마이페이지 회차 목록의 한 줄
    @Getter
    public static class SummaryResponse {

        private final Long examId;
        private final Integer roundNumber;
        private final LocalDateTime startedTime;
        private final LocalDateTime completedTime;
        private final boolean beginnerMode;
        // 주제별 연습 모드로 고른 주제의 이름
        private final String topic;
        private final String estimatedLevel;

        @Builder
        public SummaryResponse(Long examId, Integer roundNumber, LocalDateTime startedTime, LocalDateTime completedTime,
                               boolean beginnerMode, String topic, String estimatedLevel) {

            this.examId = examId;
            this.roundNumber = roundNumber;
            this.startedTime = startedTime;
            this.completedTime = completedTime;
            this.beginnerMode = beginnerMode;
            this.topic = topic;
            this.estimatedLevel = estimatedLevel;
        }
    }

    // 회차 전체 피드백: 회차 정보 + 종합 피드백 + 문제별 피드백
    @Getter
    public static class FeedbackResponse {

        private final Long examId;
        private final Integer roundNumber;
        private final LocalDateTime startedTime;
        private final LocalDateTime completedTime;
        private final boolean beginnerMode;
        // 주제별 연습 모드로 고른 주제의 이름
        private final String topic;
        private final String estimatedLevel;
        private final String overallFeedback;
        private final List<AnswerDto.FeedbackResponse> answers;

        @Builder
        public FeedbackResponse(Long examId, Integer roundNumber, LocalDateTime startedTime, LocalDateTime completedTime, boolean beginnerMode,
                                String topic, String estimatedLevel, String overallFeedback, List<AnswerDto.FeedbackResponse> answers) {

            this.examId = examId;
            this.roundNumber = roundNumber;
            this.startedTime = startedTime;
            this.completedTime = completedTime;
            this.beginnerMode = beginnerMode;
            this.topic = topic;
            this.estimatedLevel = estimatedLevel;
            this.overallFeedback = overallFeedback;
            this.answers = answers;
        }
    }
}
