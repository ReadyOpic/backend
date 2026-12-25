package jjs.project.opic.service;

public interface AnswerAnalysisService {

    // 백그라운드에서 분석한다 (Next 버튼을 누를 때).
    void analyzeAsync(Long answerId);

    // 지금 스레드에서 분석한다 (실패한 답변 재시도).
    void analyze(Long answerId);

    // 서버가 꺼지면서 중단된 분석을 실패로 바꾼다 (끝내기를 누르면 실패한 분석은 다시 시도된다)
    void failInterruptedAnalyses();
}
