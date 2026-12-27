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
 * 隐私红线：私密保险箱视频严禁自动进入画中画悬浮在桌面继续播放。
 */
internal fun shouldEnableAutoPip(
    behavior: BackgroundLeaveBehavior,
    isPlaybackActive: Boolean,
    isSwitchingToBackgroundAudio: Boolean,
    isLaunchingSystemPicker: Boolean,
    isPrivateVideo: Boolean = false,
): Boolean {
    return behavior == BackgroundLeaveBehavior.AUTO_PIP &&
        isPlaybackActive &&
        !isSwitchingToBackgroundAudio &&
        !isLaunchingSystemPicker &&
        !isPrivateVideo
}

/**
 * 判断播放私密保险箱视频的 `PlayerActivity` 进入 `onStop()` 时是否应立即停止播放、
 * 关闭播放页并退出保险箱回到主界面：
 * - 仅作用于私密保险箱视频，普通视频保持既有的画中画/后台伴音/恢复播放策略；
 * - 配置变更（如旋转屏幕）、按返回键退出（回到保险箱列表）或打开系统文件选择器时绝不误退保险箱。
 */
internal fun shouldExitVaultOnBackgroundStop(
    isPrivateVideo: Boolean,
    isChangingConfigurations: Boolean,
    isFinishing: Boolean,
    isLaunchingSystemPicker: Boolean,
): Boolean {
    return isPrivateVideo &&
        !isChangingConfigurations &&
        !isFinishing &&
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
 * 判断系统广播 `ACTION_CLOSE_SYSTEM_DIALOGS` 的 `reason` 字段是否表示用户触发了返回桌面或最近任务手势/按键。
 * 严格排除通知栏下拉、电源菜单、语音助手等非切出应用的弹窗原因，避免误停声音。
 */
internal fun isHomeOrRecentsSystemDialogReason(reason: String?): Boolean {
    return when (reason?.trim()?.lowercase()) {
        "homekey",
        "home",
        "fs_gesture",
        "recentapps",
        "gesture" -> true
        else -> false
    }
}

/**
 * 判断播放页在 `onUserLeaveHint()` 或收到返回桌面/手势系统广播时是否应立即停止声音：
 * - 配置变更、主动切入后台伴音、打开系统文件选择器/权限弹窗或正在/已处于画中画时保持现状；
 * - 私密保险箱视频一律立即停声，防止返回桌面动画期间继续发声；
 * - 退至后台策略为 [BackgroundLeaveBehavior.PAUSE] 时立即停声；
 * - 策略为 [BackgroundLeaveBehavior.AUTO_PIP] 但当前不满足自动画中画条件（如未在播放或系统不支持/禁用了画中画权限）时立即停声；
 * - 策略为 [BackgroundLeaveBehavior.BACKGROUND_AUDIO] 时保持播放，交由后续 `onStop()` 转入后台伴音。
 */
internal fun shouldPauseImmediatelyOnUserLeave(
    behavior: BackgroundLeaveBehavior,
    isPrivateVideo: Boolean,
    isFinishing: Boolean,
    isChangingConfigurations: Boolean,
    isSwitchingToBackgroundAudio: Boolean,
    isLaunchingSystemPicker: Boolean,
    isInPipMode: Boolean,
    isEnteringManualPip: Boolean,
    canAutoPip: Boolean,
    isPipCapable: Boolean,
): Boolean {
    if (isChangingConfigurations || isSwitchingToBackgroundAudio) {
        return false
    }
    if (isFinishing) {
        return true
    }
    if (isLaunchingSystemPicker || isInPipMode || isEnteringManualPip) {
        return false
    }
    if (isPrivateVideo) {
        return true
    }
    return when (behavior) {
        BackgroundLeaveBehavior.PAUSE -> true
        BackgroundLeaveBehavior.AUTO_PIP -> !(canAutoPip && isPipCapable)
        BackgroundLeaveBehavior.BACKGROUND_AUDIO -> false
    }
}

/**
 * 判断播放页在 `onPause()` 时是否应立即停止播放声音：
 * - 返回退出播放页（`isFinishing`）且并非主动切入后台伴音或配置变更时，必须立即暂停，
 *   避免等待退场动画与横竖屏切换彻底完成进入 `onStop()` 后才停声；
 * - 兜底部分手势导航启动器在滑回桌面时跳过 `onUserLeaveHint()` 的场景以及电源键锁屏场景：
 *   - 私密视频在非分屏或已息屏时立即停声；
 *   - 策略为 [BackgroundLeaveBehavior.PAUSE] 且非分屏可见（或已息屏）时立即停声；
 *   - 策略为 [BackgroundLeaveBehavior.AUTO_PIP] 在息屏锁屏或无法进入自动画中画时立即停声；
 *   - 已处于画中画时仅在非后台伴音模式下息屏锁屏时立即停声；
 * - 切后台自动画中画（条件满足）、自动后台伴音、手动点击「后台听音」或拉起系统选择器/权限弹窗时返回 false。
 */
internal fun shouldPauseImmediatelyOnPause(
    isFinishing: Boolean,
    isChangingConfigurations: Boolean,
    isSwitchingToBackgroundAudio: Boolean,
    behavior: BackgroundLeaveBehavior,
    isPrivateVideo: Boolean,
    isLaunchingSystemPicker: Boolean,
    isInPipMode: Boolean,
    isEnteringManualPip: Boolean,
    isInMultiWindowMode: Boolean,
    isScreenInteractive: Boolean,
    canAutoPip: Boolean,
    isPipCapable: Boolean,
): Boolean {
    if (isChangingConfigurations || isSwitchingToBackgroundAudio) {
        return false
    }
    if (isFinishing) {
        return true
    }
    if (isLaunchingSystemPicker || isEnteringManualPip) {
        return false
    }
    if (isPrivateVideo) {
        // 分屏（Android 7-9 无 multi-resume）点按另一窗口会触发 onPause 但视频仍可见；
        // 息屏锁屏或非分屏离开时立即停声。
        return !isInMultiWindowMode || !isScreenInteractive
    }
    if (isInPipMode) {
        // 画中画正常处于 PAUSED 态，仅在非「自动后台伴音」模式下锁屏息屏时立即停声。
        return !isScreenInteractive && behavior != BackgroundLeaveBehavior.BACKGROUND_AUDIO
    }
    if (isInMultiWindowMode && isScreenInteractive) {
        return false
    }
    return when (behavior) {
        BackgroundLeaveBehavior.PAUSE -> true
        BackgroundLeaveBehavior.AUTO_PIP -> !isScreenInteractive || !(canAutoPip && isPipCapable)
        BackgroundLeaveBehavior.BACKGROUND_AUDIO -> false
    }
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
