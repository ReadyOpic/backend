package jjs.project.opic.domain;

import jakarta.persistence.*;
import jjs.project.opic.domain.common.BaseEntity;
import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.domain.enums.Status;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Getter
@NoArgsConstructor

@Table(name = "exam", uniqueConstraints = {
        // 같은 사용자에게 같은 회차 번호가 두 번 붙지 않게 DB에서도 막는다 (끝나지 않은 회차는 null이라 상관없음)
        @UniqueConstraint(name = "uk_exam_user_round", columnNames = {"user_id", "round_number"})
})
@Entity
public class Exam extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "exam_id")
    private Long id;

    // 이 회차를 푼 사용자. 로그인 기능 전에 만든 회차는 null이라 아무에게도 보이지 않는다.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    // 회차 번호. 사용자마다 1부터 센다. 종합 피드백까지 끝난 회차에만 부여된다.
    @Column(name = "round_number")
    private Integer roundNumber;

    @Column(name = "completed_time")
    private LocalDateTime completedTime;  // 종료 시각 (반면, createdTime = 시작 시각)

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    // 초보자 모드로 시작한 회차인지
    @Column(name = "beginner_mode", nullable = false, columnDefinition = "TINYINT(1)")
    private boolean beginnerMode;

    // 주제별 연습 모드로 고른 주제들 (ExamTopic 이름을 쉼표로 이은 값). 전체/랜덤으로 시작했으면 null
    @Column(length = 400)
    private String topics;

    @Column(name = "estimated_level", length = 10)
    private String estimatedLevel;

    @Column(name = "overall_feedback", columnDefinition = "TEXT")
    private String overallFeedback;

    @OneToMany(mappedBy = "exam", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orderNumber ASC")
    private List<Question> questions = new ArrayList<>();

    public static Exam start(User user, boolean beginnerMode) {
        return start(user, beginnerMode, null);
    }

    public static Exam start(User user, boolean beginnerMode, List<ExamTopic> topics) {
        Exam exam = new Exam();
        exam.user = user;
        exam.status = Status.IN_PROGRESS;
        exam.beginnerMode = beginnerMode;
        if (topics != null && !topics.isEmpty()) {
            exam.topics = topics.stream().distinct().map(ExamTopic::name).collect(Collectors.joining(","));
        }
        return exam;
    }

    public void addQuestion(int orderNumber, String type, String content, String sampleAnswer) {
        questions.add(new Question(this, orderNumber, type, content, sampleAnswer));
    }

    public void complete(int roundNumber, String estimatedLevel, String overallFeedback) {
        this.roundNumber = roundNumber;
        this.estimatedLevel = estimatedLevel;
        this.overallFeedback = overallFeedback;
        this.completedTime = LocalDateTime.now();
        this.status = Status.COMPLETED;
    }

    // 화면에 보일 주제 이름 (전체/랜덤이면 null)
    // 나중에 ExamTopic에서 없앤 주제는 건너뛴다. 옛 회차 하나 때문에 마이페이지 전체가 안 열리면 안 되기 때문.
    public String getTopicLabel() {
        if (topics == null) {
            return null;
        }
        List<String> names = Arrays.asList(topics.split(","));
        String label = ExamTopic.selectable().stream()
                .filter(topic -> names.contains(topic.name()))
                .sorted(Comparator.comparingInt(topic -> names.indexOf(topic.name())))  // 고른 순서대로
                .map(ExamTopic::getLabel)
                .collect(Collectors.joining(", "));
        return label.isEmpty() ? null : label;
    }

    public boolean isCompleted() {
        return status == Status.COMPLETED;
    }
}
