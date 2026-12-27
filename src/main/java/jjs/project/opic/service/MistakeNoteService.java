package jjs.project.opic.service;

import jjs.project.opic.domain.Exam;
import jjs.project.opic.domain.enums.HighlightType;
import jjs.project.opic.dto.MistakeNoteDto;

import java.util.List;

public interface MistakeNoteService {

    void saveMistakes(Exam exam);

    List<MistakeNoteDto.Response> getMistakeNotes(HighlightType type);

    void reviewMistakeNote(Long mistakeNoteId);

    void memorizeMistakeNote(Long mistakeNoteId);
}
