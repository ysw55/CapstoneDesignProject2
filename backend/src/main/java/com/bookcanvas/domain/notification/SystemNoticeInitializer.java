package com.bookcanvas.domain.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 서버 시작 시 이미 보낸 공지 문구를 최신으로 맞추고, 지금의 업데이트 공지를 모든 회원에게 한 번씩 보낸다 (시드 계정 포함, 이미 받은 사람은 건너뜀).
 * 시드 데이터(@Order 1~3)가 만들어진 뒤에 돈다.
 */
@Slf4j
@Component
@Order(5)
@RequiredArgsConstructor
public class SystemNoticeInitializer implements ApplicationRunner {

    private final NotificationService notificationService;

    @Override
    public void run(ApplicationArguments args) {
        try {
            int fixed = notificationService.syncNoticeText(NotificationService.WELCOME)
                    + notificationService.syncNoticeText(NotificationService.CURRENT_UPDATE);
            if (fixed > 0) log.info("[Notification] 이미 보낸 공지 {}건의 문구를 지금 문구로 맞췄어요", fixed);
            int sent = notificationService.publish(NotificationService.CURRENT_UPDATE);
            if (sent > 0) log.info("[Notification] 업데이트 공지 '{}' 를 {}명에게 보냈어요", NotificationService.CURRENT_UPDATE.key(), sent);
        } catch (Exception e) {
            log.warn("[Notification] 업데이트 공지 보내기 실패: {}", e.getMessage());
        }
    }
}
