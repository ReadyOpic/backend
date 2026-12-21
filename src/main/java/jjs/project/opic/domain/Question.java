package jjs.project.opic.domain;

import jakarta.persistence.*;
import jjs.project.opic.domain.common.BaseEntity;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor

@Table(name = "question")
@Entity
public class Question extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "question_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exam_id")
    private Exam exam;

    // 1 ~ 10
    @Column(name = "order_number", nullable = false)
    private int orderNumber;

    // 자기소개, 묘사, 경험, 롤플레이 등
    @Column(length = 50)
    private String type;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    // 초보자 모드에서만 채워지는 영어 예시 답안 (약 130단어, 끊어 읽는 곳에 " / " 표시)
    @Column(name = "sample_answer", columnDefinition = "TEXT")
    private String sampleAnswer;

    Question(Exam exam, int orderNumber, String type, String content, String sampleAnswer) {
        this.exam = exam;
        this.orderNumber = orderNumber;
        this.type = type;
        this.content = content;
        this.sampleAnswer = sampleAnswer;
    }
}
