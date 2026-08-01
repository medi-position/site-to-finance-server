-- 진료과별 개원비용 참조표 시딩 데이터 (finance-spec.md 3절 ③ COST_TABLE, 7절).
-- MySQL용 — ON DUPLICATE KEY UPDATE로 재시작해도 멱등하게 동작한다.
-- 원자료: 2008 의협(정형외과·소아청소년과) / 업체견적(치과·한의원).
-- 테스트는 이 파일을 쓰지 않는다 — @DataJpaTest는 내장 H2로 자동 교체되며
-- src/test/resources/data.sql(H2 MERGE 문법)을 대신 쓴다. 값을 바꾸면 양쪽 다 바꿀 것.
INSERT INTO specialty_cost_reference (specialty, interior_raw, equip_raw, k_interior, k_equip, last_verified_at)
    VALUES ('ORTHOPEDICS', 13000, 26285, 1.85, 1.20, DATE '2026-07-31')
    ON DUPLICATE KEY UPDATE
        interior_raw = VALUES(interior_raw),
        equip_raw = VALUES(equip_raw),
        k_interior = VALUES(k_interior),
        k_equip = VALUES(k_equip),
        last_verified_at = VALUES(last_verified_at);

INSERT INTO specialty_cost_reference (specialty, interior_raw, equip_raw, k_interior, k_equip, last_verified_at)
    VALUES ('PEDIATRICS', 6000, 13800, 1.85, 1.20, DATE '2026-07-31')
    ON DUPLICATE KEY UPDATE
        interior_raw = VALUES(interior_raw),
        equip_raw = VALUES(equip_raw),
        k_interior = VALUES(k_interior),
        k_equip = VALUES(k_equip),
        last_verified_at = VALUES(last_verified_at);

INSERT INTO specialty_cost_reference (specialty, interior_raw, equip_raw, k_interior, k_equip, last_verified_at)
    VALUES ('DENTAL', 13000, 17500, 1.00, 1.00, DATE '2026-07-31')
    ON DUPLICATE KEY UPDATE
        interior_raw = VALUES(interior_raw),
        equip_raw = VALUES(equip_raw),
        k_interior = VALUES(k_interior),
        k_equip = VALUES(k_equip),
        last_verified_at = VALUES(last_verified_at);

INSERT INTO specialty_cost_reference (specialty, interior_raw, equip_raw, k_interior, k_equip, last_verified_at)
    VALUES ('ORIENTAL_MEDICINE', 6500, 0, 1.00, 1.00, DATE '2026-07-31')
    ON DUPLICATE KEY UPDATE
        interior_raw = VALUES(interior_raw),
        equip_raw = VALUES(equip_raw),
        k_interior = VALUES(k_interior),
        k_equip = VALUES(k_equip),
        last_verified_at = VALUES(last_verified_at);
