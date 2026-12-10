import Foundation
import ActivityKit

extension Notification.Name {
    static let campusRunLiveActivityStart = Notification.Name("CampusRunLiveActivityStart")
    static let campusRunLiveActivityUpdate = Notification.Name("CampusRunLiveActivityUpdate")
    static let campusRunLiveActivityStop = Notification.Name("CampusRunLiveActivityStop")
}

/// 主 App 的 ActivityKit 桥。Kotlin 侧不直接引用 ActivityKit 类型，
/// 只通过 NotificationCenter 发事件，避免 Swift/Kotlin 协议导出的兼容问题。
@available(iOS 16.2, *)
final class CampusRunLiveActivityManager {
    static let shared = CampusRunLiveActivityManager()

    private var activity: Activity<CampusRunAttributes>?
    private var installed = false

    private init() {}

    func install() {
        guard !installed else { return }
        installed = true
        let center = NotificationCenter.default
        center.addObserver(
            forName: .campusRunLiveActivityStart,
            object: nil,
            queue: .main
        ) { [weak self] _ in
            self?.start()
        }
        center.addObserver(
            forName: .campusRunLiveActivityUpdate,
            object: nil,
            queue: .main
        ) { [weak self] note in
            self?.update(from: note)
        }
        center.addObserver(
            forName: .campusRunLiveActivityStop,
            object: nil,
            queue: .main
        ) { [weak self] _ in
            self?.stop()
        }
    }

    private func start() {
        guard activity == nil else { return }
        guard ActivityAuthorizationInfo().areActivitiesEnabled else { return }
        let attributes = CampusRunAttributes(startedAt: Date())
        let state = CampusRunAttributes.ContentState(
            distanceMeters: 0,
            goalMeters: 3000,
            isRunning: false,
            isCompleted: false,
            status: "准备中"
        )
        do {
            activity = try Activity.request(
                attributes: attributes,
                contentState: state,
                pushType: nil
            )
        } catch {
            activity = nil
        }
    }

    private func update(from note: Notification) {
        guard let info = note.userInfo else { return }
        let distance = info["distanceMeters"] as? Int ?? 0
        let goal = info["goalMeters"] as? Int ?? 3000
        let running = info["isRunning"] as? Bool ?? false
        let completed = info["isCompleted"] as? Bool ?? false
        let status = info["status"] as? String ?? "校园跑"

        if activity == nil {
            start()
        }
        guard let activity else { return }
        let state = CampusRunAttributes.ContentState(
            distanceMeters: distance,
            goalMeters: goal,
            isRunning: running,
            isCompleted: completed,
            status: status
        )
        Task {
            await activity.update(
                ActivityContent(state: state, staleDate: Date().addingTimeInterval(120))
            )
        }
    }

    private func stop() {
        guard let activity else { return }
        self.activity = nil
        Task {
            await activity.end(nil, dismissalPolicy: .immediate)
        }
    }
}
