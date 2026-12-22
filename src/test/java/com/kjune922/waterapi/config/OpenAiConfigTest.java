package com.kjune922.waterapi.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * API 키 값 검사.
 * Git Bash에서 키를 입력하거나 복사할 때 끝에 줄바꿈이 붙으면, 예전에는 분석할 때가 되어서야
 * 헤더를 만들지 못해 실패했고 화면에는 엉뚱하게 "입력 보완 필요"가 보였다.
 */
class OpenAiConfigTest {

    @Test
    void 키_앞뒤의_줄바꿈과_공백은_지우고_사용한다() {
        assertThat(new OpenAiConfig().openAiRestClient("  sk-test-key\r\n")).isNotNull();
    }

    @Test
    void 키_중간에_공백이_있으면_서버를_켤_때_바로_알린다() {
        assertThatThrownBy(() -> new OpenAiConfig().openAiRestClient("sk-test key"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("공백이나 줄바꿈");
    }

    @Test
    void 키가_비어_있으면_서버를_켤_때_바로_알린다() {
        assertThatThrownBy(() -> new OpenAiConfig().openAiRestClient(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("OPENAI_API_KEY");
    }
}
