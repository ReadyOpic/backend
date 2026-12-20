# OPic 연습

OPIc 영어 말하기 시험을 혼자 연습하는 웹 앱입니다.

0. **Google로 로그인**합니다. 연습 기록은 로그인한 사람마다 따로 저장됩니다.
1. **시작**을 누르면 Gemini가 실제 OPIc과 비슷한 순서로 문제 10개를 만들고, 브라우저가 문제를 영어로 읽어 줍니다.
2. 문제마다 **Recording**으로 답을 녹음하고 **Next**를 누르면 녹음이 서버에 올라가고, 서버가 뒤에서 Gemini로 분석합니다.
3. 10번째 문제 뒤 **끝내기**를 누르면 문제별 피드백(내가 한 말, 문법, 발음·톤, 모범 답안, 점수)과 종합 피드백, 예상 등급을 보여 줍니다.
4. **마이페이지**에서 지난 회차를 다시 보고 내 녹음을 들을 수 있습니다.

### 초보자 모드
시작 화면에서 켤 수 있습니다. 문제마다 약 130단어짜리 영어 예시 답안이 함께 나오고, 쉬어 읽을 곳에 `/` 표시가 있습니다.
예시 답안을 보고 따라 읽으면 문법 대신 **발음·톤**과 **끊어 읽기(어디서 쉬었는지)** 를 피드백합니다. 등급은 매기지 않습니다.

---

## 기술 스택

| 구분 | 사용 기술 |
|---|---|
| 백엔드 | Java 25, Spring Boot 4.2, Spring Data JPA, Gradle |
| 로그인 | Spring Security, OAuth2 Client(Google), JWT(jjwt) |
| DB | MySQL 8 (테스트는 H2 메모리 DB) |
| AI | Google Gemini API (`com.google.genai:google-genai`) |
| 프론트엔드 | React 19, Vite, React Router, axios, SCSS |
| 음성 | 녹음: 브라우저 MediaRecorder → WAV 변환 / 읽어 주기: 브라우저 내장 TTS(speechSynthesis) |

---

## 폴더 구조

```
OPic/
├─ build.gradle, settings.gradle, gradlew      # 백엔드 빌드
├─ secrets.properties                          # 내 PC 전용 비밀값 (git에 올라가지 않음)
├─ docs/CODE_REVIEW.md                         # 코드 리뷰 문서
├─ src/main/java/jjs/project/opic/
│  ├─ config/        # SecurityConfig(로그인·API 보호), CORS, 분석용 스레드 풀(AsyncConfig)
│  ├─ controller/    # Exam, History, Audio, Auth(재발급·로그아웃), User(내 정보)
│  ├─ domain/        # 엔티티: User(회원), ExamSession(회차), Question(문제), Answer(답변)
│  │  ├─ common/     # BaseEntity (생성·수정 시간 자동 기록)
│  │  └─ enums/      # SessionStatus, AnswerStatus, Role, SocialType
│  ├─ dto/           # 요청·응답 DTO (파일 하나에 클래스 하나)
│  ├─ exception/     # 예외와 GlobalExceptionHandler
│  ├─ repository/    # Spring Data JPA 리포지토리
│  ├─ response/      # 공통 응답 ResponseData, ResponseCode
│  ├─ security/
│  │  ├─ jwt/        # TokenProvider(발급·검증), JwtFilter, 401·403 응답 핸들러
│  │  └─ oauth2/     # 구글 로그인: 회원 저장(CustomOAuth2UserService), 성공·실패 핸들러
│  ├─ util/          # SecurityUtil (로그인한 userId 꺼내기)
│  └─ service/       # 서비스 인터페이스
│     └─ impl/       # 구현: 시험 진행, Gemini 호출, 답변 분석, 녹음 저장, 기록 조회, 로그인
├─ src/main/resources/application.properties
├─ src/test/         # 테스트 (Gemini는 mock, DB는 H2)
├─ uploads/          # 녹음 파일이 저장되는 곳 (git에 올라가지 않음)
└─ frontend/
   ├─ package.json, vite.config.js, index.html
   └─ src/
      ├─ apis/       # axios 인스턴스(Api.js: 토큰 붙이기·재발급)와 API 함수(exam, history, audio, auth)
      ├─ router/     # 화면 경로(Router.jsx). 로그인 화면 말고는 RequireAuth로 감쌈
      ├─ pages/      # LoginPage, LoginCallbackPage, HomePage, ExamPage, FeedbackPage, MyPage, SessionDetailPage
      ├─ component/  # common(Button, Toggle, SampleAnswer, RequireAuth…), feedback, layout
      ├─ hooks/      # useRecorder(녹음), useSpeech(읽어 주기)
      ├─ styles/     # SCSS (페이지·컴포넌트별 파일, _theme.scss)
      └─ utils/      # 날짜·시간 포맷, 토큰 보관(auth.js)
```

