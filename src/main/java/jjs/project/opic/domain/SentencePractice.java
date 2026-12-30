package jjs.project.opic.domain;

import jakarta.persistence.*;
import jjs.project.opic.domain.common.BaseEntity;
import jjs.project.opic.domain.common.Expression;
import jjs.project.opic.domain.enums.ExamTopic;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

// 하루 5문장 연습 한 번 (예문 5개 묶음)
@Getter
@NoArgsConstructor

@Table(name = "sentence_practice")
@Entity
public class SentencePractice extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "sentence_practice_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "beginner_mode", nullable = false, columnDefinition = "TINYINT(1)")
    private boolean beginnerMode;

    // 고른 주제들 (ExamTopic 이름을 쉼표로 이은 값). 고르지 않았으면 null
    @Column(length = 400)
    private String topics;

    @OneToMany(mappedBy = "practice", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Sentence> sentences = new ArrayList<>();

    public static SentencePractice start(User user, boolean beginnerMode, List<ExamTopic> topics) {
        SentencePractice practice = new SentencePractice();
        practice.user = user;
        practice.beginnerMode = beginnerMode;
        practice.topics = ExamTopic.joinNames(topics);
        return practice;
    }

    public void addSentence(String korean, String english, List<String> alternatives,
                            List<Expression> expressions, List<Expression> prepositions) {
        sentences.add(new Sentence(this, korean, english, alternatives, expressions, prepositions));
    }

    public String getTopicLabel() {
        return ExamTopic.toLabel(topics);
    }
}
