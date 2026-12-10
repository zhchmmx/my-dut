import ActivityKit
import Foundation

/// 主 App 与 Widget Extension 共用的实时活动数据结构。
struct CampusRunAttributes: ActivityAttributes {
    public struct ContentState: Codable, Hashable {
        var distanceMeters: Int
        var goalMeters: Int
        var isRunning: Bool
        var isCompleted: Bool
        var status: String
    }

    var startedAt: Date
}
