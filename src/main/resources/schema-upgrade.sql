-- 예전 버전으로 만든 DB에 중복 확인용 컬럼을 더한다. 여러 번 실행해도 안전하다.
ALTER TABLE invoice ADD COLUMN IF NOT EXISTS content_hash CHAR(64);
CREATE INDEX IF NOT EXISTS idx_invoice_content_hash ON invoice (content_hash);
