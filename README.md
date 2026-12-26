# 전자세금계산서 역발행 데모

![역발행 화면](docs/images/main.png)

거래처 대신 우리 쪽에서 세금계산서를 작성해 보내고, 처리 상태와 발행 내역을 조회하는 웹 애플리케이션입니다.

> 공개용으로 새로 구성한 데모이며 모든 데이터는 가짜입니다. 기본 설정에서는 외부 API와 통신하지 않습니다.

| 역발행 상태 조회 | 세금계산서 조회 |
|---|---|
| ![상태 조회 화면](docs/images/state.png) | ![목록 조회 화면](docs/images/list.png) |

## 역발행이란

세금계산서는 보통 물건을 판 **공급자**가 발행합니다. 역발행은 물건을 산 **공급받는자**가 내용을 먼저 작성해 보내고, 공급자가 확인하고 승인해 발행을 마치는 방식입니다. 거래처가 많은 회사가 매입 세금계산서를 같은 형식으로 관리할 때 씁니다.

## 주요 기능

- **세금계산서 역발행:** 필수값과 이메일 형식 검증, 품목별 공급가액 및 합계 자동 계산, 결과 팝업
- **역발행 상태 조회:** 작성일, 발행일, 전송일 기준으로 최대 31일까지 조회
- **세금계산서 조회:** 매출/매입, 발행유형별 조회와 페이지 넘김
- **요청 이력 저장:** 발행 요청과 결과를 PostgreSQL에 저장
- **가짜 API:** 시간에 따른 상태 변화와 실패 응답 재현

## 실행 방법

Docker Desktop(Docker Compose 2.24 이상)이 필요합니다.

```bash
docker compose up --build
```

http://localhost:8080 에 접속하면 가짜 사용자 "홍길동"으로 자동 로그인됩니다. 8080 포트를 이미 쓰고 있다면 `.env` 파일에 `APP_PORT=8081`처럼 적습니다.

### 사용해 보기

1. 공급자 정보와 품목을 입력하고 **세금계산서 역발행**을 누릅니다. 사업자번호는 `0000000000`처럼 숫자 10자리로 넣습니다.
2. **세금계산서 조회**에서 구분을 **B - 매입**으로 바꿔 조회합니다. 역발행은 우리 회사가 산 거래라서 매입에 나옵니다.
3. **역발행 상태 조회**를 20초 간격으로 눌러 보면 `역발행 요청 → 공급자 승인 → 국세청 전송 완료`로 바뀝니다.

비고에 아래 단어를 넣으면 실패를 재현합니다.

| 비고 | 결과 |
|---|---|
| `#오류` | 입력값 오류로 발행 실패 |
| `#중복` | 중복 발행으로 실패 |
| `#무응답` | API 응답을 받지 못함 |
| `#반려` | 발행은 되지만 20초 뒤 공급자가 반려 |

가짜 API의 데이터는 메모리에 있어 앱을 재시작하면 처음 상태로 돌아갑니다. DB의 요청 이력은 남으며, `docker compose down -v`로 함께 지울 수 있습니다.

### 테스트

JDK 17이 필요합니다.

```bash
./gradlew test
```

## 처리 흐름

```mermaid
sequenceDiagram
    actor U as 사용자
    participant W as 화면
    participant S as InvoiceService
    participant D as PostgreSQL
    participant A as InvoiceApiClient

    U->>W: 내용 입력 후 역발행
    W->>W: 필수값 검증
    W->>S: 발행 요청
    S->>D: 요청 저장 (REQUESTED)
    S->>A: issue
    alt 성공
        A-->>S: 승인번호
        S->>D: SUCCESS
    else 거절
        A-->>S: 오류 코드
        S->>D: FAILED
    else 응답 없음
        A-->>S: API_NO_RESPONSE
        S->>D: UNKNOWN
    end
    S-->>W: 결과
    W-->>U: 결과 팝업
```

## 구조와 설계 이유

