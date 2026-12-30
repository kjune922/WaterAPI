# WaterAPI

상하수도 시설의 점검일지를 AI가 분석하고, 점검자가 원문과 비교해 확정하는 웹 서비스입니다. 혼자 만든 개인 프로젝트입니다.

**Java 17, Spring Boot 4.1, Spring Security, Spring Data JPA, Thymeleaf, MySQL, Flyway, OpenAI API, WebSocket(STOMP), Docker, AWS**

## 주요 기능

- 펌프, 배관, 밸브, 수질 센서마다 다른 점검표로 일지 작성
- 저장한 점검 내용을 AI로 분석해 위험도와 권장 조치 제안
- 점검자가 AI 제안을 그대로 확정하거나 수정해서 확정하고, 확정한 사람을 기록
- 확정된 위험도를 기준으로 목록 조회와 대시보드 집계
- AI가 처음 매긴 위험도와 점검자가 확정한 위험도를 비교한 일치율, 과소평가율, 과대평가율
- 로그인과 역할별 권한: 점검자(일지 작성, AI 분석, 확정), 관리자(시설 관리와 전체 기능)
- 확정하면 같은 일지를 보고 있는 다른 사용자 화면에 WebSocket으로 알림
- AI 분석이 실패하면 원인(인증, 사용량 제한, 설정, 서버 오류, 연결 실패, 응답 형식 오류)에 맞는 안내를 보여주고 로그에 원인과 상태 코드를 기록

```mermaid
flowchart LR
    A["점검표 작성"] --> B["AI 분석"]
    B --> C["점검자 검토"]
    C --> D["확정"]
    D --> E["목록, 대시보드"]
    A -- "일지 수정 시 기존 분석 삭제" --> B
```

## 만들면서 해결한 문제

### 1. AI 응답을 기다리는 동안 일지가 바뀌는 문제

분석 도중 일지를 수정하면, 수정 전 내용으로 만든 분석이 새 일지에 붙을 수 있었습니다. 그렇다고 응답이 올 때까지 일지를 잠그면 그동안 수정을 할 수 없습니다.

분석을 시작할 때 일지의 수정 번호를 기억해 두고, 저장하기 직전에만 일지를 잠가 번호를 비교했습니다. 번호가 다르면 저장하지 않습니다. MySQL 테스트에서 AI 응답을 늦추고 그 사이 일지를 수정했을 때 이전 분석은 저장되지 않았습니다.

[AnalysisResultWriter](src/main/java/com/kjune922/waterapi/analysis/AnalysisResultWriter.java)

### 2. 같은 분석을 동시에 확정하는 문제

확정 요청이 겹치면 나중 요청이 먼저 확정한 내용을 덮어쓸 수 있습니다. 검토 대기 상태일 때만 바뀌는 UPDATE 한 문장으로 처리했습니다. 두 요청을 동시에 보내면 하나만 성공하고, 나머지는 409를 받습니다.

[AiAnalysisRepository](src/main/java/com/kjune922/waterapi/analysis/AiAnalysisRepository.java)

### 3. 일지를 고쳐도 예전 분석이 남는 문제

일지 수정과 기존 분석 삭제를 한 트랜잭션으로 묶었습니다. 분석 삭제를 일부러 실패시켰을 때 일지도 수정 전 상태로 돌아갔습니다.

[InspectionReportService](src/main/java/com/kjune922/waterapi/inspection/InspectionReportService.java)

### 4. 목록을 열 때 SQL이 많이 나가는 문제

점검일지마다 시설 이름을 따로 조회하고 있었습니다. `EntityGraph`로 시설을 함께 가져오게 바꿔 SQL이 12회에서 2회로 줄었습니다. 시설이 모두 다른 일지 30건 중 첫 10건을 조회한 기준입니다.

[InspectionReportRepository](src/main/java/com/kjune922/waterapi/inspection/InspectionReportRepository.java)

### 5. 상세 화면의 원문과 분석이 서로 다른 시점의 값인 문제

상세 화면은 일지 원문과 분석 결과를 두 번에 나눠 조회합니다. 두 조회 사이에 다른 요청이 일지를 수정하고 재분석하면, 원문은 예전 값이고 분석은 새 값인 화면이 나올 수 있었습니다. 두 조회를 `REPEATABLE_READ` 읽기 트랜잭션 하나로 묶었습니다. MySQL 테스트에서 두 조회 사이에 다른 연결이 수정과 재분석을 커밋해도, 처음 읽은 시점의 원문과 분석이 함께 보였습니다.

[InspectionReportService](src/main/java/com/kjune922/waterapi/inspection/InspectionReportService.java)

