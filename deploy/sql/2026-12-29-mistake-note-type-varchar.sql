-- 오답노트 유형 컬럼을 ENUM에서 VARCHAR로 바꾼다. (저장된 값은 그대로 남는다)
-- ENUM이면 유형이 늘어날 때(예: PLURAL) ddl-auto=update가 컬럼을 고쳐 주지 않아 저장이 실패한다.
-- mistake_note 테이블이 이미 있는 DB에서 한 번만 실행한다. 새 DB는 처음부터 VARCHAR로 만들어진다.
ALTER TABLE mistake_note MODIFY COLUMN type VARCHAR(20) NOT NULL;

-- 확인: Type이 varchar(20)이면 된다.
SHOW COLUMNS FROM mistake_note LIKE 'type';
