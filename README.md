# 전자세금계산서 역발행 데모

거래처 대신 우리 쪽에서 세금계산서를 작성해 보내고, 처리 상태와 발행 내역을 조회하는 웹 애플리케이션입니다.

![역발행 작성 화면](docs/images/main.png)

**기술 스택:** Java 17 · Spring Boot 4 · MyBatis · PostgreSQL 17 · HTML/CSS/JavaScript · Docker Compose · JUnit 5

> 공개용으로 새로 구성한 데모이며 모든 데이터는 가짜입니다. 기본 설정에서는 외부 API와 통신하지 않습니다.

## 역발행이란

세금계산서는 보통 물건을 판 **공급자**가 발행합니다. 역발행은 물건을 산 **공급받는자**가 내용을 먼저 작성해 보내고, 공급자가 확인하고 승인해 발행을 마치는 방식입니다. 거래처가 많은 회사가 매입 세금계산서를 같은 형식으로 관리할 때 씁니다.

## 주요 기능

내용을 작성하면 금액이 자동으로 계산되고, 세금계산서 양식으로 확인한 뒤 보냅니다. 보낸 건은 공급자 승인과 국세청 전송까지 상태를 조회할 수 있습니다.

<img src="docs/images/demo.gif" width="640" alt="역발행을 작성하고 양식으로 확인해 보낸 뒤, 상태가 요청에서 승인, 국세청 전송 완료로 바뀌는 과정">

| 중복 발행 차단 | 역발행 상태 | 세금계산서 조회 |
|---|---|---|
| <a href="docs/images/duplicate.png"><img src="docs/images/duplicate.png" width="260" alt="같은 거래를 이미 보냈다는 안내 창"></a> | <a href="docs/images/state.png"><img src="docs/images/state.png" width="260" alt="역발행 상태 화면"></a> | <a href="docs/images/list.png"><img src="docs/images/list.png" width="260" alt="세금계산서 조회 화면"></a> |
| 같은 거래는 막고, 확인한 뒤에만 재발송 | 최대 31일 조회, 상태별 건수와 필터 | 매출/매입 조회, 거래처와 승인번호 검색 |

화면에 보이지 않는 기능도 있습니다.

- **서버 검증:** 필수값, 사업자번호, 품목과 합계 금액, 세액을 발행 전에 다시 확인
- **요청 이력 저장:** 발행 요청과 결과를 PostgreSQL에 저장
- **개인정보 보호:** 이메일, 전화번호, 사업자번호, 토큰을 로그에서 가림
- **가짜 API:** 외부 연결 없이 상태 변화와 실패 응답을 재현

## 전체 아키텍처

<a href="docs/images/architecture.png"><img src="docs/images/architecture.png" width="720" alt="사용자 화면에서 로그인 확인, 업무 서비스, API 연동을 거쳐 PostgreSQL과 외부 API로 이어지는 전체 흐름"></a>

## 처리 흐름

```mermaid
sequenceDiagram
    actor U as 사용자
    participant W as 화면
    participant S as InvoiceService
    participant D as PostgreSQL
    participant A as InvoiceApiClient

    U->>W: 내용 입력
    W->>W: 필수값 검증
    W-->>U: 세금계산서 양식으로 확인
    U->>W: 역발행 요청 보내기
    W->>S: 발행 요청
    S->>S: 값과 금액 검증
    S->>D: 같은 거래가 없으면 요청 저장 (REQUESTED)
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

<details>
<summary>저장 상태와 재발송 규칙</summary>

`invoice.status`는 우리 요청의 처리 결과입니다. 공급자 승인이나 국세청 전송 상태는 저장하지 않고 조회할 때 API에서 받습니다.

| 상태 | 뜻 | 같은 거래를 다시 보내면 |
|---|---|---|
| `REQUESTED` | 저장했고 결과는 아직 없음 | 10분 안에는 차단, 그 뒤에는 확인 후 가능 |
| `SUCCESS` | 발행 요청 성공 | 확인 후 가능 |
| `FAILED` | API가 거절함 | 바로 가능 |
| `UNKNOWN` | 응답이 없거나 해석할 수 없음, 또는 HTTP 5xx | 확인 후 가능 |

</details>

## 설계 이유

- **API 구현을 인터페이스 뒤에 숨겼습니다.** 화면과 서비스는 가짜 API인지 실제 API인지 모릅니다. 구현은 `InvoiceApiConfig` 한 곳에서만 고릅니다.
- **API 명세를 코드에서 분리했습니다.** 주소와 인증 정보는 환경변수로, 필드명과 코드값은 JSON 대응표로 받습니다. 명세를 저장소에 올리지 않아도 되고, 필드명이 바뀌어도 코드를 고치지 않습니다.
- **외부 API를 부르기 전에 요청을 먼저 저장합니다.** 호출 도중 앱이 멈춰도 `REQUESTED` 기록이 남습니다. 외부 호출은 DB 트랜잭션 밖에서 하므로 API가 느려도 DB 연결을 붙잡지 않습니다.
- **"실패"와 "응답 없음"을 구분합니다.** 응답을 못 받았다면 실제로는 발행됐을 수 있습니다. 실패로 처리하면 다시 눌러 중복 발행할 수 있어 `UNKNOWN`으로 따로 남깁니다.
- **같은 거래는 DB에서 막습니다.** 거래 당사자, 작성일, 금액, 품목으로 만든 값을 비교합니다. 비고나 담당자만 바꾼 요청도 같은 거래로 봅니다. 동시에 들어온 요청은 PostgreSQL 잠금으로 하나만 통과합니다. 공급자가 반려한 건은 다시 보내야 하므로, 이전 요청을 확인한 사용자에게는 재발송을 허용합니다.
- **로그에 본문을 남기지 않습니다.** 동작 이름, 결과 코드, 걸린 시간만 기록합니다. 이메일, 전화번호, 사업자번호, 토큰은 모든 로그 출력에서 한 번 더 가립니다.
- **로그인은 갈아 끼울 수 있습니다.** `CurrentUserProvider`를 구현한 클래스를 추가하고 `APP_AUTH_MODE`를 `demo`가 아닌 값으로 두면 데모 로그인이 꺼집니다.

## 실행과 사용

Docker Desktop(Docker Compose 2.24 이상)이 필요합니다.

```bash
docker compose up --build
```

http://localhost:8080 에 접속하면 가짜 사용자 "홍길동"으로 자동 로그인됩니다. 8080 포트를 이미 쓰고 있다면 `.env` 파일에 `APP_PORT=8081`처럼 적습니다.

1. **역발행 작성**에서 공급자 정보와 품목을 입력하고 **내용 확인하기**를 누릅니다. 사업자번호는 `0000000000`처럼 숫자 10자리로 넣습니다.
2. 세금계산서 양식으로 내용을 확인하고 **역발행 요청 보내기**를 누릅니다.
3. **세금계산서 조회**의 매입에서 보낸 건을 확인합니다. 역발행은 우리 회사가 산 거래라서 매입에 나옵니다.
4. **역발행 상태**에서 20초 간격으로 **조회**를 눌러 보면 `역발행 요청 → 공급자 승인 → 국세청 전송 완료`로 바뀝니다.

### 실패 재현하기

같은 내용을 한 번 더 보내면 중복 안내가 나옵니다. 비고에 아래 단어를 넣으면 실패를 재현합니다.

| 비고 | 결과 |
|---|---|
| `#오류` | 입력값 오류로 발행 실패 |
| `#중복` | 중복 발행으로 실패 |
| `#무응답` | API 응답을 받지 못함 |
| `#반려` | 발행은 되지만 20초 뒤 공급자가 반려 |

