package com.example.site_to_finance_server.location.dto;

import com.example.site_to_finance_server.common.Specialty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Phase 1 요청(AI팀 계약 1절). {@code budget}은 계산에 쓰이지 않는 참고값이다 —
 * 진료과 적합성 안내 문구를 만드는 데만 쓰고 저장하지 않는다.
 *
 * <p>{@code collateral}/{@code existingDebt}도 저장하지 않는다. Phase 2는 이 값들을
 * 사용자에게서 다시 직접 받는다(finance-spec.md 인터페이스②) — 클라이언트가 들고
 * 있다가 Phase 2 호출 시 넘기면 된다.
 */
public record LocationAnalysisRequest(
        @NotNull Specialty specialty,
        BigDecimal budget,
        String preferredDistrict,
        BigDecimal collateral,
        BigDecimal existingDebt) {
}
