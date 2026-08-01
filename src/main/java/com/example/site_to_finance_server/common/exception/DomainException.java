package com.example.site_to_finance_server.common.exception;

/** 도메인 규칙 위반 — 컨트롤러 계층에서 400으로 변환한다(AGENTS.md 검증·예외 규약). */
public class DomainException extends RuntimeException {

    public DomainException(String message) {
        super(message);
    }
}
