package jjs.project.opic.repository;

import jjs.project.opic.domain.Sentence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SentenceRepository extends JpaRepository<Sentence, Long> {

    // 로그인한 사용자의 예문만 찾는다
    Optional<Sentence> findByIdAndUserId(Long id, Long userId);

    // 최근에 나온 예문 (새 예문이 겹치지 않게 Gemini에 알려 준다)
    List<Sentence> findTop30ByUserIdOrderByIdDesc(Long userId);
}
