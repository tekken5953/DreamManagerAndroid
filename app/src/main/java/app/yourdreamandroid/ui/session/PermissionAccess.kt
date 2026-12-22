package app.yourdreamandroid.ui.session

internal enum class PermissionAccess {
    Request,
    Retry,
    Settings,
    Granted;

    companion object {
        // 재요청 안내가 없으면 이전 요청 여부로 권한 창과 설정 화면을 구분한다.
        fun from(granted: Boolean, showRationale: Boolean, requestedBefore: Boolean): PermissionAccess =
            when {
                granted -> Granted
                showRationale -> Retry
                requestedBefore -> Settings
                else -> Request
            }
    }
}
