-- 역발행 요청 이력. 외부 API를 호출하기 전에 REQUESTED로 먼저 저장하고, 응답을 받으면 결과를 갱신한다.
CREATE TABLE IF NOT EXISTS invoice (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    requester_id            VARCHAR(50),
    document_kind           VARCHAR(30),
    amend_reason            VARCHAR(30),
    original_approval_id    VARCHAR(100),
    delivery_target         VARCHAR(30),
    taxation                VARCHAR(30),
    settlement              VARCHAR(30),
    written_on              VARCHAR(8),

    supply_total            NUMERIC(18, 0),
    tax_total               NUMERIC(18, 0),
    grand_total             NUMERIC(18, 0),
    paid_cash               NUMERIC(18, 0),
    paid_check              NUMERIC(18, 0),
    paid_note               NUMERIC(18, 0),
    paid_credit             NUMERIC(18, 0),

    supplier_business_no    VARCHAR(10),
    supplier_name           VARCHAR(200),
    supplier_ceo            VARCHAR(100),
    supplier_business_type  VARCHAR(200),
    supplier_business_item  VARCHAR(200),
    supplier_postcode       VARCHAR(5),
    supplier_address        VARCHAR(300),
    supplier_address_detail VARCHAR(300),
    supplier_contact        VARCHAR(100),
    supplier_phone          VARCHAR(20),
    supplier_email          VARCHAR(200),

    buyer_business_no       VARCHAR(10),
    buyer_name              VARCHAR(200),
    buyer_ceo               VARCHAR(100),
    buyer_business_type     VARCHAR(200),
    buyer_business_item     VARCHAR(200),
    buyer_postcode          VARCHAR(5),
    buyer_address           VARCHAR(300),
    buyer_address_detail    VARCHAR(300),
    buyer_contact           VARCHAR(100),
    buyer_phone             VARCHAR(20),
    buyer_email             VARCHAR(200),

    note                    TEXT,
    sms_requested           BOOLEAN      NOT NULL DEFAULT FALSE,

    status                  VARCHAR(20)  NOT NULL DEFAULT 'REQUESTED'
        CHECK (status IN ('REQUESTED', 'SUCCESS', 'FAILED', 'UNKNOWN')),
    outcome_code            VARCHAR(50),
    outcome_message         TEXT,
    approval_number         VARCHAR(100),
    -- 같은 거래를 두 번 보내지 않도록 비교하는 값
    content_hash            CHAR(64),
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS invoice_line (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    invoice_id  BIGINT NOT NULL REFERENCES invoice (id) ON DELETE CASCADE,
    line_no     VARCHAR(10),
    year        VARCHAR(4),
    month       VARCHAR(2),
    day         VARCHAR(2),
    product     VARCHAR(300),
    spec        VARCHAR(200),
    quantity    NUMERIC(18, 0),
    unit_price  NUMERIC(18, 0),
    supply      NUMERIC(18, 0),
    tax         NUMERIC(18, 0),
    note        TEXT
);

CREATE INDEX IF NOT EXISTS idx_invoice_content_hash ON invoice (content_hash);
CREATE INDEX IF NOT EXISTS idx_invoice_line_invoice_id ON invoice_line (invoice_id);
