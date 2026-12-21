package jjs.project.opic.repository;

import jakarta.persistence.LockModeType;
import jjs.project.opic.domain.Exam;
import jjs.project.opic.domain.enums.Status;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ExamRepository extends JpaRepository<Exam, Long> {

    // 로그인한 사용자의 회차만 찾는다. 남의 회차는 없는 것처럼 보인다.
    Optional<Exam> findByIdAndUserId(Long id, Long userId);

    // ========== fetch join (N+1 방지) ========== //
    // questions는 LAZY라서 그냥 읽으면 회차를 읽은 뒤 문제 목록 SELECT가 한 번 더 나간다.
    // 회차를 여러 개 읽고 각각 문제를 꺼내면 회차 수만큼 SELECT가 더 나간다 (N+1).
    // 아래 쿼리는 회차와 문제를 JOIN 한 번으로 같이 가져온다.
    // Hibernate 6부터는 컬렉션 fetch join으로 중복된 회차 행을 알아서 하나로 합쳐 주므로 distinct를 쓰지 않는다.
    // 주의: 컬렉션(List) fetch join은 쿼리 하나에 하나만 (둘 이상이면 MultipleBagFetchException),
    //       페이징(findFirst, Pageable)과 같이 쓰지 않는다 (DB가 아니라 메모리에서 잘라서 경고가 난다).

    // 회차 + 문제 (피드백 화면, 회차 상세)
    @Query("select e from Exam e left join fetch e.questions where e.id = :id and e.user.id = :userId")
    Optional<Exam> findWithQuestionsByIdAndUserId(Long id, Long userId);

    // 회차 + 문제 (종합 피드백 리포트 만들 때)
    @Query("select e from Exam e left join fetch e.questions where e.id = :id")
    Optional<Exam> findWithQuestionsById(Long id);

    // 회차 여러 개 + 각 회차의 문제 (새로하기 때 지운다. 문제는 cascade로 같이 지워지므로 미리 읽어 둔다)
    @Query("select e from Exam e left join fetch e.questions where e.user.id = :userId and e.status = :status")
    List<Exam> findWithQuestionsByUserIdAndStatus(Long userId, Status status);

    List<Exam> findByUserIdAndStatusOrderByRoundNumberDesc(Long userId, Status status);

    // 끝내지 않은 회차 중 가장 최근 것 (이어하기). findFirst는 limit 1이라 컬렉션 fetch join을 붙이지 않는다.
    Optional<Exam> findFirstByUserIdAndStatusOrderByIdDesc(Long userId, Status status);

    // 끝내기 직전에 회차 행을 잠그고 다시 읽는다. 다른 요청이 먼저 끝냈는지 최신 상태로 확인하려는 것.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Exam e where e.id = :id")
    Optional<Exam> findByIdForUpdate(Long id);

    // 사용자의 가장 큰 회차 번호 (없으면 0)
    @Query("select coalesce(max(e.roundNumber), 0) from Exam e where e.user.id = :userId")
    int findMaxRoundNumberByUserId(Long userId);
}
