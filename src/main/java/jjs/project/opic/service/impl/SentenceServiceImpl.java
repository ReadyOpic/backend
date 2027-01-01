package jjs.project.opic.service.impl;

import jjs.project.opic.domain.Sentence;
import jjs.project.opic.domain.SentencePractice;
import jjs.project.opic.domain.User;
import jjs.project.opic.domain.common.Expression;
import jjs.project.opic.domain.common.WordResult;
import jjs.project.opic.domain.enums.ExamTopic;
import jjs.project.opic.domain.enums.WordStatus;
import jjs.project.opic.dto.AnswerDto;
import jjs.project.opic.dto.GeminiDto;
import jjs.project.opic.dto.SentenceDto;
import jjs.project.opic.exception.BadRequestException;
import jjs.project.opic.exception.GeminiException;
import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.repository.SentencePracticeRepository;
import jjs.project.opic.repository.SentenceRepository;
import jjs.project.opic.service.AudioStorageService;
import jjs.project.opic.service.GeminiService;
import jjs.project.opic.service.SentenceService;
import jjs.project.opic.service.UserService;
import jjs.project.opic.util.AudioFileUtil;
import jjs.project.opic.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

// 하루 5문장 연습. Gemini를 부르는 메서드는 그동안 DB 연결을 붙잡지 않으려고 트랜잭션 없이(NOT_SUPPORTED) 실행한다.
@Slf4j
@Service
@RequiredArgsConstructor
public class SentenceServiceImpl implements SentenceService {

    static final int SENTENCE_COUNT = 5;
    private static final Set<String> PREPOSITIONS = Set.of("to", "for", "of", "in", "at", "on", "with", "from", "by", "about", "into",
            "after", "before", "during", "until", "over", "under", "near", "around", "through", "without",
            "since", "between", "among", "against", "across", "along", "behind", "toward", "towards", "within", "than");
    // 구절이 이 단어로 끝나면 뒤가 잘린 것으로 본다. "walk around"처럼 부사로 끝날 수 있는 around, over 등은 넣지 않는다.
    private static final Set<String> UNFINISHED_ENDINGS = Set.of("to", "for", "of", "in", "at", "on", "with", "from", "by", "about", "into",
            "during", "until", "without", "between", "among", "than",
            "a", "an", "the", "my", "our", "your", "their", "its");

    private final SentencePracticeRepository sentencePracticeRepository;
    private final SentenceRepository sentenceRepository;
    private final AudioStorageService audioStorageService;
    private final GeminiService geminiService;
    private final UserService userService;
    private final TransactionTemplate tx;


    // 문장 연습 시작: 고른 주제로 한국어 예문과 정답 영어 문장 5개를 만든다
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public List<SentenceDto.Response> startPractice(boolean beginnerMode, List<ExamTopic> topics) {
        List<ExamTopic> selected = topics == null ? null : topics.stream().filter(Objects::nonNull).toList();
        User user = userService.findLoginUser();  // Gemini 호출 전에 로그인 사용자부터 확인
        List<String> recentSentences = sentenceRepository.findTop30ByUserIdOrderByIdDesc(user.getId()).stream()
                .map(Sentence::getEnglish)
                .toList();

        SentencePractice practice = SentencePractice.start(user, beginnerMode, selected);
        geminiService.generateSentences(SENTENCE_COUNT, beginnerMode, selected, recentSentences)
                .forEach(generated -> addSentence(practice, generated));
        if (practice.getSentences().stream().anyMatch(sentence -> sentence.getEnglish().isEmpty())) {
            throw new GeminiException("Gemini가 예문을 제대로 만들지 못했습니다. 다시 시도해 주세요.", null);
        }
        sentencePracticeRepository.save(practice);
        return practice.getSentences().stream().map(SentenceDto.Response::from).toList();
    }

