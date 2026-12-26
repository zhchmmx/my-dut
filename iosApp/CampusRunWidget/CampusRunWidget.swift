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
        ScheduleWidget()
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
        case .systemSmall:
            VStack(alignment: .leading, spacing: 10) {
                Label("玉兰卡", systemImage: "creditcard.fill").foregroundStyle(.blue)
                Text(displayBalance).font(.title.bold()).minimumScaleFactor(0.5).lineLimit(1)
                if let stamp = entry.updatedAt {
                    Text(stamp, style: .relative).font(.caption).foregroundStyle(.secondary)
                } else { Text("打开 App 同步余额").font(.caption) }
            }.privacySensitive()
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
                .widgetURL(URL(string: "mydut-widget://ecard"))
        }
        .configurationDisplayName("玉兰卡余额")
        .description("在桌面和锁屏上显示玉兰卡余额，打开 App 后自动同步。")
        .supportedFamilies([.systemSmall, .accessoryCircular, .accessoryRectangular, .accessoryInline])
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

private struct ScheduleData: Decodable {
    struct Course: Decodable {
        let name, room: String
        let weekday, startUnit, endUnit: Int
        let weeks: [Int]
        let weeksAll: Bool
    }
    let currentWeek: Int
    let courses: [Course]
}

private struct ScheduleEntry: TimelineEntry {
    let date: Date
    let sync: Date
    let data: ScheduleData?

    static var calendar: Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.firstWeekday = 2
        calendar.timeZone = TimeZone(identifier: "Asia/Shanghai")!
        return calendar
    }

    func week(_ day: Date) -> Int? {
        let calendar = Self.calendar
        guard let base = data?.currentWeek, base > 0,
              let monday = calendar.dateInterval(of: .weekOfYear, for: sync)?.start else { return nil }
        let days = calendar.dateComponents([.day], from: monday, to: calendar.startOfDay(for: day)).day ?? 0
        return base + Int(floor(Double(days) / 7))
    }

    func courses(_ day: Date) -> [ScheduleData.Course] {
        let weekday = (Self.calendar.component(.weekday, from: day) + 5) % 7 + 1
        let number = week(day)
        return (data?.courses ?? []).filter { course in
            course.weekday == weekday && (1...12).contains(course.startUnit) &&
                (course.weeksAll || course.weeks.isEmpty || number.map { course.weeks.contains($0) } ?? true)
        }.sorted { $0.startUnit < $1.startUnit }
    }
}

private struct ScheduleProvider: TimelineProvider {
    func placeholder(in context: Context) -> ScheduleEntry {
        ScheduleEntry(date: Date(), sync: Date(), data: nil)
    }

    func getSnapshot(in context: Context, completion: @escaping (ScheduleEntry) -> Void) {
        completion(current())
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<ScheduleEntry>) -> Void) {
        let entry = current()
        let midnight = ScheduleEntry.calendar.dateInterval(of: .day, for: entry.date)!.end
        completion(Timeline(entries: [entry], policy: .after(midnight)))
    }

    private func current() -> ScheduleEntry {
        let defaults = UserDefaults(suiteName: cardBalanceWidgetGroup)
        let data = defaults?.string(forKey: "schedule_json").flatMap {
            try? JSONDecoder().decode(ScheduleData.self, from: Data($0.utf8))
        }
        let stamp = defaults?.double(forKey: "schedule_sync") ?? 0
        return ScheduleEntry(date: Date(), sync: Date(timeIntervalSince1970: stamp), data: data)
    }
}

private struct ScheduleView: View {
    let entry: ScheduleEntry

    var body: some View {
        VStack(spacing: 6) {
            HStack {
                Label("课表", systemImage: "calendar").bold()
                Spacer()
                if let week = entry.week(entry.date) { Text("第 \(week) 周").foregroundStyle(.secondary) }
            }.font(.subheadline)
            if entry.data == nil {
                Text("打开 My大工 同步课表").font(.caption).frame(maxHeight: .infinity)
            } else {
                HStack(spacing: 4) {
                    VStack(spacing: 0) {
                        Text("节").frame(height: 22)
                        ForEach(1...12, id: \.self) { unit in
                            Text(String(unit)).frame(maxHeight: .infinity)
                        }
                    }.font(.caption2).foregroundStyle(.secondary)
                    ForEach(-1...1, id: \.self) { offset in
                        column(offset)
                    }
                }.privacySensitive()
            }
        }
        .widgetURL(URL(string: "mydut-widget://schedule"))
        .cardBalanceWidgetBackground()
    }

    private func column(_ offset: Int) -> some View {
        let calendar = ScheduleEntry.calendar
        let day = calendar.date(byAdding: .day, value: offset, to: entry.date)!
        let weekday = calendar.component(.weekday, from: day)
        let label = ["昨天", "今天", "明天"][offset + 1] + "·周" + ["日","一","二","三","四","五","六"][weekday - 1]
        let color: Color = offset == 0 ? .blue : .secondary
        let courses = entry.courses(day)
        return VStack(spacing: 0) {
            Text(label).font(.caption.bold()).foregroundStyle(color).frame(height: 22)
            GeometryReader { geo in
                let step = geo.size.height / 12
                ForEach(0..<12, id: \.self) { row in
                    Divider().offset(y: CGFloat(row) * step)
                }
                ForEach(courses.indices, id: \.self) { index in
                    let course = courses[index]
                    let span = max(1, min(course.endUnit, 12) - course.startUnit + 1)
                    if !courses.prefix(index).contains(where: { $0.endUnit >= course.startUnit }) {
                        Text(course.name + (course.room.isEmpty || span == 1 ? "" : " · " + course.room))
                            .font(.caption2).minimumScaleFactor(0.8)
                            .frame(width: geo.size.width, height: max(1, step * CGFloat(span) - 2))
                            .background(color.opacity(0.14), in: RoundedRectangle(cornerRadius: 5))
                            .offset(y: CGFloat(course.startUnit - 1) * step)
                    }
                }
            }
        }
    }
}

private struct ScheduleWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "ScheduleWidget", provider: ScheduleProvider()) { entry in
            ScheduleView(entry: entry)
        }
        .configurationDisplayName("课表")
        .description("按节次查看昨天、今天和明天的课程。")
        .supportedFamilies([.systemLarge])
    }
}
