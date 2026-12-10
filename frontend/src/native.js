/**
 * 안드로이드 · iOS 앱(Capacitor)에서만 동작하는 부분. 웹 브라우저에서는 아무것도 하지 않는다.
 *  - 휴대폰 뒤로가기 버튼: 이전 화면으로, 더 갈 곳이 없으면 앱 종료
 *  - 상태바 색: 라이트/다크 테마에 맞춤
 */
import { Capacitor } from '@capacitor/core';

export const isNativeApp = Capacitor.isNativePlatform();

export async function setupNativeApp() {
  if (!isNativeApp) return;
  const { App } = await import('@capacitor/app');
  App.addListener('backButton', ({ canGoBack }) => {
    if (canGoBack) {
      window.history.back();
    } else {
      App.exitApp();
    }
  });
}

/** 테마가 바뀔 때 상태바 배경색 · 글자색을 맞춘다 */
export async function applyStatusBarTheme(mode, backgroundColor) {
  if (!isNativeApp) return;
  try {
    const { StatusBar, Style } = await import('@capacitor/status-bar');
    // Style.Dark = 밝은 글자(어두운 배경용), Style.Light = 어두운 글자(밝은 배경용)
    await StatusBar.setStyle({ style: mode === 'dark' ? Style.Dark : Style.Light });
    if (Capacitor.getPlatform() === 'android') {
      await StatusBar.setBackgroundColor({ color: backgroundColor });
    }
  } catch {
    // 상태바 조절이 안 되는 기기여도 앱은 그대로 동작
  }
}
