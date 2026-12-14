# OPic 코드 리뷰

- 리뷰 날짜: 2026-12-14
- 대상: `src/main/java/jjs/project/opic/**` (Spring Boot 백엔드), `frontend/src/**` (Vite + React)
- 방법: 코드를 직접 읽고 흐름을 따라가며 확인했습니다. 실제 Gemini, MySQL로 끝까지 돌려 보지는 않았습니다.
- 이 단계에서는 앱 코드를 바꾸지 않았습니다.

우선순위 표시:
- **P1** 지금 고치는 게 좋은 것 (실제로 사용자가 겪을 수 있는 버그, 규칙 위반)
- **P2** 다음에 고치면 좋은 것 (드물게 생기는 문제, 설계 개선)
- **P3** 여유 있을 때 (정리, 취향)

---

## 1. 한눈에 보기

| # | 우선순위 | 위치 | 내용 |
|---|---|---|---|
| 1 | P1 | `SessionDetailPage.jsx` | 녹음 재생 오류 메시지가 화면에 안 보임 |
| 2 | P3 | `ExamController` | 프론트에서 쓰지 않는 `GET /exams/{sessionId}/feedback` |
| 3 | P1 | `GeminiServiceImpl.QuestionList` | static 중첩 DTO (프로젝트 규칙 위반) |
| 4 | P1 | `README.md` | `/api` 접두사, 프록시, 모델 이름 등 지금 코드와 다름 |
| 5 | P2 | `ExamServiceImpl.completeExam` | 요청 하나가 최대 수 분 동안 서버 스레드를 붙잡음 |
| 6 | P2 | `ExamServiceImpl.completeExam` | 동시에 끝내기를 누르면 회차 번호가 겹칠 수 있음 |
| 7 | P2 | `AnswerAnalysisServiceImpl` | 분석 결과 저장과 다시 녹음이 겹치면 새 녹음이 덮어써질 수 있음 |
| 8 | P2 | `ExamServiceImpl.submitAnswer` | 같은 문제를 동시에 두 번 올리면 500 오류 + 남는 파일 |
| 9 | P2 | 전체 | 로그인이 없어 누구나 Gemini 호출을 일으킬 수 있음 (비용) → **구글 로그인으로 일부 해결** (4-1 참고) |
| 10 | P2 | `HistoryController`, `AudioController` | 다른 사람 회차·녹음도 id만 알면 볼 수 있음 |
| 11 | P2 | `FeedbackPage.jsx` | 답변이 하나도 없으면 "다시 시도"가 계속 같은 오류 |
| 12 | P2 | `ExamPage.jsx` | 새로고침하면 1번 문제로 돌아감 |
| 13 | P3 | 여러 곳 | 불필요한 `@Transactional(NOT_SUPPORTED)`, 중복 트랜잭션 |
| 14 | P3 | 기타 | 버려진 회차 정리, 오류 메시지 노출 등 |

---

## 2. 버그 위험

### 2-1. [P1] 녹음 재생 실패 메시지가 보이지 않음
`frontend/src/pages/SessionDetailPage.jsx`

`togglePlay()`가 실패하면 `setError('녹음을 재생할 수 없습니다.')`를 부르지만, 화면에서 `error`를 그리는 곳은
`if (error && !detail)` 한 군데뿐입니다. 상세 화면이 이미 떠 있으면(`detail`이 있음) 오류가 조용히 사라지고, 사용자는
버튼을 눌렀는데 아무 일도 없는 것처럼 보입니다.

고치는 방법: 상세 화면 안(예: 듣기 버튼 근처)에 `{error && <p className="error">{error}</p>}`를 하나 더 그립니다.

### 2-2. [P2] 끝내기 요청이 너무 오래 걸릴 수 있음
`ExamServiceImpl.completeExam()`

끝내기 요청 하나 안에서 다음을 차례로 합니다.
1. 남은 분석을 최대 **3분** 기다림 (`waitForPendingAnalyses`)
2. 실패한 답변을 **한 개씩 순서대로** 다시 분석 (`retryFailedAnalyses`, 답변마다 Gemini 호출, 429면 5초·10초 쉬고 재시도)
3. 종합 피드백 생성 (Gemini 호출 1번 더)

최악이면 몇 분 넘게 HTTP 요청이 열려 있고, 그동안 Tomcat 스레드 하나가 계속 잠들어 있습니다.
로컬에서는 괜찮지만 배포 환경(로드밸런서, 프록시 타임아웃 보통 60초)에서는 중간에 끊길 수 있습니다.

