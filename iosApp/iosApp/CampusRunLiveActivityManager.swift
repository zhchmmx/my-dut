import Foundation
import ActivityKit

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
        // App 被杀掉后系统里的活动还在，启动时先收敛成一条。
        Task { await self.collapseDuplicates() }
    }

    /// 系统里所有同类型活动。进程被杀后内存引用没了，但活动还在，
    /// 所以这里必须以系统列表为准，不能只信 self.activity。
    private var liveActivities: [Activity<CampusRunAttributes>] {
        Activity<CampusRunAttributes>.activities
    }

    /// 保留下正在用的那条（没有就用第一条），把其余全部结束。
    private func collapseDuplicates() async {
        let all = liveActivities
        guard let keep = activity.flatMap({ current in all.first { $0.id == current.id } })
            ?? all.first
        else {
            activity = nil
            return
        }
        for extra in all where extra.id != keep.id {
            await extra.end(nil, dismissalPolicy: .immediate)
        }
        activity = keep
    }

    private func start() {
        guard activity == nil else { return }
        guard ActivityAuthorizationInfo().areActivitiesEnabled else { return }
        // 系统里已经有（上次进程留下的）就直接接管，不要再 request 一条。
        if let existing = liveActivities.first {
            activity = existing
            Task { await collapseDuplicates() }
            return
        }
        let attributes = CampusRunAttributes(startedAt: Date())
        let state = CampusRunAttributes.ContentState(
            distanceMeters: 0,
            goalMeters: 3000,
            isRunning: false,
            isCompleted: false,
            status: "准备中",
            updatedAt: nil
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
            activity = liveActivities.first
        }
        if activity == nil {
            start()
        }
        guard let activity else { return }
        let state = CampusRunAttributes.ContentState(
            distanceMeters: distance,
            goalMeters: goal,
            isRunning: running,
            isCompleted: completed,
            status: status,
            updatedAt: Date()
        )
        Task {
            await activity.update(
                ActivityContent(state: state, staleDate: Date().addingTimeInterval(120))
            )
            await self.collapseDuplicates()
        }
    }

    private func stop() {
        activity = nil
        Task {
            for item in liveActivities {
                await item.end(nil, dismissalPolicy: .immediate)
            }
        }
    }
}