```mermaid
flowchart LR
    UI[화면] --> C[InvoiceController] --> S[InvoiceService]
    S --> DB[(PostgreSQL)]
    S --> I{{InvoiceApiClient}}
    I -. 기본값 .-> M[MockInvoiceApiClient]
    I -. INVOICE_API_MODE=http .-> H[HttpInvoiceApiClient]
    F[/field-mapping.json/] --> H
    H --> E[외부 API]
```

- **API 구현을 인터페이스 뒤에 숨겼습니다.** 화면과 서비스는 가짜 API인지 실제 API인지 모릅니다. 구현은 `InvoiceApiConfig` 한 곳에서만 고릅니다.
- **API 명세를 코드에서 분리했습니다.** 주소와 인증 정보는 환경변수로, 필드명과 코드값은 JSON 대응표로 받습니다. 명세를 저장소에 올리지 않아도 되고, 필드명이 바뀌어도 코드를 고치지 않습니다.
- **외부 API를 부르기 전에 요청을 먼저 저장합니다.** 호출 도중 앱이 멈춰도 `REQUESTED` 기록이 남습니다. 외부 호출은 DB 트랜잭션 밖에서 하므로 API가 느려도 DB 연결을 붙잡지 않습니다.
- **"실패"와 "응답 없음"을 구분합니다.** 응답을 못 받았다면 실제로는 발행됐을 수 있습니다. 실패로 처리하면 다시 눌러 중복 발행할 수 있어 `UNKNOWN`으로 따로 남깁니다.
- **로그에 본문을 남기지 않습니다.** 동작 이름, 결과 코드, 걸린 시간만 기록합니다. 이메일, 전화번호, 사업자번호, 토큰은 모든 로그 출력에서 한 번 더 가립니다.
- **로그인은 갈아 끼울 수 있습니다.** `CurrentUserProvider`를 구현한 클래스를 추가하고 `APP_AUTH_MODE`를 `demo`가 아닌 값으로 두면 데모 로그인이 꺼집니다.

## 실제 API 연결 방법

코드는 고치지 않습니다. 아래 두 파일은 `.gitignore`에 있어 커밋되지 않습니다.

1. 예시 파일을 복사합니다.

   ```bash
   cp .env.example .env
   cp config/field-mapping.example.json config/field-mapping.json
   ```

2. `.env`에 `INVOICE_API_MODE=http`와 주소, 경로, 인증 헤더, 토큰, 채널값을 적습니다.
3. `config/field-mapping.json`의 필드명과 코드값을 실제 API 명세에 맞게 바꿉니다.
4. `docker compose up --build`로 실행합니다. 빠진 설정이 있으면 이름을 모두 알려주고 앱이 멈춥니다.

대응표의 요청 부분은 실제로 보낼 JSON 모양 그대로 적습니다.

| 표기 | 뜻 |
|---|---|
| `"$supplier.name"` | 요청의 공급자 상호 |
| `"$taxation\|code:taxation"` | `codes.taxation` 표로 코드값 변환 |
| `"$.quantity\|number"` | 반복 중인 품목의 수량을 숫자로 전송 |
| `{"$each": "lines", "$item": {...}}` | 품목마다 반복 |
| `"고정값"` | 적은 그대로 전송 |

응답 부분에는 성공 판정 기준(`success`), 오류 코드와 메시지 위치(`code`, `message`), 값의 위치(`fields`, `rows`, `rowFields`)를 적습니다.

> 데모 로그인은 접속한 누구나 통과시킵니다. 실제 API에 연결한 상태로 외부에 공개하지 마세요. 기본 설정은 내 컴퓨터에서만 접속됩니다.

지원 범위는 토큰을 헤더에 넣고 JSON을 POST로 주고받는 API입니다. 요청 서명이나 토큰 갱신이 필요한 API라면 `InvoiceApiClient` 구현을 추가해야 합니다.

## 기술 스택

Java 17 · Spring Boot 4 · MyBatis · PostgreSQL 17 · HTML/CSS/JavaScript · Docker Compose · JUnit 5