고치는 방법(나중에): 끝내기를 "요청 접수(202) → 프론트가 몇 초마다 상태 조회" 방식으로 바꾸거나,
재시도를 `analysisExecutor`로 병렬 처리합니다.

### 2-3. [P2] 회차 번호가 겹칠 수 있음
`ExamServiceImpl.completeExam()`

```java
int roundNo = (int) sessionRepository.countByStatus(SessionStatus.COMPLETED) + 1;
```
서로 다른 두 회차를 거의 동시에 끝내면 둘 다 같은 개수를 세고 같은 번호를 받습니다. 같은 회차를 두 번 끝내는 경우는
`if (!s.isCompleted())`로 막혀 있지만, 두 요청이 동시에 이 줄에 오면 두 번 다 통과할 수 있습니다(락이 없음).
프론트의 `completeOnce`가 같은 탭 안에서는 막아 주지만 탭 두 개나 다른 기기에서는 못 막습니다.

고치는 방법: `ExamSession`에 `@Version`(낙관적 락)을 붙이거나, 회차 번호를 DB 시퀀스/`max(roundNo)+1`을 잠금 조회로 구합니다.
혼자 쓰는 지금은 거의 생기지 않습니다.

### 2-4. [P2] 분석 저장과 다시 녹음이 겹치면 새 녹음이 사라질 수 있음
`AnswerAnalysisServiceImpl.analyze()`

이 메서드는 트랜잭션 없이 엔티티를 읽고 `save()`합니다. 트랜잭션 밖에서 읽은 엔티티를 `save()`하면 JPA가
**모든 칼럼을 그 엔티티 값으로 덮어씁니다(merge)**.

`reload()` 뒤 `audioKey`가 같은지 확인하고 `save(latest)`하는 사이에 사용자가 같은 문제를 다시 올리면,
새 녹음의 `audioKey`가 옛 값으로 되돌아갑니다. 옛 파일은 이미 지워졌으므로 그 답변의 "듣기"가 404가 됩니다.
시간 차이가 몇 ms라서 드물지만, 확인하고 저장하는 사이를 막는 장치가 없습니다.

고치는 방법: `Answer`에 `@Version`을 추가하면 겹칠 때 예외가 나서 덮어쓰기를 막을 수 있습니다.

### 2-5. [P2] 같은 문제를 동시에 두 번 올리면 500 오류
`ExamServiceImpl.submitAnswer()`

`findByQuestionId()`가 두 요청 모두 "없음"을 보면 둘 다 새 `Answer`를 저장하려 하고, `question_id`의 unique 제약에 걸려
`DataIntegrityViolationException` → 500 "서버 내부 오류"가 나갑니다. 이미 디스크에 쓴 파일은 남습니다.
프론트의 `saving` 상태가 버튼을 잠가서 보통은 안 생깁니다.

고치는 방법: unique 위반을 잡아서 "다시 시도" 메시지(409 또는 400)로 바꾸고, 실패하면 저장한 파일을 지웁니다.

### 2-6. [P2] 답변 없이 끝내면 다시 시도해도 계속 실패
`ExamServiceImpl.completeExam()` + `FeedbackPage.jsx`

모든 문제를 건너뛰면 서버가 `BadRequestException("분석이 끝난 답변이 없습니다…")`을 던집니다. 피드백 화면에는
"다시 시도" 버튼이 있지만 결과는 항상 같습니다. 회차는 `IN_PROGRESS`로 영영 남습니다.

고치는 방법: 이 경우는 "다시 시도" 대신 "처음으로"만 보여 주거나, 마지막 문제에서 녹음이 하나도 없으면 끝내기 전에 막습니다.

### 2-7. [P2] 시험 중 새로고침하면 1번으로 돌아감
`ExamPage.jsx`

문제 목록은 라우터 state에 있어서 새로고침해도 남지만, 지금 몇 번 문제인지(`index`)는 화면 state라서 0으로 돌아갑니다.
다시 녹음하면 서버가 덮어쓰기 때문에 데이터가 망가지지는 않지만, 사용자는 처음부터 다시 해야 합니다.

고치는 방법: `index`를 `sessionStorage`에 저장하거나, `navigate(..., { state: { ...exam, index } , replace: true })`로 state에 넣어 둡니다.

