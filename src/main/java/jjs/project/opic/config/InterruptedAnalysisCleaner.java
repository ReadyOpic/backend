package jjs.project.opic.config;

import jjs.project.opic.service.AnswerAnalysisService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

// 서버가 켜질 때, 지난번에 끝나지 못한 분석을 정리한다.
// SmartInitializingSingleton은 요청을 받기 시작하기 전에 실행되므로 새로 올라온 답변을 건드리지 않는다.
// 서버를 1대만 띄우는 것을 전제로 한다. (여러 대면 다른 서버가 분석 중인 답변까지 실패로 바뀐다)
@Component
@RequiredArgsConstructor
public class InterruptedAnalysisCleaner implements SmartInitializingSingleton {

    private final AnswerAnalysisService answerAnalysisService;


    @Override
    public void afterSingletonsInstantiated() {
        answerAnalysisService.failInterruptedAnalyses();
    }
}
