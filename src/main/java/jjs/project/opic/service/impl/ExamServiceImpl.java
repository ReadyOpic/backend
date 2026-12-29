package jjs.project.opic.service.impl;

import jjs.project.opic.domain.Answer;
import jjs.project.opic.domain.enums.AnswerStatus;
import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.domain.enums.Status;
import jjs.project.opic.domain.Exam;
import jjs.project.opic.domain.Question;
import jjs.project.opic.domain.User;
import jjs.project.opic.dto.AnswerDto;
import jjs.project.opic.dto.ExamDto;
import jjs.project.opic.dto.GeminiDto;
import jjs.project.opic.dto.QuestionDto;
import jjs.project.opic.exception.BadRequestException;
import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.repository.AnswerRepository;
import jjs.project.opic.repository.ExamRepository;
import jjs.project.opic.repository.QuestionRepository;
import jjs.project.opic.repository.UserRepository;
import jjs.project.opic.service.AnswerAnalysisService;
import jjs.project.opic.service.AudioStorageService;
import jjs.project.opic.service.ExamService;
import jjs.project.opic.service.GeminiService;
import jjs.project.opic.service.MistakeNoteService;
import jjs.project.opic.service.UserService;
import jjs.project.opic.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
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
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExamServiceImpl implements ExamService {

    static final int QUESTION_COUNT = 10;
    private static final int CONTENT_TYPE_MAX_LENGTH = 100;
    private static final Pattern LEVEL_PATTERN = Pattern.compile("\\b(NL|NM|NH|IL|IM[1-3]?|IH|AL)\\b", Pattern.CASE_INSENSITIVE);
    private static final Duration ANALYSIS_WAIT_TIMEOUT = Duration.ofMinutes(3);

    private final ExamRepository examRepository;
    private final QuestionRepository questionRepository;
    private final AnswerRepository answerRepository;
    private final AudioStorageService audioStorageService;
    private final GeminiService geminiService;
    private final AnswerAnalysisService answerAnalysisService;
    private final FeedbackAssembler feedbackAssembler;
    private final MistakeNoteService mistakeNoteService;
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
    public ExamDto.StartResponse startExam(boolean beginnerMode, List<ExamTopic> topics) {
        List<ExamTopic> selected = topics == null ? null : topics.stream().filter(Objects::nonNull).toList();
        User user = userService.findLoginUser();  // Gemini 호출 전에 로그인 사용자부터 확인
        List<GeminiDto.GeneratedQuestion> generated = geminiService.generateQuestions(QUESTION_COUNT, beginnerMode, selected);

        Exam exam = Exam.start(user, beginnerMode, selected);
        for (int i = 0; i < generated.size(); i++) {
            GeminiDto.GeneratedQuestion q = generated.get(i);
            exam.addQuestion(i + 1, q.getType(), q.getContent(),
                    beginnerMode ? q.getSampleAnswer() : null);
        }
        examRepository.save(exam);

        List<QuestionDto.Response> questions = exam.getQuestions().stream().map(QuestionDto.Response::from).toList();
        return new ExamDto.StartResponse(exam.getId(), exam.isBeginnerMode(), exam.getTopicLabel(), questions);
    }

    // 주제별 연습 모드에서 고를 수 있는 주제 목록
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public List<ExamDto.TopicResponse> getTopics() {
        return ExamTopic.selectable().stream().map(ExamDto.TopicResponse::from).toList();
    }

    // 답변 녹음 업로드: 파일 저장 후 백그라운드 분석 시작
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public AnswerDto.UploadResponse submitAnswer(Long examId, Long questionId, MultipartFile audio) {
        if (audio == null || audio.isEmpty()) {
            throw new BadRequestException("녹음 파일이 비어 있습니다.");
        }
        String contentType = normalizeContentType(audio.getContentType());
        if (!isAudioType(contentType)) {
            throw new BadRequestException("오디오 파일만 업로드할 수 있습니다: " + contentType);
        }
        Exam exam = findMyExam(examId);
        if (exam.isCompleted()) {
            throw new BadRequestException("이미 끝난 회차입니다.");
        }
        Question question = questionRepository.findByIdAndExamId(questionId, examId)
                .orElseThrow(() -> new NotFoundException("문제가 없습니다: " + questionId));

        String key = "exams/%d/q%02d-%s%s".formatted(examId, question.getOrderNumber(),
                UUID.randomUUID(), extension(contentType));
        audioStorageService.store(readBytes(audio), key);

        Answer answer = saveAnswer(question, key, contentType);

        // 저장이 끝난 뒤에 분석 시작 (트랜잭션이 없어서 위 save가 이미 DB에 반영된 상태)
        startAnalysis(answer);
        return new AnswerDto.UploadResponse(answer.getId(), questionId, answer.getStatus());
    }

    // 시험 종료: 남은 분석을 기다린 뒤 종합 피드백을 만들고 회차 번호를 매김
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public ExamDto.FeedbackResponse completeExam(Long examId) {
        Long userId = SecurityUtil.getCurrentMemberId();
        Exam exam = findMyExam(examId);
        if (exam.isCompleted()) {
            return getFeedback(examId);
        }

        waitForPendingAnalyses(examId);
        retryFailedAnalyses(examId);

        // 재시도 결과는 다른 트랜잭션에서 저장되므로, 이미 읽어 둔 옛 값 대신 새 트랜잭션에서 다시 읽는다
        List<Answer> answers = tx.execute(status -> answerRepository.findAllByExamId(examId));
        if (answers.stream().noneMatch(a -> a.getStatus() == AnswerStatus.DONE)) {
            throw new BadRequestException("분석이 끝난 답변이 없습니다. 녹음 후 다시 시도해 주세요.");
        }

        GeminiDto.OverallFeedback overall = geminiService.summarize(buildReport(examId, answers), exam.isBeginnerMode());

        if (assignRoundNumber(userId, examId, overall)) {
            saveMistakes(userId, examId);
        }
        return getFeedback(examId);
    }

    // 회차 피드백 조회
    @Transactional(readOnly = true)
    @Override
    public ExamDto.FeedbackResponse getFeedback(Long examId) {
        return tx.execute(status -> feedbackAssembler.assemble(findMyExamWithQuestions(examId)));
    }

    // 답변 1개의 피드백 조회 (시험 중 "문제마다 피드백" 스위치가 켜져 있을 때 화면이 분석이 끝날 때까지 반복 조회)
    // 분석은 업로드할 때 이미 백그라운드에서 돌고 있으므로 여기서는 Gemini를 부르지 않고 DB만 읽는다.
    @Transactional(readOnly = true)
    @Override
    public AnswerDto.FeedbackResponse getAnswerFeedback(Long answerId) {
        Answer answer = answerRepository.findByIdAndUserId(answerId, SecurityUtil.getCurrentMemberId())
                .orElseThrow(() -> new NotFoundException("답변이 없습니다: " + answerId));
        return feedbackAssembler.assemble(answer);
    }

    // 이어하기 확인: 끝내지 않은 가장 최근 회차와 다음에 풀 문제 위치 (없으면 null)
    @Transactional(readOnly = true)
    @Override
    public ExamDto.UnfinishedResponse getUnfinishedExam() {
        Long userId = SecurityUtil.getCurrentMemberId();
        return examRepository.findFirstByUserIdAndStatusOrderByIdDesc(userId, Status.IN_PROGRESS)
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
            List<Answer> answers = answerRepository.findAllByUserIdAndExamStatus(userId, Status.IN_PROGRESS);
            List<Exam> exams = examRepository.findWithQuestionsByUserIdAndStatus(userId, Status.IN_PROGRESS);
            List<String> keys = answers.stream().map(Answer::getAudioKey).toList();
            answerRepository.deleteAll(answers);   // 답변이 문제를 가리키므로 답변부터 지운다
            examRepository.deleteAll(exams); // 문제는 회차와 함께 지워진다 (cascade, 이미 읽어 둬서 추가 SELECT 없음)
            return keys;
        });
        audioKeys.forEach(this::deleteQuietly);
    }

    // ========== 유틸성 메소드 ========== //

    // 답변 저장. 같은 문제를 다시 녹음했다면 기존 답변을 덮어씀
    private Answer saveAnswer(Question question, String key, String contentType) {
        if (answerRepository.findByQuestionId(question.getId()).isEmpty()) {
            try {
                return answerRepository.save(Answer.record(question, key, contentType));
            } catch (DataIntegrityViolationException e) {
                log.info("Question {}: 같은 문제의 녹음이 동시에 올라와 덮어씁니다.", question.getId());
            }
        }
        String[] oldKey = new String[1];
        Answer answer = tx.execute(status -> {
            Answer existing = answerRepository.findByQuestionIdForUpdate(question.getId())
                    .orElseThrow(() -> new NotFoundException("답변이 없습니다. 문제: " + question.getId()));
            oldKey[0] = existing.getAudioKey();
            existing.replaceAudio(key, contentType);
            return existing;
        });
        deleteQuietly(oldKey[0]);
        return answer;
    }

    // 백그라운드 분석 시작. 대기열이 가득 찼으면 실패로 남겨 두고, 끝내기를 누를 때 다시 시도한다.
    private void startAnalysis(Answer answer) {
        try {
            answerAnalysisService.analyzeAsync(answer.getId());
        } catch (TaskRejectedException e) {
            log.warn("Answer {}: 분석 대기열이 가득 찼습니다.", answer.getId());
            answer.failAnalysis("분석 요청이 많아 바로 시작하지 못했습니다.");
            answerRepository.save(answer);
        }
    }

    // "IM2 (Intermediate Mid 2)"처럼 설명이 붙어 와도 등급만 남긴다. 등급을 찾을 수 없으면 null
    private static String normalizeLevel(String estimatedLevel) {
        if (estimatedLevel == null) {
            return null;
        }
        Matcher matcher = LEVEL_PATTERN.matcher(estimatedLevel);
        return matcher.find() ? matcher.group().toUpperCase() : null;
    }

    // 이어하기 정보: 마지막으로 녹음한 문제의 다음 문제부터 시작 (건너뛴 문제는 다시 묻지 않음)
    private ExamDto.UnfinishedResponse toUnfinishedExam(Exam exam) {
        List<Answer> answers = answerRepository.findAllByExamId(exam.getId());
        int startIndex = answers.stream()
                .mapToInt(a -> a.getQuestion().getOrderNumber())
                .max()
                .orElse(0);  // orderNumber는 1부터라서 "마지막 답변 번호"가 곧 다음 문제의 0부터 센 위치
        List<QuestionDto.Response> questions = exam.getQuestions().stream().map(QuestionDto.Response::from).toList();
        return new ExamDto.UnfinishedResponse(exam.getId(), exam.isBeginnerMode(), exam.getTopicLabel(), questions,
                answers.size(), startIndex);
    }

    // 로그인한 사용자의 회차만 찾음 (남의 회차는 404)
    private Exam findMyExam(Long examId) {
        return examRepository.findByIdAndUserId(examId, SecurityUtil.getCurrentMemberId())
                .orElseThrow(() -> new NotFoundException("회차가 없습니다: " + examId));
    }

    // 로그인한 사용자의 회차 + 문제를 한 번에 찾음 (피드백 조립용)
    private Exam findMyExamWithQuestions(Long examId) {
        return examRepository.findWithQuestionsByIdAndUserId(examId, SecurityUtil.getCurrentMemberId())
                .orElseThrow(() -> new NotFoundException("회차가 없습니다: " + examId));
    }

    // 회차 번호를 매기고 회차를 끝낸다. 이 요청이 끝냈으면 true, 이미 끝난 회차면 false.
    // 같은 사용자의 끝내기 요청이 동시에 와도 번호가 겹치지 않도록 사용자 행을 잠가(SELECT ... FOR UPDATE) 한 줄로 세운다.
    // 잠금을 얻은 뒤 회차를 다시 읽으므로, 같은 회차를 두 번 끝내는 경우도 뒤에 온 요청은 아무것도 하지 않는다.
    private boolean assignRoundNumber(Long userId, Long examId, GeminiDto.OverallFeedback overall) {
        return Boolean.TRUE.equals(tx.execute(status -> {
            userRepository.findByIdForUpdate(userId)
                    .orElseThrow(() -> new NotFoundException("사용자가 없습니다: " + userId));
            Exam lockedExam = examRepository.findByIdForUpdate(examId).orElseThrow();
            if (lockedExam.isCompleted()) {
                return false;
            }
            int roundNumber = examRepository.findMaxRoundNumberByUserId(userId) + 1;
            lockedExam.complete(roundNumber, normalizeLevel(overall.getEstimatedLevel()), overall.getFeedback());
            return true;
        }));
    }

    // 끝낸 회차의 틀린 표현을 오답노트에 저장.
    // 회차 끝내기와 트랜잭션을 나눠서, 오답노트 저장이 실패해도 이미 끝낸 시험과 피드백은 남긴다.
    // 같은 표현이 동시에 두 번 저장되지 않도록 여기서도 사용자 행을 잠근다.
    private void saveMistakes(Long userId, Long examId) {
        try {
            tx.executeWithoutResult(status -> {
                userRepository.findByIdForUpdate(userId)
                        .orElseThrow(() -> new NotFoundException("사용자가 없습니다: " + userId));
                mistakeNoteService.saveMistakes(examRepository.findById(examId).orElseThrow());
            });
        } catch (RuntimeException e) {
            log.error("Exam {}: 오답노트를 저장하지 못했습니다.", examId, e);
        }
    }

    // 분석이 끝날 때까지 최대 3분 기다림
    private void waitForPendingAnalyses(Long examId) {
        EnumSet<AnswerStatus> pending = EnumSet.of(AnswerStatus.UPLOADED, AnswerStatus.ANALYZING);
        long deadline = System.currentTimeMillis() + ANALYSIS_WAIT_TIMEOUT.toMillis();
        while (answerRepository.countByQuestionExamIdAndStatusIn(examId, pending) > 0) {
            if (System.currentTimeMillis() > deadline) {
                log.warn("Exam {}: analyses still pending after {}", examId, ANALYSIS_WAIT_TIMEOUT);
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
    private void retryFailedAnalyses(Long examId) {
        answerRepository.findAllByExamId(examId).stream()
                .filter(a -> a.getStatus() == AnswerStatus.FAILED)
                .forEach(a -> answerAnalysisService.analyze(a.getId()));
    }

    // 종합 피드백용으로 문제별 결과를 텍스트 하나로 합침 (오디오는 다시 보내지 않음)
    String buildReport(Long examId, List<Answer> answers) {
        List<Question> questions = tx.execute(status ->
                List.copyOf(examRepository.findWithQuestionsById(examId).orElseThrow().getQuestions()));
        StringBuilder sb = new StringBuilder();
        for (Question q : questions) {
            sb.append("### Q").append(q.getOrderNumber()).append(" [").append(q.getType()).append("] ")
                    .append(q.getContent()).append('\n');
            Answer a = answers.stream()
                    .filter(answer -> answer.getQuestion().getId().equals(q.getId()))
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

    // 듣기 응답의 Content-Type으로 그대로 쓰므로 형식이 맞는지도 확인
    private static boolean isAudioType(String contentType) {
        try {
            return contentType.length() <= CONTENT_TYPE_MAX_LENGTH
                    && "audio".equals(MediaType.parseMediaType(contentType).getType());
        } catch (InvalidMediaTypeException e) {
            return false;
        }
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
