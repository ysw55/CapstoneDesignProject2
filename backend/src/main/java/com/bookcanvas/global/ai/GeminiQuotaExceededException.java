package com.bookcanvas.global.ai;

import com.bookcanvas.global.error.BusinessException;
import com.bookcanvas.global.error.ErrorCode;

/**
 * Gemini 호출 한도 초과(429 RESOURCE_EXHAUSTED). 사용자에게는 다른 실패와 똑같이 '지금은 쓸 수 없음'이지만,
 * 백그라운드 작업은 이 예외를 보고 한동안 호출을 멈춘다 (한도를 더 두드리지 않도록).
 */
public class GeminiQuotaExceededException extends BusinessException {

    private final String model;

    public GeminiQuotaExceededException(String model) {
        super(ErrorCode.AI_SUGGESTION_UNAVAILABLE);
        this.model = model;
    }

    public String getModel() {
        return model;
    }
}