    // 녹음 피드백: 조각을 맞춘 문장(english, 다른 어순일 수 있다)의 단어마다 잘 말했는지 알려주고, 마이페이지에서 다시 볼 수 있게 녹음과 함께 저장한다.
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public SentenceDto.FeedbackResponse analyzeRecording(Long sentenceId, String english, MultipartFile audio) {
        String contentType = AudioFileUtil.getAudioType(audio);
        byte[] audioBytes = AudioFileUtil.readBytes(audio);
        if (!findMySentence(sentenceId).isAnswer(english)) {
            throw new BadRequestException("정답으로 인정하는 문장이 아닙니다: " + english);
        }
        List<String> words = List.of(english.split(" "));

        GeminiDto.SentenceAnalysis analysis = geminiService.analyzeSentence(words, audioBytes, contentType);
        List<WordResult> wordResults = toWordResults(words, analysis.getWords());

        String key = "sentences/%d/%s%s".formatted(sentenceId, UUID.randomUUID(), AudioFileUtil.getExtension(contentType));
        audioStorageService.store(audioBytes, key);
        String[] oldKey = new String[1];
        SentenceDto.FeedbackResponse response = tx.execute(status -> {
            // 같은 문장을 동시에 올리면 둘 다 같은 이전 녹음을 읽어 파일이 남으므로 행을 잠근다
            Sentence sentence = sentenceRepository.findByIdAndUserIdForUpdate(sentenceId, SecurityUtil.getCurrentMemberId())
                    .orElseThrow(() -> new NotFoundException("예문이 없습니다: " + sentenceId));
            oldKey[0] = sentence.getAudioKey();
            sentence.applyFeedback(key, contentType, analysis.getTranscript(), wordResults, analysis.getFeedback());
            return SentenceDto.FeedbackResponse.from(sentence);
        });
        if (oldKey[0] != null) {
            deleteQuietly(oldKey[0]);
        }
        return response;
    }

    // 마이페이지: 한 문장이라도 피드백을 받은 연습 목록 (최신순)
    @Transactional(readOnly = true)
    @Override
    public List<SentenceDto.PracticeSummaryResponse> getPractices() {
        return sentencePracticeRepository.findRecordedByUserId(SecurityUtil.getCurrentMemberId()).stream()
                .map(SentenceDto.PracticeSummaryResponse::from)
                .toList();
    }

    // 연습 상세: 예문 5개와 단어별 피드백
    @Transactional(readOnly = true)
    @Override
    public SentenceDto.PracticeDetailResponse getPracticeDetail(Long practiceId) {
        return sentencePracticeRepository.findWithSentencesByIdAndUserId(practiceId, SecurityUtil.getCurrentMemberId())
                .map(SentenceDto.PracticeDetailResponse::from)
                .orElseThrow(() -> new NotFoundException("문장 연습 기록이 없습니다: " + practiceId));
    }

    // 듣기: 내 녹음 파일
    @Transactional(readOnly = true)
    @Override
    public AnswerDto.AudioFile getAudio(Long sentenceId) {
        Sentence sentence = findMySentence(sentenceId);
        if (!sentence.isRecorded()) {
            throw new NotFoundException("녹음이 없는 예문입니다: " + sentenceId);
        }
        return new AnswerDto.AudioFile(audioStorageService.load(sentence.getAudioKey()), sentence.getContentType());
    }

    // ========== 유틸성 메소드 ========== //

    // 로그인한 사용자의 예문만 찾음 (남의 예문은 404)
    private Sentence findMySentence(Long sentenceId) {
        return sentenceRepository.findByIdAndUserId(sentenceId, SecurityUtil.getCurrentMemberId())
                .orElseThrow(() -> new NotFoundException("예문이 없습니다: " + sentenceId));
    }

    private void deleteQuietly(String key) {
        try {
            audioStorageService.delete(key);
        } catch (RuntimeException e) {
            log.warn("Could not delete old audio {}", key, e);
        }
    }

    // 단어 사이 공백과 따옴표 모양(‘ ’ -> ')을 하나로 맞추고, "-"처럼 글자가 없는 조각은 뺀다 (조각 맞추기에 쓸 수 없다)
    private static String joinWords(String english) {
        return Arrays.stream(english.strip().replaceAll("[‘’]", "'").split("\\s+"))
                .filter(word -> word.chars().anyMatch(Character::isLetterOrDigit))
                .collect(Collectors.joining(" "));
    }

    private static void addSentence(SentencePractice practice, GeminiDto.GeneratedSentence generated) {
        String english = joinWords(generated.getEnglish());
        practice.addSentence(generated.getKorean().strip(), english,
                findAlternatives(english, generated.getAlternatives()), toExpressions(generated.getExpressions()),
                toExpressions(generated.getPrepositions()).stream()
                        .filter(preposition -> isCompletePhrase(preposition.getExpression(), english))
                        .filter(SentenceServiceImpl::explainsOwnPreposition)
                        .toList());
    }

