package jjs.project.opic.domain;

import jakarta.persistence.*;
import jjs.project.opic.domain.common.BaseEntity;
import jjs.project.opic.domain.common.Expression;
import jjs.project.opic.domain.common.ExpressionListConverter;
import jjs.project.opic.domain.common.WordResult;
import jjs.project.opic.domain.common.WordResultListConverter;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.stream.Stream;

// 문장 연습의 예문 하나와, 가장 최근 녹음의 피드백.
// 다음 연습에서 같은 예문이 또 나오지 않게 녹음하지 않은 예문도 남겨 둔다.
@Getter
@NoArgsConstructor

@Table(name = "sentence")
@Entity
public class Sentence extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "sentence_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    // 이 예문이 나온 연습. 연습 기록 기능 전에 만든 예문은 null이라 마이페이지에 보이지 않는다.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sentence_practice_id")
    private SentencePractice practice;

    // 화면에 보여 주는 한국어 예문
    @Column(nullable = false, columnDefinition = "TEXT")
    private String korean;

    // 정답 영어 문장. 공백으로 나눈 단어 하나가 조각 하나다.
    @Column(nullable = false, columnDefinition = "TEXT")
    private String english;

    // 정답으로 인정하는 다른 어순들 (줄바꿈으로 이은 값). 없으면 null
    @Column(columnDefinition = "TEXT")
    private String alternatives;

    // 알아두면 좋은 표현. 이 기능 전에 만든 예문은 null
    @Convert(converter = ExpressionListConverter.class)
    @Column(columnDefinition = "TEXT")
    private List<Expression> expressions;

    // 핵심 전치사가 왜 그 자리에 있는지. 이 기능 전에 만든 예문은 null
    @Convert(converter = ExpressionListConverter.class)
    @Column(columnDefinition = "TEXT")
    private List<Expression> prepositions;

    // ===== 아래는 피드백을 받은 뒤에만 채워진다 ===== //

    // 저장소(로컬 디스크 / S3)의 키
    @Column(name = "audio_key")
    private String audioKey;

    @Column(name = "content_type", length = 100)
    private String contentType;

    @Column(columnDefinition = "TEXT")
    private String transcript;

    // 단어별 피드백 (정답 문장의 단어 순서)
    @Convert(converter = WordResultListConverter.class)
    @Column(columnDefinition = "TEXT")
    private List<WordResult> words;

    // 문장 전체에 대한 피드백
    @Column(columnDefinition = "TEXT")
    private String feedback;

    Sentence(SentencePractice practice, String korean, String english, List<String> alternatives,
             List<Expression> expressions, List<Expression> prepositions) {
        this.practice = practice;
        this.user = practice.getUser();
        this.korean = korean;
        this.english = english;
        this.alternatives = alternatives.isEmpty() ? null : String.join("\n", alternatives);
        this.expressions = expressions;
        this.prepositions = prepositions;
    }

    public List<String> getAlternatives() {
        return alternatives == null ? List.of() : List.of(alternatives.split("\n"));
    }

    public List<Expression> getExpressions() {
        return expressions == null ? List.of() : expressions;
    }

    public List<Expression> getPrepositions() {
        return prepositions == null ? List.of() : prepositions;
    }

    // 정답 문장이거나 인정하는 다른 어순인지
    public boolean isAnswer(String sentence) {
        return Stream.concat(Stream.of(english), getAlternatives().stream()).anyMatch(sentence::equals);
    }

    // 다시 녹음하면 이전 녹음과 피드백을 덮어쓴다
    public void applyFeedback(String audioKey, String contentType, String transcript, List<WordResult> words, String feedback) {
        this.audioKey = audioKey;
        this.contentType = contentType;
        this.transcript = transcript;
        this.words = words;
        this.feedback = feedback;
    }

    public boolean isRecorded() {
        return audioKey != null;
    }
}
