package jjs.project.opic.service.impl;

import jjs.project.opic.domain.Answer;
import jjs.project.opic.domain.Exam;
import jjs.project.opic.domain.MistakeNote;
import jjs.project.opic.domain.User;
import jjs.project.opic.domain.common.Highlight;
import jjs.project.opic.domain.enums.HighlightType;
import jjs.project.opic.dto.MistakeNoteDto;
import jjs.project.opic.exception.NotFoundException;
import jjs.project.opic.repository.AnswerRepository;
import jjs.project.opic.repository.MistakeNoteRepository;
import jjs.project.opic.service.MistakeNoteService;
import jjs.project.opic.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.BreakIterator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MistakeNoteServiceImpl implements MistakeNoteService {

    private final MistakeNoteRepository mistakeNoteRepository;
    private final AnswerRepository answerRepository;


    // 끝낸 회차의 하이라이트를 오답노트에 저장. 이미 있는 표현이면 횟수만 늘린다.
    // 사용자 행을 잠근 트랜잭션(ExamServiceImpl의 saveMistakes) 안에서 부르므로 같은 표현이 동시에 두 번 저장되지 않는다.
    @Transactional
    @Override
    public void saveMistakes(Exam exam) {
        User user = exam.getUser();
        Map<String, MistakeNote> notes = new HashMap<>();
        mistakeNoteRepository.findAllByUserId(user.getId())
                .forEach(note -> notes.put(key(note.getOriginal(), note.getCorrection()), note));

        for (Answer answer : answerRepository.findAllByExamId(exam.getId())) {
            if (answer.getHighlights() == null) {
                continue;
            }
            for (Highlight highlight : answer.getHighlights()) {
                if (highlight.getCorrection() == null || highlight.getCorrection().isBlank()) {
                    continue; // 고친 표현이 없으면 복습 카드로 쓸 수 없다
                }
                saveMistake(notes, user, answer, highlight);
            }
        }
    }

    // 오답노트 목록: 아직 외우지 않은 표현, 자주 틀린 순
    @Transactional(readOnly = true)
    @Override
    public List<MistakeNoteDto.Response> getMistakeNotes(HighlightType type) {
        return mistakeNoteRepository.findAllToReview(SecurityUtil.getCurrentMemberId(), type).stream()
                .map(MistakeNoteDto.Response::from)
                .toList();
    }

    // 복습 카드를 뒤집음: 복습 횟수 +1
    @Transactional
    @Override
    public void reviewMistakeNote(Long mistakeNoteId) {
        findMyMistakeNote(mistakeNoteId).review();
    }

    // 외웠어요: 목록에서 빠진다. 다음 시험에서 또 틀리면 saveMistakes가 다시 올린다.
    @Transactional
    @Override
    public void memorizeMistakeNote(Long mistakeNoteId) {
        findMyMistakeNote(mistakeNoteId).memorize();
    }

    // ========== 유틸성 메소드 ========== //

    private void saveMistake(Map<String, MistakeNote> notes, User user, Answer answer, Highlight highlight) {
        String original = answer.getTranscript().substring(highlight.getStart(), highlight.getEnd());
        String sentence = findSentence(answer.getTranscript(), highlight.getStart(), highlight.getEnd());
        String key = key(original, highlight.getCorrection());

        MistakeNote note = notes.get(key);
        if (note != null) {
            note.addMistake(answer.getQuestion(), highlight, sentence);
            return;
        }
        notes.put(key, mistakeNoteRepository.save(
                MistakeNote.create(user, answer.getQuestion(), highlight, original, sentence)));
    }

    // 로그인한 사용자의 오답노트만 찾음 (남의 것은 404)
    private MistakeNote findMyMistakeNote(Long mistakeNoteId) {
        return mistakeNoteRepository.findByIdAndUserId(mistakeNoteId, SecurityUtil.getCurrentMemberId())
                .orElseThrow(() -> new NotFoundException("오답노트에 없는 표현입니다: " + mistakeNoteId));
    }

    // 같은 표현인지 비교하는 값. 대소문자, 공백 개수, 따옴표 모양(' ‘ ’), 끝의 문장 부호 차이는 무시한다.
    // go -> went와 go -> goes는 다른 실수이므로 고친 표현까지 같아야 같은 표현으로 본다.
    // 유형은 비교하지 않는다. 예전에 시제로 저장된 단복수 오류도 다시 틀리면 같은 카드에서 유형만 바뀐다.
    private static String key(String original, String correction) {
        return normalize(original) + "\n" + normalize(correction);
    }

    private static String normalize(String text) {
        return text.strip().replaceAll("\\s+", " ").replaceAll("[‘’]", "'").replaceAll("[.,!?;:]+$", "").toLowerCase(Locale.ROOT);
    }

    // 원문에서 start ~ end가 들어 있는 문장. 표현이 여러 문장에 걸치면 그 문장들을 모두 담는다.
    private static String findSentence(String transcript, int start, int end) {
        BreakIterator sentences = BreakIterator.getSentenceInstance(Locale.ENGLISH);
        sentences.setText(transcript);
        return transcript.substring(sentences.preceding(start + 1), sentences.following(end - 1)).strip();
    }
}
