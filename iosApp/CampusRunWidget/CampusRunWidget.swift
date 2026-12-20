import ActivityKit
import WidgetKit
import SwiftUI

/// 校园跑实时活动。ActivityKit 的 UI 必须放在 Widget Extension 里；
/// 主 App 通过 NotificationCenter 发开始/更新/结束事件。
@main
struct CampusRunWidgetBundle: WidgetBundle {
    var body: some Widget {
        CampusRunLiveActivity()
        CardBalanceWidget()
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

// MARK: - 锁屏玉兰卡余额小组件

private let cardBalanceWidgetGroup = "group.com.zhchmmx.idutmaterial"
private let cardBalanceWidgetBalanceKey = "card_widget_balance"
private let cardBalanceWidgetUpdatedAtKey = "card_widget_updated_at"

struct CardBalanceEntry: TimelineEntry {
    let date: Date
    let balance: String?
    let updatedAt: Date?
}

struct CardBalanceProvider: TimelineProvider {
    func placeholder(in context: Context) -> CardBalanceEntry {
        CardBalanceEntry(date: Date(), balance: "88.88", updatedAt: Date())
    }

    func getSnapshot(in context: Context, completion: @escaping (CardBalanceEntry) -> Void) {
        completion(currentEntry())
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<CardBalanceEntry>) -> Void) {
        let entry = currentEntry()
        let next = Date().addingTimeInterval(30 * 60)
        completion(Timeline(entries: [entry], policy: .after(next)))
    }

    private func currentEntry() -> CardBalanceEntry {
        let defaults = UserDefaults(suiteName: cardBalanceWidgetGroup)
        let balance = defaults?.string(forKey: cardBalanceWidgetBalanceKey)?
            .trimmingCharacters(in: .whitespacesAndNewlines)
        let stamp = defaults?.double(forKey: cardBalanceWidgetUpdatedAtKey) ?? 0
        return CardBalanceEntry(
            date: Date(),
            balance: (balance?.isEmpty == false) ? balance : nil,
            updatedAt: stamp > 0 ? Date(timeIntervalSince1970: stamp) : nil
        )
    }
}

struct CardBalanceWidgetEntryView: View {
    @Environment(\.widgetFamily) private var family
    let entry: CardBalanceEntry

    private var displayBalance: String {
        guard let balance = entry.balance, !balance.isEmpty else { return "—" }
        if balance.hasPrefix("¥") || balance.hasPrefix("￥") {
            return balance
        }
        return "¥\(balance)"
    }

    var body: some View {
        content
            .cardBalanceWidgetBackground()
    }

    @ViewBuilder
    private var content: some View {
        switch family {
        case .accessoryInline:
            Text(entry.balance == nil ? "玉兰卡余额未同步" : "玉兰卡 \(displayBalance)")
        case .accessoryCircular:
            ZStack {
                AccessoryWidgetBackground()
                VStack(spacing: 1) {
                    Text("余额")
                        .font(.system(size: 9, weight: .medium))
                        .foregroundStyle(.secondary)
                    Text(displayBalance)
                        .font(.system(size: 15, weight: .semibold, design: .rounded))
                        .minimumScaleFactor(0.45)
                        .lineLimit(1)
                }
                .padding(4)
            }
        default:
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 3) {
                    Image(systemName: "creditcard.fill")
                        .font(.system(size: 10))
                    Text("玉兰卡余额")
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                }
                Text(displayBalance)
                    .font(.system(size: 22, weight: .semibold, design: .rounded))
                    .minimumScaleFactor(0.55)
                    .lineLimit(1)
                if entry.balance == nil {
                    Text("打开 App 同步余额")
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                } else if let updatedAt = entry.updatedAt {
                    Text("更新于 \(updatedAt, style: .time)")
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                } else {
                    Text("玉兰卡")
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

struct CardBalanceWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "CardBalanceWidget", provider: CardBalanceProvider()) { entry in
            CardBalanceWidgetEntryView(entry: entry)
        }
        .configurationDisplayName("玉兰卡余额")
        .description("在锁屏上显示玉兰卡余额，打开 App 后自动同步。")
        .supportedFamilies([.accessoryCircular, .accessoryRectangular, .accessoryInline])
    }
}

private extension View {
    @ViewBuilder
    func cardBalanceWidgetBackground() -> some View {
        if #available(iOS 17.0, *) {
            containerBackground(for: .widget) { Color.clear }
        } else {
            self
        }
    }
}
