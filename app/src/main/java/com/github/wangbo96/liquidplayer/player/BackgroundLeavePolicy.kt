package com.github.wangbo96.liquidplayer.player

import com.github.wangbo96.liquidplayer.data.prefs.BackgroundLeaveBehavior

/**
 * 进入后台伴音模式的触发来源：
 * - [AUTO_LEAVE]：全屏播放时按 Home、切换应用或锁屏自动转入后台伴音，切回应用时应回到原播放页；
 * - [MANUAL_IN_APP]：用户在播放页手动点击「后台听音」或列表菜单「后台听音播放」，允许停留在主界面操作迷你条。
 */
enum class BackgroundAudioEntrySource {
    AUTO_LEAVE,
    MANUAL_IN_APP,
}

/**
 * 播放页进入 onStop（界面不可见）时的确定性动作决策。
 */
internal enum class PlayerStopAction {
    /** 配置变更或已处于合法保活路径，不做干预 */
    KEEP_AS_IS,
    /** 暂停播放，并收起任何未生效的后台预热服务 */
    PAUSE,
    /** 切入后台伴音模式（解绑视频渲染 Surface 并保持前台媒体服务续播） */
    ENTER_BACKGROUND_AUDIO,
}

/**
 * 判断是否应向系统开启自动进入画中画 (PiP)。
 */
internal fun shouldEnableAutoPip(
    behavior: BackgroundLeaveBehavior,
    isPlaybackActive: Boolean,
    isSwitchingToBackgroundAudio: Boolean,
    isLaunchingSystemPicker: Boolean,
): Boolean {
    return behavior == BackgroundLeaveBehavior.AUTO_PIP &&
        isPlaybackActive &&
        !isSwitchingToBackgroundAudio &&
        !isLaunchingSystemPicker
}

/**
 * 判断在 onUserLeaveHint 或锁屏前 onPause（仍处前台）时是否应预热后台伴音服务，
 * 以避免 Android 12+ 在 onStop 彻底退至后台后才拉起前台媒体服务被系统拦截。
 */
internal fun shouldPrepareBackgroundAudioOnLeave(
    behavior: BackgroundLeaveBehavior,
    isSwitchingToBackgroundAudio: Boolean,
    isLaunchingSystemPicker: Boolean,
    isFinishing: Boolean,
    isInPipMode: Boolean,
    isPrivateVideo: Boolean,
    isPlaybackActive: Boolean,
): Boolean {
    return behavior == BackgroundLeaveBehavior.BACKGROUND_AUDIO &&
        !isSwitchingToBackgroundAudio &&
        !isLaunchingSystemPicker &&
        !isFinishing &&
        !isInPipMode &&
        !isPrivateVideo &&
        isPlaybackActive
}

/**
 * 判断播放页在 `onPause()` 时是否应立即停止播放声音：
 * - 返回退出播放页（`isFinishing`）且并非主动切入后台伴音或配置变更时，必须立即暂停，
 *   避免等待退场动画与横竖屏切换彻底完成进入 `onStop()` 后才停声；
 * - 切后台自动画中画、自动后台伴音或手动点击「后台听音」均返回 false，交由既有保活链路处理。
 */
internal fun shouldPauseImmediatelyOnPause(
    isFinishing: Boolean,
    isChangingConfigurations: Boolean,
    isSwitchingToBackgroundAudio: Boolean,
): Boolean {
    return isFinishing && !isChangingConfigurations && !isSwitchingToBackgroundAudio
}

/**
 * 统一裁决 `PlayerActivity.onStop()` 时的播放行为：
 * - 返回键退出（`isFinishing`）、打开系统文件选择器（SAF）、手动关闭画中画小窗均优先暂停，防止误入后台伴音；
 * - 私密保险箱视频受隐私隔离约束，禁止自动进入公开后台伴音与锁屏通知；
 * - 仅在策略为 [BackgroundLeaveBehavior.BACKGROUND_AUDIO] 且非私密视频正在播放时自动切入后台伴音。
 */
internal fun resolvePlayerStopAction(
    behavior: BackgroundLeaveBehavior,
    isChangingConfigurations: Boolean,
    isSwitchingToBackgroundAudio: Boolean,
    isAlreadyInBackgroundAudioMode: Boolean,
    isFinishing: Boolean,
    isLaunchingSystemPicker: Boolean,
    hasEnteredPipSinceLastResume: Boolean,
    isScreenInteractive: Boolean,
    isPrivateVideo: Boolean,
    isPlaybackActive: Boolean,
): PlayerStopAction {
    if (isChangingConfigurations || isSwitchingToBackgroundAudio) {
        return PlayerStopAction.KEEP_AS_IS
    }
    if (isFinishing) {
        return PlayerStopAction.PAUSE
    }
    if (isLaunchingSystemPicker) {
        return PlayerStopAction.PAUSE
    }
    if (hasEnteredPipSinceLastResume) {
        // 已进入过画中画后触发 onStop，常见原因是用户关闭了 PiP 小窗或直接锁屏息屏；
        // 关闭小窗一律暂停，仅在“后台伴音”模式下锁屏息屏时转为后台伴音。
        val allowLockScreenBackgroundAudio = !isScreenInteractive &&
            behavior == BackgroundLeaveBehavior.BACKGROUND_AUDIO &&
            !isPrivateVideo &&
            isPlaybackActive
        return if (allowLockScreenBackgroundAudio) {
            PlayerStopAction.ENTER_BACKGROUND_AUDIO
        } else {
            PlayerStopAction.PAUSE
        }
    }
    if (isAlreadyInBackgroundAudioMode) {
        return if (!isPrivateVideo && isPlaybackActive) {
            PlayerStopAction.KEEP_AS_IS
        } else {
            PlayerStopAction.PAUSE
        }
    }
    if (behavior == BackgroundLeaveBehavior.BACKGROUND_AUDIO &&
        !isPrivateVideo &&
        isPlaybackActive
    ) {
        return PlayerStopAction.ENTER_BACKGROUND_AUDIO
    }
    return PlayerStopAction.PAUSE
}

/**
 * 判断当主界面 `MainActivity` 回到前台时，是否需要自动拉回当前视频的播放页：
 * 1. 播放页当前处于画中画 (PiP) 且本次是从应用外切回前台（非刚点击手动画中画按钮露出的主界面），拉回并关闭画中画；
 * 2. 切出播放页自动进入后台伴音（[BackgroundAudioEntrySource.AUTO_LEAVE]）且仍有当前视频，兜底拉回播放页；
 * 3. 手动在播放页或列表触发的「后台听音」（[BackgroundAudioEntrySource.MANUAL_IN_APP]）则保留在主界面由底部浮条控制。
 */
internal fun shouldAutoResumePlayerOnMainForeground(
    isBackgroundAudioMode: Boolean,
    hasCurrentItem: Boolean,
    backgroundEntrySource: BackgroundAudioEntrySource?,
    isInPipMode: Boolean,
    shouldResumePipOnMainForeground: Boolean,
): Boolean {
    if (!hasCurrentItem) {
        return false
    }
    if (isInPipMode && shouldResumePipOnMainForeground) {
        return true
    }
    return isBackgroundAudioMode && backgroundEntrySource == BackgroundAudioEntrySource.AUTO_LEAVE
}
