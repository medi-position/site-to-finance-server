-- 진료과별 개원비용 참조표 시딩 데이터 (finance-spec.md 3절 ③ COST_TABLE, 7절).
-- 테스트 전용 — @DataJpaTest는 spring.datasource 설정과 무관하게 내장 H2로 자동 교체되므로
-- 여기서는 H2 MERGE 문법을 그대로 쓴다. 운영/로컬(MySQL)용은 src/main/resources/data.sql.
-- 두 파일은 반드시 같은 값을 유지해야 한다 — 값을 바꾸면 양쪽 다 바꿀 것.
MERGE INTO specialty_cost_reference (specialty, interior_raw, equip_raw, k_interior, k_equip, last_verified_at)
    KEY (specialty)
    VALUES ('ORTHOPEDICS', 13000, 26285, 1.85, 1.20, DATE '2026-07-31');

MERGE INTO specialty_cost_reference (specialty, interior_raw, equip_raw, k_interior, k_equip, last_verified_at)
    KEY (specialty)
    VALUES ('PEDIATRICS', 6000, 13800, 1.85, 1.20, DATE '2026-07-31');

MERGE INTO specialty_cost_reference (specialty, interior_raw, equip_raw, k_interior, k_equip, last_verified_at)
    KEY (specialty)
    VALUES ('DENTAL', 13000, 17500, 1.00, 1.00, DATE '2026-07-31');

MERGE INTO specialty_cost_reference (specialty, interior_raw, equip_raw, k_interior, k_equip, last_verified_at)
    KEY (specialty)
    VALUES ('ORIENTAL_MEDICINE', 6500, 0, 1.00, 1.00, DATE '2026-07-31');

-- 노원구 행정동 19개 규제여부 매핑 — src/main/resources/data.sql과 동일 값(H2 MERGE 문법).
MERGE INTO region_regulation (dong_name, regulated, effective_date) KEY (dong_name) VALUES
    ('월계1동', true, DATE '2025-10-15'),
    ('월계2동', true, DATE '2025-10-15'),
    ('월계3동', true, DATE '2025-10-15'),
    ('공릉1동', true, DATE '2025-10-15'),
    ('공릉2동', true, DATE '2025-10-15'),
    ('하계1동', true, DATE '2025-10-15'),
    ('하계2동', true, DATE '2025-10-15'),
    ('중계본동', true, DATE '2025-10-15'),
    ('중계1동', true, DATE '2025-10-15'),
    ('중계2·3동', true, DATE '2025-10-15'),
    ('중계4동', true, DATE '2025-10-15'),
    ('상계1동', true, DATE '2025-10-15'),
    ('상계2동', true, DATE '2025-10-15'),
    ('상계3·4동', true, DATE '2025-10-15'),
    ('상계5동', true, DATE '2025-10-15'),
    ('상계6·7동', true, DATE '2025-10-15'),
    ('상계8동', true, DATE '2025-10-15'),
    ('상계9동', true, DATE '2025-10-15'),
    ('상계10동', true, DATE '2025-10-15');
