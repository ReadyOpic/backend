package jjs.project.opic.domain;

import jakarta.persistence.*;
import jjs.project.opic.domain.common.BaseEntity;
import jjs.project.opic.domain.common.Highlight;
import jjs.project.opic.domain.enums.HighlightType;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

// 오답노트의 표현 하나. 시험을 끝낼 때 답변의 하이라이트(시제, 단복수, 어색한 표현)로 만든다.
// @DynamicUpdate: 바뀐 컬럼만 UPDATE한다. 복습 기록과 "외웠어요"가 겹쳐도 서로의 값을 옛 값으로 덮어쓰지 않는다.
@Getter
@NoArgsConstructor

@DynamicUpdate
@Table(name = "mistake_note")
@Entity
public class MistakeNote extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "mistake_note_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    // 가장 최근에 이 표현을 틀린 문제
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id")
    private Question question;

    // VARCHAR로 고정한다. MySQL ENUM으로 만들면 유형이 늘어날 때 ddl-auto=update가 컬럼을 고쳐 주지 않는다.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private HighlightType type;

    // 내가 말한 원래 표현
    @Column(nullable = false, columnDefinition = "TEXT")
    private String original;

    // 고친 표현
    @Column(nullable = false, columnDefinition = "TEXT")
    private String correction;

    // 짧은 설명 (한국어)
    @Column(columnDefinition = "TEXT")
    private String explanation;

    // 원래 표현이 들어 있던 문장 (가장 최근 것)
    @Column(nullable = false, columnDefinition = "TEXT")
    private String sentence;

    @Column(name = "mistake_count", nullable = false)
    private int mistakeCount;  // 틀린 횟수

    @Column(name = "review_count", nullable = false)
    private int reviewCount;  // 카드를 뒤집어 복습한 횟수

    // 외웠는지 여부. true면 목록과 복습에서 빠진다.
    @Column(nullable = false, columnDefinition = "TINYINT(1)")
    private boolean memorized;

    public static MistakeNote create(User user, Question question, Highlight highlight, String original, String sentence) {
        MistakeNote mistakeNote = new MistakeNote();
        mistakeNote.user = user;
        mistakeNote.original = original;
        mistakeNote.correction = highlight.getCorrection();
        mistakeNote.addMistake(question, highlight, sentence);
        return mistakeNote;
    }

    // 틀릴 때마다 횟수를 늘리고 유형, 설명, 문장을 최근 것으로 바꾼다. 외운 표현이었다면 다시 목록에 올라온다.
    public void addMistake(Question question, Highlight highlight, String sentence) {
        this.question = question;
        this.type = highlight.getType();
        this.explanation = highlight.getExplanation();
        this.sentence = sentence;
        this.mistakeCount++;
        this.memorized = false;
    }

    public void review() {
        this.reviewCount++;
    }

    public void memorize() {
        this.memorized = true;
    }
}
