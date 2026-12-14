package jjs.project.opic.repository;

import jjs.project.opic.domain.Question;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface QuestionRepository extends JpaRepository<Question, Long> {

    Optional<Question> findByIdAndSessionId(Long id, Long sessionId);
}
