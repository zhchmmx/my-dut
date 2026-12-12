import ActivityKit
import WidgetKit
import SwiftUI

/// 校园跑实时活动。ActivityKit 的 UI 必须放在 Widget Extension 里；
/// 主 App 通过 NotificationCenter 发开始/更新/结束事件。
@main
struct CampusRunWidgetBundle: WidgetBundle {
    var body: some Widget {
        CampusRunLiveActivity()
    }
}

/// iOS 17 起实时活动支持按钮；16 上退化成只读卡片。
private struct CampusRunActions: View {
    var body: some View {
        if #available(iOS 17.0, *) {
            HStack(spacing: 8) {
                Button(intent: CampusRunRefreshIntent()) {
                    Text("刷新")
                        .font(.caption2)
                }
                .buttonStyle(.bordered)

                Button(intent: CampusRunStopIntent()) {
                    Text("停止监测")
                        .font(.caption2)
                }
                .buttonStyle(.bordered)
            }
        }
    }
}

struct CampusRunLiveActivity: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: CampusRunAttributes.self) { context in
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 8) {
                    Image(systemName: "figure.run")
                        .foregroundStyle(context.state.isCompleted ? .green : .accentColor)
                    Text("校园跑")
                        .font(.headline)
                    Spacer()
                    Text(context.state.status)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                }

                HStack(alignment: .firstTextBaseline, spacing: 6) {
                    Text("\(context.state.distanceMeters)")
                        .font(.system(size: 36, weight: .bold, design: .rounded))
                    Text("/ \(context.state.goalMeters) 米")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }

                ProgressView(
                    value: Double(min(context.state.distanceMeters, max(context.state.goalMeters, 1))),
                    total: Double(max(context.state.goalMeters, 1))
                )
                .tint(context.state.isCompleted ? .green : .accentColor)

                HStack(alignment: .center) {
                    if let updatedAt = context.state.updatedAt {
                        // iOS 后台拿不到实时数据，把「最后一次更新时间」亮出来，
                        // 避免用户以为卡住了。
                        Text("更新于 \(updatedAt, style: .time)")
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                    }
                    Spacer()
                    CampusRunActions()
                }
            }
            .padding()
            .activityBackgroundTint(Color.black.opacity(0.55))
            .activitySystemActionForegroundColor(.white)
        } dynamicIsland: { context in
            DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    Label("校园跑", systemImage: "figure.run")
                        .font(.caption)
                }
                DynamicIslandExpandedRegion(.trailing) {
                    Text(context.state.status)
                        .font(.caption2)
                        .lineLimit(1)
                }
                DynamicIslandExpandedRegion(.bottom) {
                    VStack(spacing: 6) {
                        HStack {
                            Text("\(context.state.distanceMeters) / \(context.state.goalMeters) 米")
                                .font(.caption)
                            Spacer()
                            ProgressView(
                                value: Double(min(context.state.distanceMeters, max(context.state.goalMeters, 1))),
                                total: Double(max(context.state.goalMeters, 1))
                            )
                            .frame(width: 110)
                            .tint(context.state.isCompleted ? .green : .accentColor)
                        }
                        HStack(spacing: 8) {
                            if let updatedAt = context.state.updatedAt {
                                Text("更新于 \(updatedAt, style: .time)")
                                    .font(.caption2)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer()
                            CampusRunActions()
                        }
                    }
                }
            } compactLeading: {
                Image(systemName: "figure.run")
            } compactTrailing: {
                Text("\(context.state.distanceMeters)米")
                    .font(.caption2)
            } minimal: {
                Image(systemName: "figure.run")
            }
        }
    }
}
