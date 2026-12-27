package jjs.project.opic.repository;

import jjs.project.opic.domain.MistakeNote;
import jjs.project.opic.domain.enums.HighlightType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MistakeNoteRepository extends JpaRepository<MistakeNote, Long> {

    // 로그인한 사용자의 오답노트만 찾는다
    Optional<MistakeNote> findByIdAndUserId(Long id, Long userId);

    // 외운 표현까지 전부 (시험을 끝낼 때 같은 표현이 이미 있는지 찾으려고 한 번에 읽는다)
    List<MistakeNote> findAllByUserId(Long userId);

    // 아직 외우지 않은 표현, 자주 틀린 순 (type이 null이면 전체). 문제도 같이 가져온다.
    @Query("select m from MistakeNote m join fetch m.question " +
            "where m.user.id = :userId and m.memorized = false and (:type is null or m.type = :type) " +
            "order by m.mistakeCount desc, m.id desc")
    List<MistakeNote> findAllToReview(Long userId, HighlightType type);
}
