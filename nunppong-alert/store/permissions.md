# 권한 사용 사유 (스토어 심사 제출용)

앱이 요청하는 권한은 모두 코드에서 실제로 쓰입니다. 쓰이지 않는 권한은 없습니다.

| 권한 | 왜 필요한가 | 쓰는 곳 |
|---|---|---|
| ACCESS_FINE_LOCATION / ACCESS_COARSE_LOCATION | 현재 위치와 가까운 단속 카메라 사이의 거리·진행 방향을 계산 | 운전 서비스 |
| ACCESS_BACKGROUND_LOCATION | 다른 앱을 쓰거나 화면이 꺼진 운전 중에도 경고가 나와야 함. 사용자가 시작한 동안(알림창 표시)만 사용 | 운전 서비스 |
| FOREGROUND_SERVICE, FOREGROUND_SERVICE_LOCATION | 운전 중 위치를 계속 읽는 서비스(알림창에 "작동 중" 표시) | 운전 서비스 |
| POST_NOTIFICATIONS | 작동 중 알림 표시 | 운전 서비스 |
| SYSTEM_ALERT_WINDOW (다른 앱 위에 표시) | 다른 앱 화면 가장자리에 경고 테두리와 거리 표시. 이 앱의 핵심 기능 | 오버레이 |
| WAKE_LOCK | 큰 경고 때 화면을 잠깐 켬 | 운전 서비스 |
| BLUETOOTH_CONNECT (BLUETOOTH, Android 11 이하) | 사용자가 고른 차량 블루투스에 연결되면 앱을 자동 시작(선택 기능) | 자동 시작 |
| REQUEST_COMPANION_RUN_IN_BACKGROUND, REQUEST_COMPANION_START_FOREGROUND_SERVICES_FROM_BACKGROUND, REQUEST_OBSERVE_COMPANION_DEVICE_PRESENCE | 차량 기기 연결/해제를 백그라운드에서 감지해 자동 시작(선택 기능) | 자동 시작 |
| ACTIVITY_RECOGNITION (+ Google Play 서비스 동일 권한) | 운전 시작 감지(선택 기능) | 자동 시작 |
| RECEIVE_BOOT_COMPLETED | 재부팅 뒤 자동 시작 설정 복구 | 자동 시작 |
| REQUEST_IGNORE_BATTERY_OPTIMIZATIONS | 절전 때문에 운전 중 경고가 끊기지 않게 사용자에게 예외 허용을 요청(사용자가 직접 수락) | 설정 화면 |
| INTERNET, ACCESS_NETWORK_STATE | 단속 카메라 자료 갱신 파일을 GitHub에서 내려받음(Wi-Fi일 때). 사용자 데이터 전송 없음 | 자료 갱신 |

## 구글 플레이 신고서 작성 메모
- **백그라운드 위치 선언**: 핵심 기능이 "운전 중 화면이 꺼져 있거나 다른 앱을 쓰는 동안에도 단속 카메라 경고"이기 때문. 시연 영상에는 앱 시작 → 다른 앱 위로 경고가 뜨는 장면을 담는다.
- **포그라운드 서비스(위치)**: 운전 중 위치 추적 서비스. 알림창에 항상 표시.
- **다른 앱 위에 표시**: 경고 표시 자체가 기능.
- **데이터 보안 항목**: 수집·공유하는 사용자 데이터 없음(위치는 기기 안에서만 처리, 전송 안 함).
- **실시간 위치 + 안전 관련 앱**이므로 설명에 "운전 중에는 조작하지 마세요", "도로의 실제 표지와 제한속도가 우선입니다"를 넣는다.
