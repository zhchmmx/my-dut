import SwiftUI
import ComposeApp
import UIKit
import WidgetKit

@main
struct iOSApp: App {
    /// 实时活动按钮（Widget Extension）只发通知，真正干活的是主 App 进程。
    private let observers: [NSObjectProtocol]

    init() {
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
        }
        let cardWidget = center.addObserver(
            forName: Notification.Name("CardBalanceWidgetDidChange"),
            object: nil,
            queue: .main
        ) { _ in
            WidgetCenter.shared.reloadTimelines(ofKind: "CardBalanceWidget")
        }
        observers = [refresh, stop, active, background, cardWidget]
    }

    var body: some Scene {
        WindowGroup {
            ComposeView()
                .ignoresSafeArea(.all)
        }
    }
}

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
