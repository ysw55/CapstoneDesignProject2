package com.bookcanvas.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** {@code @Scheduled} 작업 켜기 (책 완독 테마를 백그라운드에서 AI 테마로 바꾸는 작업 등) */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
