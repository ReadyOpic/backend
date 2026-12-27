package jjs.project.opic.domain.enums;

// 답변 원문에 색으로 표시하는 부분의 종류
public enum HighlightType {
    TENSE,    // 시제가 틀림 (빨간색)
    PLURAL,   // 단수/복수가 틀림: 복수형, 주어와 동사의 수일치 (파란색)
    AWKWARD   // 그 밖에 단어나 문장이 어색함 (노란색)
}
