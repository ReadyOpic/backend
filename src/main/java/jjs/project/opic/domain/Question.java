package jjs.project.opic.domain;

import jakarta.persistence.*;
import jjs.project.opic.domain.common.BaseEntity;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor
public class Question extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id")
    private ExamSession session;

    /** 1 ~ 10 */
    @Column(nullable = false)
    private int orderNo;

    /** 자기소개, 묘사, 경험, 롤플레이 등 */
    @Column(length = 50)
    private String type;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    /** 초보자 모드에서만 채워지는 영어 예시 답안 (약 130단어, 끊어 읽는 곳에 " / " 표시) */
    @Column(columnDefinition = "TEXT")
    private String sampleAnswer;

    Question(ExamSession session, int orderNo, String type, String content, String sampleAnswer) {
        this.session = session;
        this.orderNo = orderNo;
        this.type = type;
        this.content = content;
        this.sampleAnswer = sampleAnswer;
    }
}