    // 전치사 설명의 구절이 예문에 그대로 있고, "from Busan to"처럼 중간에 잘리지 않았는지
    private static boolean isCompletePhrase(String phrase, String english) {
        List<String> words = normalizeWords(joinWords(phrase));
        return Collections.indexOfSubList(normalizeWords(english), words) >= 0
                && !UNFINISHED_ENDINGS.contains(words.getLast());
    }

    // "on the sofa"에 "in을 써요"라고 하는 것처럼, 구절에 없는 전치사만 설명하면 틀린 설명으로 본다
    private static boolean explainsOwnPreposition(Expression preposition) {
        if (preposition.getExplanation() == null) {
            return true;
        }
        Set<String> explained = Arrays.stream(preposition.getExplanation().toLowerCase(Locale.ROOT).split("[^a-z]+"))
                .filter(PREPOSITIONS::contains)
                .collect(Collectors.toSet());
        return explained.isEmpty() || normalizeWords(preposition.getExpression()).stream().anyMatch(explained::contains);
    }

    // 표현이나 뜻이 빈 것은 뺀다. 덤으로 보여 주는 것이라 하나도 없어도 연습은 그대로 진행한다.
    private static List<Expression> toExpressions(List<GeminiDto.GeneratedExpression> generated) {
        if (generated == null) {
            return List.of();
        }
        return generated.stream()
                .filter(e -> e != null && StringUtils.hasText(e.getExpression()) && StringUtils.hasText(e.getMeaning()))
                .map(e -> new Expression(e.getExpression().strip(), e.getMeaning().strip(), e.getExplanation()))
                .toList();
    }

    // Gemini가 준 다른 어순 중 조각으로 만들 수 있는 것만 남긴다 (단어가 바뀌었거나 정답과 순서가 같으면 뺀다)
    private static List<String> findAlternatives(String english, List<String> generated) {
        if (generated == null) {
            return List.of();
        }
        List<String> words = normalizeWords(english);
        return generated.stream()
                .filter(Objects::nonNull)
                .map(SentenceServiceImpl::joinWords)
                .filter(alternative -> !normalizeWords(alternative).equals(words))
                .filter(alternative -> normalizeWords(alternative).stream().sorted().toList().equals(words.stream().sorted().toList()))
                .distinct()
                .toList();
    }

    // 대소문자와 앞뒤 문장 부호를 뺀 단어들 (프론트 utils/sentence.js의 비교 기준과 같다)
    private static List<String> normalizeWords(String sentence) {
        return Arrays.stream(sentence.toLowerCase(Locale.ROOT).split(" "))
                .map(word -> word.replaceAll("^[^a-z0-9]+|[^a-z0-9]+$", ""))
                .toList();
    }

    // Gemini가 준 결과를 단어 번호로 맞춘다. 빠진 단어가 있으면 잘 말한 것처럼 보일 수 있어서 실패로 처리한다.
    private static List<WordResult> toWordResults(List<String> words, List<GeminiDto.WordAnalysis> analyses) {
        Map<Integer, GeminiDto.WordAnalysis> byNumber = new HashMap<>();
        if (analyses != null) {
            analyses.stream().filter(Objects::nonNull).forEach(analysis -> byNumber.put(analysis.getNumber(), analysis));
        }
        List<WordResult> results = new ArrayList<>();
        for (int i = 0; i < words.size(); i++) {
            GeminiDto.WordAnalysis analysis = byNumber.get(i + 1);
            WordStatus status = analysis == null ? null : findStatus(analysis.getStatus());
            if (status == null) {
                throw new GeminiException("단어별 피드백을 모두 만들지 못했습니다. 다시 시도해 주세요.", null);
            }
            results.add(new WordResult(words.get(i), status, analysis.getHeard(), analysis.getFeedback()));
        }
        return results;
    }

    private static WordStatus findStatus(String name) {
        return Arrays.stream(WordStatus.values()).filter(status -> status.name().equals(name)).findFirst().orElse(null);
    }
}
