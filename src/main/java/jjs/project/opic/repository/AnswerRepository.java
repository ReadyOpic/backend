package jjs.project.opic.repository;

import jjs.project.opic.domain.Answer;
import jjs.project.opic.domain.enums.AnswerStatus;
import jjs.project.opic.domain.enums.SessionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AnswerRepository extends JpaRepository<Answer, Long> {

    Optional<Answer> findByQuestionId(Long questionId);

    @Query("select a from Answer a join fetch a.question q where q.session.id = :sessionId order by q.orderNo")
    List<Answer> findAllBySessionId(Long sessionId);

    @Query("select a from Answer a join fetch a.question where a.id = :id")
    Optional<Answer> findWithQuestionById(Long id);

    /** 로그인한 사용자의 답변만 찾는다 (문제별 피드백, 듣기). 문제도 같이 가져온다. */
    @Query("select a from Answer a join fetch a.question q join q.session s where a.id = :id and s.user.id = :userId")
    Optional<Answer> findByIdAndUserId(Long id, Long userId);

    /** 사용자의 특정 상태 회차들에 달린 답변 전부 + 문제 (새로하기 때 회차마다 따로 조회하지 않으려고 한 번에) */
    @Query("select a from Answer a join fetch a.question q join q.session s where s.user.id = :userId and s.status = :status")
    List<Answer> findAllByUserIdAndSessionStatus(Long userId, SessionStatus status);

    long countByQuestionSessionIdAndStatusIn(Long sessionId, Collection<AnswerStatus> statuses);
}
