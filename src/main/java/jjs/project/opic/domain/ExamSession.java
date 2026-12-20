package jjs.project.opic.domain;

import jakarta.persistence.*;
import jjs.project.opic.domain.common.BaseEntity;
import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.domain.enums.SessionStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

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

    /** 주제별 연습 모드로 고른 주제들 (ExamTopic 이름을 쉼표로 이은 값). 전체/랜덤으로 시작했으면 null */
    @Column(length = 400)
    private String topics;

    @Column(length = 10)
    private String estimatedLevel;

    @Column(columnDefinition = "TEXT")
    private String overallFeedback;

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orderNo ASC")
    private List<Question> questions = new ArrayList<>();

    public static ExamSession start(User user, boolean beginnerMode) {
        return start(user, beginnerMode, null);
    }

    public static ExamSession start(User user, boolean beginnerMode, List<ExamTopic> topics) {
        ExamSession session = new ExamSession();
        session.user = user;
        session.status = SessionStatus.IN_PROGRESS;
        session.beginnerMode = beginnerMode;
        if (topics != null && !topics.isEmpty()) {
            session.topics = topics.stream().distinct().map(ExamTopic::name).collect(Collectors.joining(","));
        }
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

    /** 화면에 보일 주제 이름 (전체/랜덤이면 null) */
    public String getTopicLabel() {
        if (topics == null) {
            return null;
        }
        return Arrays.stream(topics.split(","))
                .map(name -> ExamTopic.valueOf(name).getLabel())
                .collect(Collectors.joining(", "));
    }

    public boolean isCompleted() {
        return status == SessionStatus.COMPLETED;
    }
}
