package jjs.project.opic.repository;

import jakarta.persistence.LockModeType;
import jjs.project.opic.domain.Answer;
import jjs.project.opic.domain.enums.AnswerStatus;
import jjs.project.opic.domain.enums.Status;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AnswerRepository extends JpaRepository<Answer, Long> {

    Optional<Answer> findByQuestionId(Long questionId);

    @Query("select a from Answer a join fetch a.question q where q.exam.id = :examId order by q.orderNumber")
    List<Answer> findAllByExamId(Long examId);

    // 분석 결과를 저장할 때 쓴다. 그 사이 다시 녹음한 내용을 옛 값으로 덮어쓰지 않게 행을 잠근다. (트랜잭션 안에서만 호출)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Answer a join fetch a.question where a.id = :id")
    Optional<Answer> findWithQuestionById(Long id);

    // 같은 문제를 다시 녹음해서 덮어쓸 때. 위와 같은 이유로 행을 잠근다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Answer a where a.question.id = :questionId")
    Optional<Answer> findByQuestionIdForUpdate(Long questionId);

    // 상태가 statuses인 답변을 모두 실패로 바꾼다 (서버를 다시 켰을 때 중단된 분석 정리)
    @Modifying
    @Query("update Answer a set a.status = jjs.project.opic.domain.enums.AnswerStatus.FAILED, a.errorMessage = :message where a.status in :statuses")
    int failAllByStatusIn(Collection<AnswerStatus> statuses, String message);

    // 로그인한 사용자의 답변만 찾는다 (문제별 피드백, 듣기). 문제도 같이 가져온다.
    @Query("select a from Answer a join fetch a.question q join q.exam e where a.id = :id and e.user.id = :userId")
    Optional<Answer> findByIdAndUserId(Long id, Long userId);

    // 사용자의 특정 상태 회차들에 달린 답변 전부 + 문제 (새로하기 때 회차마다 따로 조회하지 않으려고 한 번에)
    @Query("select a from Answer a join fetch a.question q join q.exam e where e.user.id = :userId and e.status = :status")
    List<Answer> findAllByUserIdAndExamStatus(Long userId, Status status);

    long countByQuestionExamIdAndStatusIn(Long examId, Collection<AnswerStatus> statuses);
}
