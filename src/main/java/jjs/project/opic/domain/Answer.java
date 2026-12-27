package jjs.project.opic.domain;

import jakarta.persistence.*;
import jjs.project.opic.domain.common.BaseEntity;
import jjs.project.opic.domain.common.Highlight;
import jjs.project.opic.domain.common.HighlightListConverter;
import jjs.project.opic.domain.enums.AnswerStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@NoArgsConstructor

@Table(name = "answer")
@Entity
public class Answer extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "answer_id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", unique = true)
    private Question question;

    // 저장소(로컬 디스크 / S3)의 키. 음성 파일 자체는 DB에 넣지 않는다.
    @Column(name = "audio_key", nullable = false)
    private String audioKey;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "recorded_time", nullable = false)
    private LocalDateTime recordedTime;  // 녹음 시각

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AnswerStatus status;

    @Column(columnDefinition = "TEXT")
    private String transcript;

    @Column(name = "grammar_feedback", columnDefinition = "TEXT")
    private String grammarFeedback;

    // 발음, 톤, 속도, 유창성 피드백
    @Column(name = "delivery_feedback", columnDefinition = "TEXT")
    private String deliveryFeedback;

    // 초보자 모드: 어디서 끊어 읽고 쉬어야 자연스러운지에 대한 피드백
    @Column(name = "pause_feedback", columnDefinition = "TEXT")
    private String pauseFeedback;

    // 내 답변을 다듬은 모범 답안
    @Column(name = "improved_answer", columnDefinition = "TEXT")
    private String improvedAnswer;

    // 원문에서 색으로 표시할 부분 (시제, 단복수, 어색한 표현). 이 기능 전에 분석한 답변과 초보자 모드는 비어 있다.
    @Convert(converter = HighlightListConverter.class)
    @Column(columnDefinition = "TEXT")
    private List<Highlight> highlights;

    private Integer score;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    public static Answer record(Question question, String audioKey, String contentType) {
        Answer answer = new Answer();
        answer.question = question;
        answer.replaceAudio(audioKey, contentType);
        return answer;
    }

    // 같은 문제를 다시 녹음했을 때: 이전 분석 결과는 버린다.
    public void replaceAudio(String audioKey, String contentType) {
        this.audioKey = audioKey;
        this.contentType = contentType;
        this.recordedTime = LocalDateTime.now();
        this.status = AnswerStatus.UPLOADED;
        this.transcript = null;
        this.grammarFeedback = null;
        this.deliveryFeedback = null;
        this.pauseFeedback = null;
        this.improvedAnswer = null;
        this.highlights = null;
        this.score = null;
        this.errorMessage = null;
    }

    public void startAnalysis() {
        this.status = AnswerStatus.ANALYZING;
    }

    public void applyAnalysis(String transcript, String grammarFeedback, String deliveryFeedback, String pauseFeedback, String improvedAnswer,
                              List<Highlight> highlights, Integer score) {
        this.transcript = transcript;
        this.grammarFeedback = grammarFeedback;
        this.deliveryFeedback = deliveryFeedback;
        this.pauseFeedback = pauseFeedback;
        this.improvedAnswer = improvedAnswer;
        this.highlights = highlights;
        this.score = score == null ? null : Math.clamp(score, 0, 100);
        this.errorMessage = null;
        this.status = AnswerStatus.DONE;
    }

    public void failAnalysis(String message) {
        this.errorMessage = message == null ? "unknown error"
                : message.substring(0, Math.min(message.length(), 500));
        this.status = AnswerStatus.FAILED;
    }
}
