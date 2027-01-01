package jjs.project.opic.repository;

import jjs.project.opic.domain.Sentence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface SentenceRepository extends JpaRepository<Sentence, Long> {

    // 로그인한 사용자의 예문만 찾는다
    Optional<Sentence> findByIdAndUserId(Long id, Long userId);

    // 새 녹음으로 바꿀 때. 동시에 올라온 요청을 한 줄로 세우려고 행을 잠근다. (트랜잭션 안에서만 호출)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sentence s where s.id = :id and s.user.id = :userId")
    Optional<Sentence> findByIdAndUserIdForUpdate(Long id, Long userId);

    // 최근에 나온 예문 (새 예문이 겹치지 않게 Gemini에 알려 준다)
    List<Sentence> findTop30ByUserIdOrderByIdDesc(Long userId);
}
