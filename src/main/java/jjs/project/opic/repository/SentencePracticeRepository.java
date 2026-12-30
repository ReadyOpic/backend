package jjs.project.opic.repository;

import jjs.project.opic.domain.SentencePractice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface SentencePracticeRepository extends JpaRepository<SentencePractice, Long> {

    // 마이페이지 목록: 한 문장이라도 피드백을 받은 연습 (최신순). 예문도 같이 가져온다.
    @Query("select p from SentencePractice p join fetch p.sentences where p.user.id = :userId " +
            "and exists (select 1 from Sentence s where s.practice = p and s.audioKey is not null) order by p.id desc")
    List<SentencePractice> findRecordedByUserId(Long userId);

    // 연습 상세. 로그인한 사용자의 연습만 찾는다.
    @Query("select p from SentencePractice p join fetch p.sentences where p.id = :id and p.user.id = :userId")
    Optional<SentencePractice> findWithSentencesByIdAndUserId(Long id, Long userId);
}
