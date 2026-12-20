<br>
<div align="center">
  <img src="https://github.com/user-attachments/assets/955f700d-d9ff-4fbf-8806-de5f7a33c19b" width="193" height="193" />
  <h3 align="center">ReadyOpic</h3>
  <p align="center">
    AI 오픽 모의고사 및 말하기 피드백 서비스<br>
    <a href="https://github.com/ReadyOpic"><strong>Repository »</strong></a>
  </p>
</div>
<br>


## 🔍 Introduction

### Description
최근 영어 회화의 중요성이 매우 높아지고있는 추세입니다.<br>
이를 위해, Opic 시험 환경과 유사하게 세팅하여 영어 회화를 피드백 받는 플랫폼을 제공합니다.<br>
이 플랫폼으로 자신의 회화 실력을 향상시키고 문법, 톤, 발음 등의 피드백을 극대화하고자 합니다.

### Main Feature
- 소셜 로그인&nbsp;:&nbsp;&nbsp;Google을 통한 간편한 로그인 제공
- 시험 예제 제공&nbsp;:&nbsp;&nbsp;선택한 주제가 적용된 예시 문제 제공
- AI 피드백&nbsp;:&nbsp;&nbsp;문제마다 또는 전체 문제 후 AI 종합피드백
- 음성 녹음 및 재생&nbsp;:&nbsp;&nbsp;본인의 발음 및 톤 확인을 위한 기능 제공
- 초보자 모드 지원&nbsp;:&nbsp;&nbsp;영어 회화 초보를 위한 예제에 대한 예시 답안 지원
- 회차 보관&nbsp;:&nbsp;&nbsp;종합 피드백, 음성녹음 저장을 통한 복습 지원 
<br>


## 📄 Documents


## 기술 스택


Backend|Security|Database|Deployment|AI
|:------:|:------:|:------:|:------:|:------:|
|<img src="https://smartcart-s3-bucket.s3.ap-northeast-2.amazonaws.com/badge_SpringBoot.svg" alt="[ Spring Boot ]"/><br><img src="https://img.shields.io/badge/Java-007396?style=flat-square&logo=coffeeScript&logoColor=white"/><br>|<img src="https://smartcart-s3-bucket.s3.ap-northeast-2.amazonaws.com/badge_SpringSecurity.svg" alt="[ Spring Security ]"/><br><img src="https://smartcart-s3-bucket.s3.ap-northeast-2.amazonaws.com/badge_JSONWebToken.svg" alt="[ JSON Web Token ]"/><br><img src="https://img.shields.io/badge/OAuth2-3423A6?style=flat-square&logo=Authelia&logoColor=white"/>|<img src="https://img.shields.io/badge/MySQL-4479A1?style=flat-square&logo=MySQL&logoColor=white"/><br>|<img src="https://smartcart-s3-bucket.s3.ap-northeast-2.amazonaws.com/badge_AmazonAWS.svg" alt="[ Amazon AWS ]"/>|<img src="https://img.shields.io/badge/Gemini-8E75B2?style=flat-square&logo=googlegemini&logoColor=white"/>

```
- Frontend : React, JavaScript, Vite
- Backend : Spring Boot, Java | Security, JWT, OAuth2
- Database : MySQL
- AI : Google Gemini
```
&#8594;&nbsp;&nbsp;***BE Version***&nbsp;:&nbsp;&nbsp;Java 25, Spring Boot 4.2.0
### Structure
```
## Backend ##
  ├─ config        
  ├─ domain        : 엔티티
  │  ├─ common     : BaseEntity
  │  └─ enums      
  ├─ dto           
  ├─ exception     : 예외와 Exception 핸들러
  ├─ repository    
  ├─ response      : 공통 응답
  ├─ security
  │  ├─ jwt        : 토큰처
  |  |   └── handler
  │  └─ oauth2     : 구글 로그인
  |      └── handler
  ├─ util          
  └─ service       
     └─ impl       
```

