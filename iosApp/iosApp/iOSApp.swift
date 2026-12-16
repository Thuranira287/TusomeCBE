import SwiftUI
import shared   // the compiled KMP framework — see README.md for how this gets built/linked

@main
struct iOSApp: App {
    var body: some Scene {
        WindowGroup {
            ComposeView()
                .ignoresSafeArea(.all, edges: .all) // Compose draws edge-to-edge; match Android's behavior
        }
    }
}

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        let backendUrl = MainViewControllerKt.backendBaseUrlFromInfoPlist()
        let contentUrl = MainViewControllerKt.contentBaseUrlFromInfoPlist()
        return MainViewControllerKt.MainViewController(backendBaseUrl: backendUrl, contentBaseUrl: contentUrl)
    }
    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
