package jjs.project.opic.service.impl;

import jjs.project.opic.domain.Answer;
import jjs.project.opic.domain.enums.AnswerStatus;
import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.domain.enums.SessionStatus;
import jjs.project.opic.domain.ExamSession;
import jjs.project.opic.domain.Question;
import jjs.project.opic.domain.User;
import jjs.project.opic.dto.AnswerFeedbackDto;
import jjs.project.opic.dto.AnswerUploadResponse;
import jjs.project.opic.dto.ExamStartResponse;
import jjs.project.opic.dto.GeneratedQuestion;
import jjs.project.opic.dto.OverallFeedback;
import jjs.project.opic.dto.QuestionDto;
import jjs.project.opic.dto.SessionFeedbackResponse;
import jjs.project.opic.dto.TopicDto;
import jjs.project.opic.dto.UnfinishedExamResponse;
import jjs.project.opic.exception.BadRequestException;
import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.repository.AnswerRepository;
import jjs.project.opic.repository.ExamSessionRepository;
import jjs.project.opic.repository.QuestionRepository;
import jjs.project.opic.repository.UserRepository;
import jjs.project.opic.service.AnswerAnalysisService;
import jjs.project.opic.service.AudioStorageService;
import jjs.project.opic.service.ExamService;
import jjs.project.opic.service.GeminiService;
import jjs.project.opic.service.UserService;
import jjs.project.opic.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExamServiceImpl implements ExamService {

    static final int QUESTION_COUNT = 10;
    private static final Duration ANALYSIS_WAIT_TIMEOUT = Duration.ofMinutes(3);

    private final ExamSessionRepository sessionRepository;
    private final QuestionRepository questionRepository;
    private final AnswerRepository answerRepository;
    private final AudioStorageService audioStorageService;
    private final GeminiService geminiService;
    private final AnswerAnalysisService answerAnalysisService;
    private final FeedbackAssembler feedbackAssembler;
    private final UserService userService;
    private final UserRepository userRepository;
    private final TransactionTemplate tx;

    // NOT_SUPPORTED: Gemini 호출(수 초~수십 초) 동안 DB 연결을 붙잡지 않으려고 트랜잭션 없이 실행한다.
    // DB 저장이 여러 번 필요한 곳은 tx(TransactionTemplate)로 그 부분만 짧게 묶는다.

    @Value("${exam.analysis-poll-interval-ms:1000}")
    private long pollIntervalMs = 1000;

    // 시험 시작: Gemini로 문제 10개를 만들고 새 회차로 저장
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public ExamStartResponse startExam(boolean beginnerMode, List<ExamTopic> topics) {
        User user = userService.findLoginUser();  // Gemini 호출 전에 로그인 사용자부터 확인
        List<GeneratedQuestion> generated = geminiService.generateQuestions(QUESTION_COUNT, beginnerMode, topics);

        ExamSession session = ExamSession.start(user, beginnerMode, topics);
        for (int i = 0; i < generated.size(); i++) {
            GeneratedQuestion q = generated.get(i);
            session.addQuestion(i + 1, q.getType(), q.getContent(),
                    beginnerMode ? q.getSampleAnswer() : null);
        }
        sessionRepository.save(session);

        List<QuestionDto> questions = session.getQuestions().stream().map(QuestionDto::from).toList();
        return new ExamStartResponse(session.getId(), session.isBeginnerMode(), session.getTopicLabel(), questions);
    }

    // 주제별 연습 모드에서 고를 수 있는 주제 목록
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public List<TopicDto> getTopics() {
        return ExamTopic.selectable().stream().map(TopicDto::from).toList();
    }

    // 답변 녹음 업로드: 파일 저장 후 백그라운드 분석 시작
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public AnswerUploadResponse submitAnswer(Long sessionId, Long questionId, MultipartFile audio) {
        if (audio == null || audio.isEmpty()) {
            throw new BadRequestException("녹음 파일이 비어 있습니다.");
        }
        String contentType = normalizeContentType(audio.getContentType());
        if (!contentType.startsWith("audio/")) {
            throw new BadRequestException("오디오 파일만 업로드할 수 있습니다: " + contentType);
        }
        ExamSession session = findMySession(sessionId);
        if (session.isCompleted()) {
            throw new BadRequestException("이미 끝난 회차입니다.");
        }
        Question question = questionRepository.findByIdAndSessionId(questionId, sessionId)
                .orElseThrow(() -> new NotFoundException("문제가 없습니다: " + questionId));

        String key = "sessions/%d/q%02d-%s%s".formatted(sessionId, question.getOrderNo(),
                UUID.randomUUID(), extension(contentType));
        audioStorageService.store(readBytes(audio), key);

        // 같은 문제를 다시 녹음했다면 기존 답변을 덮어씀
        Optional<Answer> existing = answerRepository.findByQuestionId(questionId);
        Answer answer;
        if (existing.isPresent()) {
            answer = existing.get();
            String oldKey = answer.getAudioKey();
            answer.replaceAudio(key, contentType);
            answer = answerRepository.save(answer);
            deleteQuietly(oldKey);
        } else {
            answer = answerRepository.save(Answer.record(question, key, contentType));
        }

        // 저장이 끝난 뒤에 분석 시작 (트랜잭션이 없어서 위 save가 이미 DB에 반영된 상태)
        answerAnalysisService.analyzeAsync(answer.getId());
        return new AnswerUploadResponse(answer.getId(), questionId, AnswerStatus.UPLOADED);
    }

    // 시험 종료: 남은 분석을 기다린 뒤 종합 피드백을 만들고 회차 번호를 매김
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public SessionFeedbackResponse completeExam(Long sessionId) {
        Long userId = SecurityUtil.getCurrentMemberId();
        ExamSession session = findMySession(sessionId);
        if (session.isCompleted()) {
            return getFeedback(sessionId);
        }

        waitForPendingAnalyses(sessionId);
        retryFailedAnalyses(sessionId);

        List<Answer> answers = answerRepository.findAllBySessionId(sessionId);
        if (answers.stream().noneMatch(a -> a.getStatus() == AnswerStatus.DONE)) {
            throw new BadRequestException("분석이 끝난 답변이 없습니다. 녹음 후 다시 시도해 주세요.");
        }

        OverallFeedback overall = geminiService.summarize(buildReport(sessionId, answers), session.isBeginnerMode());

        assignRoundNo(userId, sessionId, overall);
        return getFeedback(sessionId);
    }

    // 회차 피드백 조회
    @Transactional(readOnly = true)
    @Override
    public SessionFeedbackResponse getFeedback(Long sessionId) {
        return tx.execute(status -> feedbackAssembler.assemble(findMySessionWithQuestions(sessionId)));
    }

    // 답변 1개의 피드백 조회 (시험 중 "문제마다 피드백" 스위치가 켜져 있을 때 화면이 분석이 끝날 때까지 반복 조회)
    // 분석은 업로드할 때 이미 백그라운드에서 돌고 있으므로 여기서는 Gemini를 부르지 않고 DB만 읽는다.
    @Transactional(readOnly = true)
    @Override
    public AnswerFeedbackDto getAnswerFeedback(Long answerId) {
        Answer answer = answerRepository.findByIdAndUserId(answerId, SecurityUtil.getCurrentMemberId())
                .orElseThrow(() -> new NotFoundException("답변이 없습니다: " + answerId));
        return feedbackAssembler.assemble(answer);
    }

    // 이어하기 확인: 끝내지 않은 가장 최근 회차와 다음에 풀 문제 위치 (없으면 null)
    @Transactional(readOnly = true)
    @Override
    public UnfinishedExamResponse getUnfinishedExam() {
        Long userId = SecurityUtil.getCurrentMemberId();
        return sessionRepository.findFirstByUserIdAndStatusOrderByIdDesc(userId, SessionStatus.IN_PROGRESS)
                .map(this::toUnfinishedExam)
                .orElse(null);
    }

    // 새로 하기: 끝내지 않은 회차를 문제, 답변까지 DB에서 지우고, 커밋된 뒤 녹음 파일도 지움
    // 로그인한 사용자의 회차만 지운다. 끝낸 회차(마이페이지에 보이는 회차)는 건드리지 않는다.
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public void deleteUnfinishedExams() {
        Long userId = SecurityUtil.getCurrentMemberId();
        List<String> audioKeys = tx.execute(status -> {
            // 회차마다 답변을 따로 조회하면 회차 수만큼 SELECT가 늘어나므로(N+1) 답변, 회차+문제를 각각 한 번에 읽는다
            List<Answer> answers = answerRepository.findAllByUserIdAndSessionStatus(userId, SessionStatus.IN_PROGRESS);
            List<ExamSession> sessions = sessionRepository.findWithQuestionsByUserIdAndStatus(userId, SessionStatus.IN_PROGRESS);
            List<String> keys = answers.stream().map(Answer::getAudioKey).toList();
            answerRepository.deleteAll(answers);   // 답변이 문제를 가리키므로 답변부터 지운다
            sessionRepository.deleteAll(sessions); // 문제는 회차와 함께 지워진다 (cascade, 이미 읽어 둬서 추가 SELECT 없음)
            return keys;
        });
        audioKeys.forEach(this::deleteQuietly);
    }

    // ========== 유틸성 메소드 ========== //

    // 이어하기 정보: 마지막으로 녹음한 문제의 다음 문제부터 시작 (건너뛴 문제는 다시 묻지 않음)
    private UnfinishedExamResponse toUnfinishedExam(ExamSession session) {
        List<Answer> answers = answerRepository.findAllBySessionId(session.getId());
        int startIndex = answers.stream()
                .mapToInt(a -> a.getQuestion().getOrderNo())
                .max()
                .orElse(0);  // orderNo는 1부터라서 "마지막 답변 번호"가 곧 다음 문제의 0부터 센 위치
        List<QuestionDto> questions = session.getQuestions().stream().map(QuestionDto::from).toList();
        return new UnfinishedExamResponse(session.getId(), session.isBeginnerMode(), session.getTopicLabel(), questions,
                answers.size(), startIndex);
    }

    // 로그인한 사용자의 회차만 찾음 (남의 회차는 404)
    private ExamSession findMySession(Long sessionId) {
        return sessionRepository.findByIdAndUserId(sessionId, SecurityUtil.getCurrentMemberId())
                .orElseThrow(() -> new NotFoundException("회차가 없습니다: " + sessionId));
    }

    // 로그인한 사용자의 회차 + 문제를 한 번에 찾음 (피드백 조립용)
    private ExamSession findMySessionWithQuestions(Long sessionId) {
        return sessionRepository.findWithQuestionsByIdAndUserId(sessionId, SecurityUtil.getCurrentMemberId())
                .orElseThrow(() -> new NotFoundException("회차가 없습니다: " + sessionId));
    }

    // 회차 번호를 매기고 회차를 끝냄.
    // 같은 사용자의 끝내기 요청이 동시에 와도 번호가 겹치지 않도록 사용자 행을 잠가(SELECT ... FOR UPDATE) 한 줄로 세운다.
    // 잠금을 얻은 뒤 회차를 다시 읽으므로, 같은 회차를 두 번 끝내는 경우도 뒤에 온 요청은 아무것도 하지 않는다.
    private void assignRoundNo(Long userId, Long sessionId, OverallFeedback overall) {
        tx.executeWithoutResult(status -> {
            userRepository.findByIdForUpdate(userId)
                    .orElseThrow(() -> new NotFoundException("사용자가 없습니다: " + userId));
            ExamSession s = sessionRepository.findByIdForUpdate(sessionId).orElseThrow();
            if (s.isCompleted()) {
                return;
            }
            int roundNo = sessionRepository.findMaxRoundNoByUserId(userId) + 1;
            s.complete(roundNo, overall.getEstimatedLevel(), overall.getFeedback());
        });
    }

    // 분석이 끝날 때까지 최대 3분 기다림
    private void waitForPendingAnalyses(Long sessionId) {
        EnumSet<AnswerStatus> pending = EnumSet.of(AnswerStatus.UPLOADED, AnswerStatus.ANALYZING);
        long deadline = System.currentTimeMillis() + ANALYSIS_WAIT_TIMEOUT.toMillis();
        while (answerRepository.countByQuestionSessionIdAndStatusIn(sessionId, pending) > 0) {
            if (System.currentTimeMillis() > deadline) {
                log.warn("Session {}: analyses still pending after {}", sessionId, ANALYSIS_WAIT_TIMEOUT);
                return;
            }
            try {
                Thread.sleep(pollIntervalMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    // 실패한 분석을 한 번 더 시도
    private void retryFailedAnalyses(Long sessionId) {
        answerRepository.findAllBySessionId(sessionId).stream()
                .filter(a -> a.getStatus() == AnswerStatus.FAILED)
                .forEach(a -> answerAnalysisService.analyze(a.getId()));
    }

    // 종합 피드백용으로 문제별 결과를 텍스트 하나로 합침 (오디오는 다시 보내지 않음)
    String buildReport(Long sessionId, List<Answer> answers) {
        List<Question> questions = tx.execute(status -> {
            List<Question> qs = sessionRepository.findWithQuestionsById(sessionId).orElseThrow().getQuestions();
            return List.copyOf(qs);
        });
        StringBuilder sb = new StringBuilder();
        for (Question q : questions) {
            sb.append("### Q").append(q.getOrderNo()).append(" [").append(q.getType()).append("] ")
                    .append(q.getContent()).append('\n');
            Answer a = answers.stream()
                    .filter(x -> x.getQuestion().getId().equals(q.getId()))
                    .findFirst().orElse(null);
            if (q.getSampleAnswer() != null) {
                sb.append("Model answer: ").append(q.getSampleAnswer()).append('\n');
            }
            if (a == null) {
                sb.append("(no answer)\n\n");
            } else if (a.getStatus() != AnswerStatus.DONE) {
                sb.append("(analysis failed)\n\n");
            } else {
                sb.append("Transcript: ").append(a.getTranscript()).append('\n')
                        .append("Score: ").append(a.getScore()).append('\n');
                if (a.getGrammarFeedback() != null) {
                    sb.append("Grammar feedback: ").append(a.getGrammarFeedback()).append('\n');
                }
                sb.append("Delivery feedback: ").append(a.getDeliveryFeedback()).append('\n');
                if (a.getPauseFeedback() != null) {
                    sb.append("Pause / phrasing feedback: ").append(a.getPauseFeedback()).append('\n');
                }
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    // "Audio/WebM; codecs=opus" -> "audio/webm"
    private static String normalizeContentType(String contentType) {
        if (contentType == null) {
            return "application/octet-stream";
        }
        int semicolon = contentType.indexOf(';');
        return (semicolon >= 0 ? contentType.substring(0, semicolon) : contentType).trim().toLowerCase();
    }

    // 오디오 타입에 맞는 파일 확장자
    private static String extension(String contentType) {
        return switch (contentType) {
            case "audio/wav", "audio/x-wav", "audio/wave" -> ".wav";
            case "audio/webm" -> ".webm";
            case "audio/ogg" -> ".ogg";
            case "audio/mpeg", "audio/mp3" -> ".mp3";
            case "audio/mp4", "audio/aac" -> ".m4a";
            default -> ".bin";
        };
    }

    private static byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void deleteQuietly(String key) {
        try {
            audioStorageService.delete(key);
        } catch (RuntimeException e) {
            log.warn("Could not delete old audio {}", key, e);
        }
    }
}
