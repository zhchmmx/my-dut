import ActivityKit
import AppIntents
import Foundation

/// 主 App 与 Widget Extension 共用的实时活动数据结构。
struct CampusRunAttributes: ActivityAttributes {
    public struct ContentState: Codable, Hashable {
        var distanceMeters: Int
        var goalMeters: Int
        var isRunning: Bool
        var isCompleted: Bool
        var status: String
        /// 最后一次真正取到平台数据的时间；旧活动没有这个字段时为 nil。
        var updatedAt: Date?
    }

    var startedAt: Date
}

/// 实时活动按钮 → 主 App 的请求通道。
/// Widget Extension 没有登录态、也不链接 Kotlin 框架，所以按钮只负责敲门，
/// 真正的取数和收尾都交给主 App 进程。
extension Notification.Name {
    static let campusRunLiveActivityStart = Notification.Name("CampusRunLiveActivityStart")
    static let campusRunLiveActivityUpdate = Notification.Name("CampusRunLiveActivityUpdate")
    static let campusRunLiveActivityStop = Notification.Name("CampusRunLiveActivityStop")
    static let campusRunRefreshRequest = Notification.Name("CampusRunRefreshRequest")
    static let campusRunStopRequest = Notification.Name("CampusRunStopRequest")
}

/// 实时活动上的「刷新」。iOS 17 起 Live Activity 才支持按钮。
@available(iOS 17.0, *)
struct CampusRunRefreshIntent: LiveActivityIntent {
    static let title: LocalizedStringResource = "刷新校园跑"
    static var openAppWhenRun: Bool = false

    func perform() async throws -> some IntentResult {
        await withCheckedContinuation { (continuation: CheckedContinuation<Void, Never>) in
            var finished = false
            let finish: () -> Void = {
                guard !finished else { return }
                finished = true
                continuation.resume()
            }
            let token = NotificationCenter.default.addObserver(
                forName: .campusRunLiveActivityUpdate,
                object: nil,
                queue: .main
            ) { _ in
                finish()
            }
            NotificationCenter.default.post(name: .campusRunRefreshRequest, object: nil)
            // 主 App 可能是被这次点击刚拉起来的，第一次通知会早于观察者注册，补一次。
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) {
                if !finished {
                    NotificationCenter.default.post(name: .campusRunRefreshRequest, object: nil)
                }
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 8) {
                NotificationCenter.default.removeObserver(token)
                finish()
            }
        }
        return .result()
    }
}

/// 实时活动上的「停止监测」。除了通知主 App 停轮询、关开关，
/// 这里也直接把系统里残留的活动全部结束，避免主 App 起不来时活动僵在锁屏。
@available(iOS 17.0, *)
struct CampusRunStopIntent: LiveActivityIntent {
    static let title: LocalizedStringResource = "停止监测"
    static var openAppWhenRun: Bool = false

    func perform() async throws -> some IntentResult {
        NotificationCenter.default.post(name: .campusRunStopRequest, object: nil)
        for item in Activity<CampusRunAttributes>.activities {
            await item.end(nil, dismissalPolicy: .immediate)
        }
        return .result()
    }
}
