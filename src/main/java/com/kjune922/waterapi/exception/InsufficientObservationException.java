package com.kjune922.waterapi.exception;

/**
 * 점검 내용에 판단할 관찰 정보가 부족해서 분석할 수 없을 때 던진다.
 * 사용자가 입력을 보완하면 해결되는 문제라 "입력 보완 필요"로 안내한다.
 *
 * 예전에는 일반 IllegalArgumentException을 썼는데, API 키 설정 오류처럼 사용자 입력과 상관없는
 * IllegalArgumentException까지 "입력 보완 필요"로 보이는 문제가 있어서 전용 예외로 나눴다.
 * (IllegalArgumentException을 상속해서, 잘못된 입력이라는 의미와 기존 처리 방식은 그대로 유지한다)
 */
public class InsufficientObservationException extends IllegalArgumentException {

    public InsufficientObservationException(String message) {
        super(message);
    }
}
