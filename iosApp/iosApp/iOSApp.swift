import SwiftUI
import ComposeApp

@main
struct iOSApp: App {
    init() {
        if #available(iOS 16.2, *) {
            CampusRunLiveActivityManager.shared.install()
        }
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