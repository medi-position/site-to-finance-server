package com.example.site_to_finance_server.location.port;

import com.example.site_to_finance_server.common.Specialty;
import com.example.site_to_finance_server.location.FactorContribution;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;

/** AI팀이 내보내는 정적 스코어링 데이터셋 파일의 행 하나(JSON 역직렬화 전용). */
public record LocationScoreRawRow(
        Specialty specialty,
        String zoneId,
        String dongName,
        BigDecimal lat,
        BigDecimal lng,
        @JsonProperty("survival_5y") BigDecimal survival5y,
        @JsonProperty("pd_1y") BigDecimal pd1y,
        BigDecimal survPct,
        BigDecimal revMonthMin,
        BigDecimal revMonthMax,
        BigDecimal depositEst,
        List<FactorContribution> factors) {
}