### 2-8. [P3] 그 밖의 작은 것
- `ExamPage.next()`에서 녹음 중일 때 `await stop()`이 실패하면(WAV 변환 오류) try 밖이라 화면에 아무 메시지도 안 나옵니다.
- `MyPage.jsx`는 불러오는 동안 아무것도 안 보입니다(빈 화면). `Spinner`를 쓰면 됩니다.
- `ExamServiceImpl.submitAnswer()`는 파일을 먼저 디스크에 쓰고 DB에 저장합니다. DB 저장이 실패하면 파일이 남습니다.

---

## 3. 설계 · 규칙

### 3-1. [P3] 쓰지 않는 조회 API
조회는 GET, 전송은 POST로 나누고, 조회에 id가 필요하면 참고 저장소(DevRace-backend)처럼 경로에 넣는 것이 지금 규칙입니다.
`/history/{sessionId}`, `/audio/{answerId}`는 이 규칙대로 된 **의도된 설계**라서 고칠 필요가 없습니다.

다만 `ExamController`의 `GET /exams/{sessionId}/feedback`은 프론트에서 부르는 곳이 없습니다
(피드백 화면은 `POST /exams/complete`의 응답을 씁니다). 앞으로 쓸 계획이 없으면 지워도 됩니다.

### 3-2. [P1] static 중첩 DTO (프로젝트 규칙)
`GeminiServiceImpl` 안의 `private static class QuestionList`는 Gemini 응답 `{"questions": [...]}`를 받는 DTO입니다.
규칙대로 `dto/GeneratedQuestionList.java`(파일 하나에 클래스 하나)로 꺼내면 됩니다.

### 3-3. [P2] 초보자 모드 판단이 "예시 답안이 있는지"에 기대고 있음
`GeminiServiceImpl.analyzeAnswer()`는 회차의 `beginnerMode`가 아니라 `sampleAnswer != null`로 초보자 분석을 고릅니다.
지금은 초보자 회차에만 예시 답안이 저장되니 맞게 동작하지만, 나중에 일반 모드에서도 예시 답안을 보여 주기로 하면
몰래 초보자 분석으로 바뀝니다. `beginnerMode`를 인자로 따로 넘기는 편이 안전합니다.

### 3-4. [P3] 트랜잭션 표시 정리
- `ExamServiceImpl.getFeedback()`에 `@Transactional(readOnly = true)`가 있는데 안에서 또 `tx.execute(...)`를 씁니다.
  `completeExam()`이 같은 클래스 안에서 `getFeedback()`을 부르면 프록시를 거치지 않아 어노테이션이 무시되기 때문에
  `tx.execute`가 필요한 것이고, 그렇다면 어노테이션은 의미가 없습니다. 주석으로 이유를 남기거나 둘 중 하나로 정리하세요.
- `LocalAudioStorageServiceImpl`, `GeminiServiceImpl`의 모든 메서드에 붙은 `@Transactional(propagation = NOT_SUPPORTED)`는
  DB를 쓰지 않는 클래스라 효과가 거의 없습니다. 규칙("ServiceImpl의 @Override 위에 @Transactional")을 맞추려는 것이라면 괜찮지만,
  읽는 사람이 "여기서 트랜잭션을 일부러 끊었나?" 하고 헷갈릴 수 있으니 클래스 위에 짧은 주석을 달아 두면 좋습니다.

### 3-5. [P3] 버려진 회차
시작만 하고 끝내지 않은 회차는 `IN_PROGRESS`로 계속 쌓이고, 올린 녹음 파일도 남습니다. 나중에 "하루 지난 미완료 회차 정리"
스케줄러나 `ABANDONED` 상태를 두면 좋습니다.

### 3-6. [P3] 기존 테스트
- `ExamFlowTest`는 Gemini를 mock으로 바꾸고 H2로 전체 흐름(일반, 초보자, 실패 재시도, 오디오가 아닌 파일 거절)을 잘 확인하고 있습니다.
- 컨트롤러(HTTP 상태 코드, `ResponseData` 형태, 오류 응답)와 `GlobalExceptionHandler`, 저장소 경로 검사, Gemini 응답 검사(문제 수 부족,
  초보자 예시 답안 누락)는 테스트가 없습니다. → 2단계에서 보강합니다.

---

## 4. 보안 · 비용

### 4-1. [P2] 누구나 Gemini 호출을 일으킬 수 있음
> **반영:** 구글 로그인(OAuth2 + JWT)을 넣어 로그인하지 않으면 시험·기록·듣기 API가 401이 되고, 기록은 사람마다 따로 보입니다. 구글 계정만 있으면 누구나 가입할 수 있으므로 사용량 제한(4-2)은 아직 필요합니다.

