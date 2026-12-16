# WaterAPI

상하수도 시설의 점검일지를 AI가 분석하고, 점검자가 원문과 비교해 확정하는 웹 서비스입니다. 혼자 만든 개인 프로젝트입니다.

**Java 17, Spring Boot 4.1, Spring Data JPA, Thymeleaf, MySQL, Flyway, OpenAI API, Docker, AWS**

## 주요 기능

- 펌프, 배관, 밸브, 수질 센서마다 다른 점검표로 일지 작성
- 저장한 점검 내용을 AI로 분석해 위험도와 권장 조치 제안
- 점검자가 AI 제안을 그대로 확정하거나 수정해서 확정
- 확정된 위험도를 기준으로 목록 조회와 대시보드 집계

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

## 테스트와 배포

- GitHub Actions에서 일반 테스트, MySQL 테스트, Docker Compose 실행 테스트를 돌립니다.
- Docker 이미지를 ECR에 올려 EC2에서 실행하고, 비공개 RDS MySQL에 연결해 봤습니다. 배포는 직접 했고 AWS에서는 Stub으로 분석 흐름을 시험했습니다.
- 지금은 AWS 서버를 중지해 공개 데모가 없습니다.

## 아직 없는 기능

- 로그인과 권한
- 담당자별 확정 기록
- 확정한 내용 다시 고치기
- AI 분석의 정확도 평가

## 문서

- [구현 설명](docs/README.md)
- [테스트와 AWS 실행 결과](docs/VERIFICATION.md)
- [AI 도구 사용 기록](docs/AI_WORKFLOW.md)
