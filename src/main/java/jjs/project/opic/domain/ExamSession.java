package jjs.project.opic.domain;

import jakarta.persistence.*;
import jjs.project.opic.domain.common.BaseEntity;
import jjs.project.opic.domain.enums.SessionStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@NoArgsConstructor
@Table(uniqueConstraints = {
        // 같은 사용자에게 같은 회차 번호가 두 번 붙지 않게 DB에서도 막는다 (끝나지 않은 회차는 null이라 상관없음)
        @UniqueConstraint(name = "uk_exam_session_user_round", columnNames = {"user_id", "round_no"})
})
public class ExamSession extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 이 회차를 푼 사용자. 로그인 기능 전에 만든 회차는 null이라 아무에게도 보이지 않는다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    /** 회차 번호. 사용자마다 1부터 센다. 종합 피드백까지 끝난 회차에만 부여된다. */
    private Integer roundNo;

    private LocalDateTime completedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SessionStatus status;

    /** 초보자 모드로 시작한 회차인지 */
    @Column(nullable = false)
    private boolean beginnerMode;

    @Column(length = 10)
    private String estimatedLevel;

    @Column(columnDefinition = "TEXT")
    private String overallFeedback;

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orderNo ASC")
    private List<Question> questions = new ArrayList<>();

    public static ExamSession start(User user, boolean beginnerMode) {
        ExamSession session = new ExamSession();
        session.user = user;
        session.status = SessionStatus.IN_PROGRESS;
        session.beginnerMode = beginnerMode;
        return session;
    }

    public void addQuestion(int orderNo, String type, String content, String sampleAnswer) {
        questions.add(new Question(this, orderNo, type, content, sampleAnswer));
    }

    public void complete(int roundNo, String estimatedLevel, String overallFeedback) {
        this.roundNo = roundNo;
        this.estimatedLevel = estimatedLevel;
        this.overallFeedback = overallFeedback;
        this.completedAt = LocalDateTime.now();
        this.status = SessionStatus.COMPLETED;
    }

    public boolean isCompleted() {
        return status == SessionStatus.COMPLETED;
    }
}