로그인이 없어서 서버 주소만 알면 누구나:
- `POST /exams`: Gemini 1번 (초보자 모드는 예시 답안 10개라 토큰이 더 많음)
- `POST /exams/answer`: 업로드할 때마다 Gemini 1번 (같은 문제를 무한히 다시 올릴 수 있음)
- `POST /exams/complete`: 실패한 답변 재분석 + 종합 피드백

을 부를 수 있습니다. 횟수 제한도 없습니다. 지금처럼 내 PC에서만 띄울 때는 문제없지만, 인터넷에 올리면 API 키 요금이 바로 위험해집니다.

배포 전에 할 것:
- 최소한의 로그인 또는 접속 비밀번호(예: 간단한 토큰 헤더)
- IP·회차별 요청 횟수 제한 (예: 하루 회차 N개, 문제당 재업로드 M번)
- Google AI Studio에서 키별 사용량 한도/알림 설정

### 4-2. [P2] 다른 사람 기록을 볼 수 있음
> **반영:** 회차가 로그인한 사용자에 연결되어, 기록·상세·듣기·피드백 API는 내 회차만 돌려줍니다 (남의 id는 404).

`/history`는 모든 회차를 보여 주고, `/history/{id}`, `/audio/{id}`는 숫자만 바꾸면 다른 회차와 녹음을 받을 수 있습니다.
사용자 개념이 없으니 지금은 당연하지만, 여러 사람이 쓰게 되면 회차에 사용자 id를 두고 조회할 때 확인해야 합니다.

### 4-3. [P3] 업로드 파일 검사
`submitAnswer()`는 브라우저가 보낸 `Content-Type`만 보고 오디오인지 판단합니다. 아무 파일이나 `audio/wav`라고 붙이면
그대로 저장되고 Gemini로 보내집니다. 저장 경로는 서버가 만들고 `LocalAudioStorageServiceImpl.resolve()`가 폴더 밖을 막고 있어서
경로 공격은 안전합니다. 필요하면 WAV 헤더(`RIFF....WAVE`) 정도만 확인해도 충분합니다.

### 4-4. [P3] 오류 메시지에 내부 정보
`GeminiException` 메시지에 Gemini가 준 원문 오류(`e.message()`)가 들어가 그대로 화면에 나갑니다. 키가 노출되지는 않지만,
배포 때는 사용자에게는 짧은 문구만, 자세한 내용은 로그에만 남기는 편이 좋습니다.

---

## 5. 배포 때 할 일 (이번에는 고치지 않음, 따로 진행)

- 프론트 API 주소: `VITE_API_BASE` 환경변수로 이미 분리되어 있음. 배포용 `.env.production`만 만들면 됨.
- CORS: `CORS_ORIGINS` 환경변수에 배포 도메인 넣기.
- 비밀값: `GEMINI_API_KEY`, `DB_PASSWORD`를 서버 환경변수/Secret으로. `secrets.properties`는 `.gitignore`에 들어 있음(확인함).
- `spring.jpa.hibernate.ddl-auto=update` → 배포에서는 `validate` 또는 `none` + 마이그레이션 도구(Flyway 등).
- 녹음 저장소: 로컬 `./uploads` → S3 같은 외부 저장소(`AudioStorageService` 구현체 추가).
- 프론트 경로 `/history`와 백엔드 API `/history`가 이름이 같습니다. 지금은 주소(포트)가 달라 괜찮지만, 빌드 결과를 Spring `static/`에서
  같이 서빙하면 새로고침할 때 부딪힙니다. 그때 API에 `/api` 접두사를 다시 붙이거나 프론트 경로를 바꿔야 합니다.

---

## 6. 정리할 파일 (직접 지워 주세요)

- `HELP.md`: Spring Initializr가 만든 안내 파일, 프로젝트와 관계없음 (이미 `.gitignore`에 있음)
- `out/`: IntelliJ 빌드 결과 폴더 (`.gitignore`에 있음, 지워도 다시 생김)

---

## 7. 고치는 순서 제안

1. 2-1 재생 오류 표시 (5분)
2. 3-2 `QuestionList`를 `dto/GeneratedQuestionList.java`로 분리 (10분)
3. 3-1 쓰지 않는 `GET /exams/{sessionId}/feedback` 정리 여부 결정 (5분)
4. 2-6, 2-7 프론트 사용성 (30분)
5. 2-3, 2-4 `@Version` 추가 (DB 칼럼이 하나 늘어남, 20분)
6. 2-2 끝내기 비동기화 (배포 준비할 때)
7. 4-1, 4-2 로그인·사용량 제한 (배포 전 필수)
