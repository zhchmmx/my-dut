import SwiftUI
import ComposeApp
import UIKit
import WidgetKit
import Network
import CoreImage
import BackgroundTasks

@main
struct iOSApp: App {
    /// 实时活动按钮（Widget Extension）只发通知，真正干活的是主 App 进程。
    private let observers: [NSObjectProtocol]

    @UIApplicationDelegateAdaptor(ShortcutDelegate.self) private var delegate
    private let monitor = NWPathMonitor()

    init() {
        MainViewControllerKt.installQr(renderer: makeQr)
        monitor.pathUpdateHandler = updateNetwork
        monitor.start(queue: DispatchQueue(label: "MyDUT.network"))
        if #available(iOS 16.2, *) {
            CampusRunLiveActivityManager.shared.install()
        }
        let center = NotificationCenter.default
        let refresh = center.addObserver(
            forName: .campusRunRefreshRequest,
            object: nil,
            queue: .main
        ) { _ in
            CampusRunBackgroundKt.campusRunRefreshStart()
        }
        let stop = center.addObserver(
            forName: .campusRunStopRequest,
            object: nil,
            queue: .main
        ) { _ in
            CampusRunBackgroundKt.campusRunStopMonitoring()
        }
        let active = center.addObserver(
            forName: UIApplication.didBecomeActiveNotification,
            object: nil,
            queue: .main
        ) { _ in
            CampusRunBackgroundKt.campusRunAppDidBecomeActive()
        }
        let background = center.addObserver(
            forName: UIApplication.didEnterBackgroundNotification,
            object: nil,
            queue: .main
        ) { _ in
            CampusRunBackgroundKt.campusRunAppDidEnterBackground()
            scheduleMessages()
        }
        let cardWidget = center.addObserver(
            forName: Notification.Name("CardBalanceWidgetDidChange"),
            object: nil,
            queue: .main
        ) { _ in
            WidgetCenter.shared.reloadTimelines(ofKind: "CardBalanceWidget")
        }
        let schedule = center.addObserver(forName: Notification.Name("ScheduleDidChange"),
                                          object: nil, queue: .main) { _ in
            WidgetCenter.shared.reloadTimelines(ofKind: "ScheduleWidget")
        }
        let polling = center.addObserver(forName: Notification.Name("PollingChanged"),
                                         object: nil, queue: .main) { _ in scheduleMessages() }
        observers = [refresh, stop, active, background, cardWidget, schedule, polling]
    }

    var body: some Scene {
        WindowGroup {
            ComposeView()
                .ignoresSafeArea(.all)
                .onOpenURL { url in
                    guard url.scheme == "mydut-widget", let target = url.host,
                          ["schedule", "ecard"].contains(target) else { return }
                    MainViewControllerKt.openDestination(target: target)
                }
        }
        .backgroundTask(.appRefresh(messageTask)) {
            await refreshMessagesInBackground()
        }
    }
}

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

private let messageTask = "com.zhchmmx.idutmaterial.messages"

@MainActor
private func refreshMessagesInBackground() async {
    scheduleMessages()
    try? await MainViewControllerKt.refreshMessages()
}

private func scheduleMessages() {
    let scheduler = BGTaskScheduler.shared
    guard MainViewControllerKt.shouldRefreshMessages() else {
        scheduler.cancel(taskRequestWithIdentifier: messageTask)
        return
    }
    let request = BGAppRefreshTaskRequest(identifier: messageTask)
    request.earliestBeginDate = Date().addingTimeInterval(15 * 60)
    do { try scheduler.submit(request) }
    catch { NSLog("后台消息刷新调度失败 %@", error.localizedDescription) }
}

private final class ShortcutDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication, configurationForConnecting session: UISceneSession,
                     options: UIScene.ConnectionOptions) -> UISceneConfiguration {
        let config = UISceneConfiguration(name: nil, sessionRole: session.role)
        config.delegateClass = ShortcutScene.self
        return config
    }
}

private final class ShortcutScene: NSObject, UIWindowSceneDelegate {
    private var pending: UIApplicationShortcutItem?

    func scene(_ scene: UIScene, willConnectTo session: UISceneSession,
               options connectionOptions: UIScene.ConnectionOptions) {
        pending = connectionOptions.shortcutItem
    }

    func sceneDidBecomeActive(_ scene: UIScene) {
        if pending?.type == "virtual_card" {
            pending = nil
            MainViewControllerKt.openDestination(target: "virtual_card")
        }
    }

    func windowScene(_ windowScene: UIWindowScene, performActionFor item: UIApplicationShortcutItem,
                     completionHandler: @escaping (Bool) -> Void) {
        guard item.type == "virtual_card" else { completionHandler(false); return }
        MainViewControllerKt.openDestination(target: item.type)
        completionHandler(true)
    }
}

private func updateNetwork(_ path: NWPath) {
    let online = path.status == .satisfied
    let wifi = path.usesInterfaceType(.wifi)
    let wired = path.usesInterfaceType(.wiredEthernet)
    let label = wifi ? "Wi-Fi" : wired ? "以太网" : path.usesInterfaceType(.cellular) ? "蜂窝网络" : "其他网络"
    let names = path.availableInterfaces.filter { path.usesInterfaceType($0.type) }.map { $0.name }
    MainViewControllerKt.networkChanged(label: online ? label : "未连接", online: online,
        local: online && (wifi || wired), address: online ? ipv4(names) : nil)
}

private func ipv4(_ names: [String]) -> String? {
    var head: UnsafeMutablePointer<ifaddrs>?
    guard getifaddrs(&head) == 0, let first = head else { return nil }
    defer { freeifaddrs(first) }
    for ptr in sequence(first: first, next: { $0.pointee.ifa_next }) {
        let entry = ptr.pointee
        guard let addr = entry.ifa_addr, addr.pointee.sa_family == AF_INET,
              names.contains(String(cString: entry.ifa_name)) else { continue }
        var host = [CChar](repeating: 0, count: Int(NI_MAXHOST))
        if getnameinfo(addr, socklen_t(addr.pointee.sa_len), &host, socklen_t(host.count),
                       nil, 0, NI_NUMERICHOST) == 0 { return String(cString: host) }
    }
    return nil
}

private let qrContext = CIContext()

private func makeQr(_ text: String, _ size: KotlinInt) -> Data? {
    guard let filter = CIFilter(name: "CIQRCodeGenerator") else { return nil }
    filter.setValue(Data(text.utf8), forKey: "inputMessage")
    filter.setValue("M", forKey: "inputCorrectionLevel")
    guard let image = filter.outputImage else { return nil }
    let side = CGFloat(size.intValue)
    let scale = floor(side / (image.extent.width + 8))
    guard scale >= 1 else { return nil }
    let offset = floor((side - image.extent.width * scale) / 2)
    let code = image.transformed(by: CGAffineTransform(scaleX: scale, y: scale))
        .transformed(by: CGAffineTransform(translationX: offset, y: offset))
        .composited(over: CIImage(color: .white))
    let bounds = CGRect(x: 0, y: 0, width: side, height: side)
    guard let cg = qrContext.createCGImage(code, from: bounds) else { return nil }
    return UIImage(cgImage: cg).pngData()
}
