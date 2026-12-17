-- AI 분석 결과를 확정한 사람 기록
-- 로그인 기능 이전에 확정된 기록은 누가 확정했는지 알 수 없으므로 NULL로 남긴다.
ALTER TABLE ai_analysis
    ADD COLUMN confirmed_by_id BIGINT NULL,
    ADD CONSTRAINT fk_ai_analysis_confirmed_by FOREIGN KEY (confirmed_by_id) REFERENCES app_users (id);