---

## 실행 방법

### 0. 준비물
- **JDK 25** (IntelliJ에서 Project SDK를 25로 맞추면 됩니다)
- **MySQL 8** (로컬에서 3306 포트)
- **Node.js LTS** (프론트엔드용, `node -v`로 확인)
- **Gemini API 키**: [Google AI Studio](https://aistudio.google.com/apikey)에서 발급
- **Google OAuth 클라이언트 ID/비밀번호**: 아래 1-1 참고

### 1. MySQL
MySQL 서버만 켜 두면 됩니다. `opic` 데이터베이스와 테이블은 처음 실행할 때 자동으로 만들어집니다
(`createDatabaseIfNotExist=true`, `ddl-auto=update`).

root가 아닌 계정을 쓰려면 미리 만들어 두세요.
```sql
CREATE USER 'opic'@'localhost' IDENTIFIED BY '비밀번호';
GRANT ALL PRIVILEGES ON opic.* TO 'opic'@'localhost';
```

### 1-1. Google 로그인 준비 (처음 한 번)
1. [Google Cloud Console](https://console.cloud.google.com/)에서 프로젝트를 만들거나 고릅니다.
2. **API 및 서비스 → OAuth 동의 화면**: 사용자 유형 *외부*, 앱 이름과 이메일만 넣고 저장. 테스트 중이면 *테스트 사용자*에 내 구글 계정을 추가합니다.
3. **API 및 서비스 → 사용자 인증 정보 → 사용자 인증 정보 만들기 → OAuth 클라이언트 ID**
   - 애플리케이션 유형: **웹 애플리케이션**
   - 승인된 리디렉션 URI: **`http://localhost:8080/login/oauth2/code/google`** (백엔드 주소. 글자 하나라도 다르면 `redirect_uri_mismatch` 오류)
4. 만들어진 **클라이언트 ID**와 **클라이언트 보안 비밀번호**를 아래 `secrets.properties`에 넣습니다.

로그인 흐름: 프론트 로그인 버튼 → 백엔드 `/oauth2/authorization/google` → 구글 로그인 → 백엔드 `/login/oauth2/code/google`
→ 백엔드가 회원 저장 후 JWT 발급 → 프론트 `/login/callback#accessToken=...`(토큰 저장) → 처음 화면.

### 2. 비밀값 설정
프로젝트 루트(`build.gradle`이 있는 곳)에 `secrets.properties`를 만들고 적습니다. 이 파일은 `.gitignore`에 들어 있습니다.
```properties
GEMINI_API_KEY=여기에_API_키
DB_PASSWORD=MySQL_비밀번호
# root가 아니면
# DB_USERNAME=opic

GOOGLE_CLIENT_ID=구글_클라이언트_ID
GOOGLE_CLIENT_SECRET=구글_클라이언트_보안_비밀번호
JWT_SECRET=아래_명령으로_만든_값
```

`JWT_SECRET`은 토큰 서명 키입니다. 64바이트 이상 랜덤 값을 Base64로 만들어 넣습니다(PowerShell):
```powershell
[Convert]::ToBase64String((1..64 | ForEach-Object { Get-Random -Maximum 256 }) -as [byte[]])
```
이 값이 바뀌면 이미 발급된 토큰이 모두 무효가 되어 다시 로그인해야 합니다.

환경변수로 넣어도 됩니다(PowerShell):
```powershell
$env:GEMINI_API_KEY = "여기에_API_키"
$env:DB_PASSWORD    = "MySQL_비밀번호"
```

| 이름 | 필수 | 기본값 | 설명 |
|---|---|---|---|
| `GEMINI_API_KEY` | 예 | 없음 | 없으면 시작 버튼에서 "GEMINI_API_KEY 환경변수가 설정되지 않았습니다." 오류 |
| `GOOGLE_CLIENT_ID` | 예 | 없음 | 없으면 백엔드가 시작되지 않음 ("Client id ... must not be empty") |
| `GOOGLE_CLIENT_SECRET` | 예 | 없음 | 구글 OAuth 클라이언트 보안 비밀번호 |
| `JWT_SECRET` | 예 | 없음 | 없으면 백엔드가 시작되지 않음 ("jwt.secret이 비어 있습니다") |
| `FRONTEND_URL` | 아니요 | `http://localhost:5173` | 로그인 후 돌아갈 프론트 주소 |
| `DB_PASSWORD` | 예 | 빈 값 | MySQL 비밀번호 |
| `DB_USERNAME` | 아니요 | `root` | MySQL 사용자 |
| `GEMINI_MODEL` | 아니요 | `gemini-3.5-flash-lite` | 사용할 Gemini 모델 |
| `STORAGE_PATH` | 아니요 | `./uploads` | 녹음 파일 저장 폴더 |
| `CORS_ORIGINS` | 아니요 | `http://localhost:5173` | 백엔드를 부를 수 있는 프론트 주소 |
| `DB_URL` | 아니요 | `jdbc:mysql://localhost:3306/opic?...` | MySQL 접속 주소 |
| `DDL_AUTO` | 아니요 | `update` (prod는 `validate`) | 테이블 자동 생성/변경 방식 |
| `GOOGLE_REDIRECT_URI` | 아니요 | 요청 주소 기준 `/login/oauth2/code/google` | 구글이 로그인 후 돌려보낼 백엔드 주소 |
| `PORT` | 아니요 | `8080` | 백엔드 포트 |

### 3. 백엔드 실행 (http://localhost:8080)
IntelliJ에서 `OPicApplication`을 실행하거나, 터미널에서:
```powershell
./gradlew bootRun
```

### 4. 프론트엔드 실행 (http://localhost:5173)
```powershell
cd frontend
npm install      # 처음 한 번만
npm run dev
```
브라우저에서 http://localhost:5173 을 엽니다. 마이크 권한을 허용해야 녹음할 수 있습니다.

프론트는 백엔드 `http://localhost:8080`을 직접 부릅니다. 다른 주소를 쓰려면 `frontend/.env`에 적습니다.
```
VITE_API_BASE=http://localhost:8080
```

### 5. 테스트
```powershell
./gradlew test
```
- H2 메모리 DB와 mock Gemini를 쓰므로 MySQL, API 키 없이 돌아가고 Gemini 요금이 나가지 않습니다.
- 구글 키도 테스트용 가짜 값을 쓰므로 필요 없습니다. 실제 구글 로그인은 직접 브라우저에서 확인해야 합니다.
- 결과 보고서: `build/reports/tests/test/index.html`

---

## API

모든 응답(오디오 파일 제외)은 아래 형태로 감싸져 있습니다. 화면에는 `data`를 쓰고, 실패하면 `message`를 보여 줍니다.
```json
{
  "status": 200,
  "message": "SUCCESS - 회차 목록 조회 성공",
  "code": "READ_HISTORY",
  "timestamp": "2026. 12. 14. 오후 9:30",
  "data": { }
}
```

**로그인 필요(JWT O)** 표시가 있는 API는 헤더에 `Authorization: Bearer {accessToken}`이 있어야 합니다. 없거나 잘못되면 401.
각 API는 로그인한 사람의 회차·녹음만 다룹니다. 남의 회차 id를 넣으면 없는 회차처럼 404가 됩니다.

| 메서드 | 경로 | 요청 | 설명 | 성공 |
|---|---|---|---|---|
| GET | `/oauth2/authorization/google` | (페이지 이동) | 구글 로그인 시작 [JWT X] | 302 |
| POST | `/reissue` | body `{ "accessToken": "만료된 토큰", "refreshToken": "..." }` | Access Token 재발급 [JWT X] | 200 |
| POST | `/logout` | | 로그아웃: 서버의 Refresh Token 삭제 [JWT O] | 200 |
| GET | `/users` | | 내 정보 (이름, 이메일, 사진) [JWT O] | 200 |
| POST | `/exams` | body `{ "beginnerMode": true }` (생략하면 일반 모드) | 새 회차 + 문제 10개 생성 [JWT O] | 201 |
| POST | `/exams/answer` | multipart: `sessionId`, `questionId`, `audio`(파일) | 녹음 업로드, 뒤에서 분석 시작. 같은 문제를 다시 올리면 덮어씀 | 202 |
| POST | `/exams/complete` | body `{ "sessionId": 1 }` | 남은 분석을 기다린 뒤 종합 피드백 생성 (1~2분 걸릴 수 있음). 이미 끝난 회차면 저장된 결과를 돌려줌 | 200 |
| GET | `/exams/{sessionId}/feedback` | | 회차 피드백 조회 (지금 프론트에서는 쓰지 않음) | 200 |
| GET | `/history` | | 끝난 회차 목록 (최신 회차가 먼저) | 200 |
| GET | `/history/{sessionId}` | | 회차 상세: 문제별 답변과 피드백 | 200 |
| GET | `/audio/{answerId}` | | 녹음 파일 자체 (감싸지 않음) | 200 |

`/exams/...`, `/history/...`, `/audio/...`는 모두 [JWT O]입니다.

오류 응답:

| 상태 | code | 언제 |
|---|---|---|
| 400 | `BAD_REQUEST` | 빈 녹음, 오디오가 아닌 파일, 이미 끝난 회차에 업로드, 답변 없이 끝내기, 잘못된 JSON·파라미터 |
| 401 | `UNAUTHORIZED` | 로그인 안 함 (토큰 없음) |
| 401 | `TOKEN_EXPIRED` | Access Token 만료 → 프론트가 자동으로 `/reissue` 후 다시 요청 |
| 401 | `TOKEN_ERROR` | 잘못된 토큰, 재발급 실패 → 프론트가 로그인 화면으로 보냄 |
| 404 | `NOT_FOUND` | 없는 회차·문제·답변·녹음 파일, 없는 경로 |
| 413 | `CONTENT_TOO_LARGE` | 녹음 파일이 20MB 초과 |
| 502 | `GEMINI_ERROR` | Gemini 호출 실패 (429·5xx는 서버가 최대 3번 다시 시도) |
| 500 | `INTERNAL_SERVER_ERROR` | 그 밖의 서버 오류 |

---

## 알아 둘 점
- 로그인한 사람만 시험·기록·듣기 API를 쓸 수 있습니다. 다만 구글 계정만 있으면 누구나 가입되므로, 인터넷에 올리기 전에는 사용량 제한(하루 회차 수 등)이 더 필요합니다(`docs/CODE_REVIEW.md` 4장).
- 토큰은 브라우저 `sessionStorage`에 저장됩니다. 탭을 닫으면 다시 로그인해야 합니다. Access Token은 2시간, Refresh Token은 2주 동안 유효합니다.
- 로그인 기능 전에 만든 회차는 주인이 없어서(`exam_session.user_id`가 NULL) 아무에게도 보이지 않습니다. 내 계정으로 옮기려면 한 번 로그인한 뒤 MySQL에서:
  ```sql
  -- 내 회원 번호 확인
  SELECT user_id, email FROM users;
  -- 주인 없는 회차를 내 계정으로 (1을 위에서 본 user_id로 바꿈)
  UPDATE exam_session SET user_id = 1 WHERE user_id IS NULL;
  ```
- 녹음은 `uploads/` 폴더에 파일로 저장되고 DB에는 경로만 들어갑니다.
- 배포 방법은 아래 **배포** 장에 있습니다.

---

## 배포

어디에 올리든(AWS, 개인 서버 등) 방법은 같습니다. 백엔드는 `prod` 프로필과 환경변수로, 프론트는 빌드할 때 백엔드 주소를 넣어 정적 파일로 올립니다.
아래 예시는 프론트 `https://opic.example.com`, 백엔드 `https://api.opic.example.com` 기준입니다.

### 1. 백엔드
```bash
./gradlew bootJar            # build/libs/OPic-0.0.1-SNAPSHOT.jar
java -jar OPic-0.0.1-SNAPSHOT.jar   # JDK 25 필요
```
서버에 아래 환경변수를 넣습니다. 예시는 루트의 `.env.example`에 있습니다.

| 이름 | 예시 | 설명 |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` | 배포 설정(`application-prod.properties`)을 켭니다 |
| `DB_URL` | `jdbc:mysql://DB주소:3306/opic?serverTimezone=Asia/Seoul&characterEncoding=UTF-8` | 배포 DB |
| `DB_USERNAME`, `DB_PASSWORD` | | DB 계정 |
| `GEMINI_API_KEY` | | Gemini 키 |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | | 구글 OAuth (로컬과 같은 클라이언트를 써도 됨) |
| `JWT_SECRET` | | 로컬과 **다른** 새 값으로 만드세요 |
| `FRONTEND_URL` | `https://opic.example.com` | 로그인 후 돌아갈 프론트 주소 |
| `CORS_ORIGINS` | `https://opic.example.com` | 여러 개면 쉼표로 |
| `STORAGE_PATH` | `/var/opic/uploads` | 녹음 파일 폴더. 서버를 다시 만들어도 남는 디스크(볼륨)에 두세요 |
| `GOOGLE_REDIRECT_URI` | `https://api.opic.example.com/login/oauth2/code/google` | 선택. 프록시 뒤에서 주소가 틀리게 잡힐 때만 |

- `prod`에서는 위 값에 기본값이 없어서, 하나라도 빠지면 서버가 시작되지 않고 어떤 값이 빠졌는지 로그에 나옵니다.
- `prod`는 `ddl-auto=validate`라서 테이블을 바꾸지 않습니다. **빈 DB에 처음 올릴 때만** `DDL_AUTO=update`로 한 번 띄워 테이블을 만들고, 그다음부터는 지웁니다.
- Nginx나 로드밸런서 뒤에 두면 `X-Forwarded-*` 헤더를 넘겨 주세요(`server.forward-headers-strategy=framework`가 켜져 있음). 그래야 구글 로그인 주소가 `https`로 잡힙니다.

### 2. 구글 로그인
Google Cloud Console의 OAuth 클라이언트 → **승인된 리디렉션 URI**에 배포 주소를 추가합니다.
```
https://api.opic.example.com/login/oauth2/code/google
```
OAuth 동의 화면이 *테스트* 상태면 테스트 사용자만 로그인됩니다. 다른 사람도 쓰게 하려면 *프로덕션*으로 게시하세요.

### 3. 프론트엔드
```bash
cd frontend
cp .env.example .env.production   # VITE_API_BASE=https://api.opic.example.com 으로 수정
npm ci
npm run build                     # dist/ 폴더를 정적 호스팅(S3, Nginx 등)에 올림
```
- 백엔드 주소는 빌드할 때 들어가므로, 주소를 바꾸면 다시 빌드해야 합니다.
- 화면 주소(`/login/callback`, `/history` 등)로 바로 들어와도 열리게, 없는 경로는 `index.html`을 돌려주도록 호스팅을 설정하세요. Nginx: `try_files $uri /index.html;`
- 마이크 녹음은 **https**에서만 됩니다(localhost 제외).


### AWS EC2 한 대에 올리기 (Docker)
MySQL, 백엔드, Nginx(프론트 + https)를 `docker-compose.yml` 하나로 띄웁니다. 관련 파일: `Dockerfile`(백엔드), `deploy/nginx/`(프론트 빌드 + Nginx 설정), `deploy/.env.example`.
주소는 프론트 `opic.example.com`, 백엔드 `api.opic.example.com` 두 개를 씁니다.

1. **EC2 만들기**: Ubuntu 24.04, `t3.small` 이상(빌드에 메모리가 필요), 디스크 20GB. 보안 그룹 인바운드는 22(내 IP만), 80, 443.
   탄력적 IP를 붙이고, 도메인 DNS에 A 레코드 두 개(`opic`, `api.opic`)를 그 IP로 등록합니다.
2. **Docker 설치** (EC2 접속 후)
   ```bash
   curl -fsSL https://get.docker.com | sudo sh
   sudo usermod -aG docker $USER && newgrp docker
   ```
3. **https 인증서** (80 포트가 비어 있을 때, 처음 한 번)
   ```bash
   sudo apt install -y certbot
   sudo certbot certonly --standalone -d opic.example.com -d api.opic.example.com
   sudo mkdir -p /var/www/certbot
   ```
   갱신: `sudo certbot renew --webroot -w /var/www/certbot --deploy-hook "docker compose -f ~/OPic/docker-compose.yml exec nginx nginx -s reload"` 를 cron에 넣습니다.
4. **코드와 비밀값**
   ```bash
   git clone <저장소 주소> OPic && cd OPic
   cp deploy/.env.example .env && nano .env   # 도메인, DB 비밀번호, 키들을 채움
   ```
   처음에는 `.env`에서 `DDL_AUTO=update` 주석을 풀어 테이블을 만들게 합니다.
5. **띄우기**
   ```bash
   docker compose up -d --build
   docker compose logs -f backend    # "Started OPicApplication" 이 나오면 성공
   ```
   테이블이 생기면 `.env`의 `DDL_AUTO=update`를 다시 주석 처리하고 `docker compose up -d backend`.
6. **구글 콘솔**: 승인된 리디렉션 URI에 `https://api.opic.example.com/login/oauth2/code/google`, 승인된 JavaScript 원본에 `https://opic.example.com` 추가.

- 업데이트: `git pull && docker compose up -d --build`
- DB와 녹음 파일은 Docker 볼륨(`mysql-data`, `audio-data`)에 남아서, 컨테이너를 다시 만들어도 지워지지 않습니다. EC2 자체를 지우면 사라지니 EBS 스냅샷으로 백업하세요.