### 6. 확정한 사람을 요청 값으로 바꿀 수 있는 문제

확정한 사람을 화면에서 보낸 값으로 저장하면, 요청을 조작해 다른 사람 이름으로 확정할 수 있습니다. 확정한 사람은 로그인 정보에서만 꺼내 확정과 같은 UPDATE 문장에서 저장했습니다. 요청에 다른 사용자 번호를 넣어도 로그인한 사람으로 저장되는 것을 테스트로 확인했습니다.

[AiAnalysisService](src/main/java/com/kjune922/waterapi/analysis/AiAnalysisService.java)

### 7. 키 설정 오류가 "입력 보완 필요"로 보이는 문제

실제 OpenAI 키로 실행하다 키 설정이 잘못됐는데도 화면에 "입력 보완 필요"가 나왔고, 로그에도 원인이 없었습니다. 관찰 정보 부족은 전용 예외로 분리하고, AI 호출 실패는 HTTP 상태 코드와 예외 종류로 원인을 나눴습니다. 화면에는 관리자에게 문의할 문제와 잠시 후 다시 시도할 문제를 구분해 보여줍니다. 키가 비어 있거나 중간에 공백, 줄바꿈이 있으면 서버가 켜질 때 바로 실패합니다.

[OpenAiInspectionClient](src/main/java/com/kjune922/waterapi/client/OpenAiInspectionClient.java)

### 8. 롤백된 확정이 알림으로 나가는 문제

확정 알림을 커밋 전에 보내면 확정이 롤백돼도 "확정됐다"는 알림이 나갈 수 있습니다. 확정 UPDATE가 한 행을 바꿨을 때만 이벤트를 만들고, `@TransactionalEventListener(AFTER_COMMIT)`으로 커밋 뒤에만 보냈습니다. 확정이 롤백되면 알림이 나가지 않는 것을 테스트로 확인했습니다.

[ConfirmationNoticeSender](src/main/java/com/kjune922/waterapi/notification/ConfirmationNoticeSender.java)

## 실행 방법

Java 17이 필요합니다. 기본 설정은 H2와 고정된 분석값(Stub)을 쓰기 때문에 DB나 API 키 없이 실행됩니다.

```bash
./gradlew bootRun
```

Windows에서는 `.\gradlew.bat bootRun`을 실행하고, 브라우저에서 `http://localhost:8080`을 엽니다.

MySQL로 실행하려면 `.env.example`을 `.env`로 복사해 비밀번호를 바꾼 뒤 Docker Compose를 씁니다.

```bash
docker compose up --build -d
```

로컬 실행과 Docker Compose 실행에서는 시연용 계정이 자동으로 만들어집니다. 점검자 `inspector1`, `inspector2`, 관리자 `admin`이고, 비밀번호는 `DemoUserInitializer`의 기본값입니다. 운영 설정(`prod`)만 쓰면 시연용 계정은 만들어지지 않습니다.

## 테스트와 배포

- GitHub Actions에서 PR과 main 반영 때마다 일반 테스트, MySQL 테스트, Docker Compose 실행 테스트를 돌립니다.
- 보안 테스트는 로그인하지 않은 접근, 역할별 403, CSRF 토큰이 없는 요청 403을 확인합니다.
- Docker 이미지를 ECR에 올려 EC2에서 실행하고, 비공개 RDS MySQL에 연결해 봤습니다. 배포는 직접 했고 AWS에서는 Stub으로 분석 흐름을 시험했습니다. AWS 배포는 로그인 기능을 추가하기 전인 11월에 확인한 결과입니다.
- 지금은 AWS 서버를 중지해 공개 데모가 없습니다.

## 한계와 아직 없는 기능

- 확정한 내용 다시 고치기
- 일지를 수정하면 기존 분석이 삭제되면서 확정한 사람 기록도 함께 사라집니다. 이력을 남기려면 별도 이력 테이블이 필요합니다.
- AI 일치율은 점검자가 확정한 건만 기준으로 계산합니다. 정답이 정해진 평가용 데이터로 모델을 평가한 것은 아닙니다.
- 알림은 서버 메모리 안의 simple broker를 씁니다. 서버가 여러 대가 되면 Redis나 RabbitMQ 같은 외부 브로커가 필요하고, 연결이 끊긴 동안 온 알림은 다시 받지 못합니다.
- 사용자 가입과 계정 관리 화면은 없고, 시연용 계정만 있습니다.

## 문서

- [구현 설명](docs/README.md)
- [테스트와 AWS 실행 결과](docs/VERIFICATION.md)
- [AI 도구 사용 기록](docs/AI_WORKFLOW.md)
