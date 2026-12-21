# OPic 프로젝트 규칙

이 저장소에서 작업할 때 아래 규칙을 반드시 따른다. code-simplifier 등 플러그인이나 다른 스킬을 쓸 때도 이 규칙이 우선한다.

## 응답 언어
- 사용자에게는 한국어로 답한다.

## 참고 코드 스타일
- 백엔드(OPic) 리팩토링 시 https://github.com/Dev-Race/DevRace-backend 의 코드 스타일을 참고한다.
  - DTO도 그 저장소처럼 도메인별 파일 하나(`AuthDto`, `UserDto`, `ExamDto`, `QuestionDto`, `AnswerDto`, `GeminiDto`)에 `public static` 중첩 클래스로 묶는다. 쓸 때는 `ExamDto.StartRequest`처럼 바깥 클래스 이름을 붙인다.
- 프론트엔드(`frontend/`) 리팩토링 시 https://github.com/Dev-Race/DevRace-frontend 의 구조와 스타일을 참고한다.

## 컨트롤러
- `@PathVariable`을 쓰지 않고 URL에 id 숫자를 넣지 않는다. id는 요청 body로 전달한다.
  - 예외: 기존 GET 조회 API 3개는 사용자가 경로 id 사용을 허용했다.

## DTO
- 도메인별 DTO 파일 하나에 `public static` 중첩 클래스로 묶고, `// ======== < Request DTO > ======== //`, `// ======== < Response DTO > ======== //` 주석으로 요청/응답을 나눈다.
- `record` 대신 `public class`로 만들고 생성자를 직접 작성한다.
- `@Builder`는 필요할 때만 쓴다.
- setter는 쓰지 않고 getter만 쓴다.
- `@AllArgsConstructor`는 꼭 필요할 때만 쓴다.

## 서비스
- `ServiceImpl`의 `@Override` 메서드에는 `@Override` 위에 `@Transactional`을 붙인다.

```java
@Transactional
@Override
public void someMethod() { ... }
```