가짜 API의 데이터는 메모리에 있어 앱을 재시작하면 처음 상태로 돌아갑니다. DB의 요청 이력은 남으며, `docker compose down -v`로 함께 지울 수 있습니다.

## 실제 API 연결

코드는 고치지 않습니다. 아래 두 파일은 `.gitignore`에 있어 커밋되지 않습니다.

1. 예시 파일을 복사합니다.

   ```bash
   cp .env.example .env
   cp config/field-mapping.example.json config/field-mapping.json
   ```

2. `.env`에 `INVOICE_API_MODE=http`와 주소, 경로, 인증 헤더, 토큰, 채널값을 적습니다.
3. `config/field-mapping.json`의 필드명과 코드값을 실제 API 명세에 맞게 바꿉니다.
4. `docker compose up --build`로 실행합니다. 빠진 설정이 있으면 이름을 모두 알려주고 앱이 멈춥니다.

<details>
<summary>필드 대응표 작성법</summary>

대응표의 요청 부분은 실제로 보낼 JSON 모양 그대로 적습니다.

| 표기 | 뜻 |
|---|---|
| `"$supplier.name"` | 요청의 공급자 상호 |
| `"$taxation\|code:taxation"` | `codes.taxation` 표로 코드값 변환 |
| `"$.quantity\|number"` | 반복 중인 품목의 수량을 숫자로 전송 |
| `{"$each": "lines", "$item": {...}}` | 품목마다 반복 |
| `"고정값"` | 적은 그대로 전송 |

응답 부분에는 성공 판정 기준(`success`), 오류 코드와 메시지 위치(`code`, `message`), 값의 위치(`fields`, `rows`, `rowFields`)를 적습니다.

</details>

> 데모 로그인은 접속한 누구나 통과시킵니다. 실제 API에 연결한 상태로 외부에 공개하지 마세요. 기본 설정은 내 컴퓨터에서만 접속됩니다.

지원 범위는 토큰을 헤더에 넣고 JSON을 POST로 주고받는 API입니다. 요청 서명이나 토큰 갱신이 필요한 API라면 `InvoiceApiClient` 구현을 추가해야 합니다.

## 폴더 구조

```
src/main/java/com/example/taxinvoice/
├─ controller/   화면이 부르는 API
├─ service/      검증, 중복 확인, 발행 처리와 기록
├─ client/       외부 API 인터페이스와 구현 선택
│  ├─ mock/      가짜 API
│  └─ http/      실제 API 호출, 필드 대응표 해석
├─ repository/   MyBatis 매퍼
├─ auth/         로그인 확인
└─ logging/      개인정보와 토큰 가리기
src/main/resources/static/   화면
config/                      필드 대응표 예시
db/schema.sql                테이블 정의
```

## 테스트

금액과 세액 검증, 중복 차단과 재발송, 외부 API 오류 처리, 로그 마스킹을 단위 테스트로 확인합니다. JDK 17이 필요하며 DB는 없어도 됩니다.

```bash
./gradlew test
```

## 글꼴 라이선스

화면 글꼴은 [Wanted Sans](https://github.com/wanteddev/wanted-sans)이며 [SIL Open Font License 1.1](src/main/resources/static/fonts/WantedSans-OFL.txt)을 따릅니다.
